package dev.huecoder.md3agent.feature.group

import androidx.lifecycle.ViewModel
import dev.huecoder.md3agent.conversation.ConversationRunner
import dev.huecoder.md3agent.conversation.NoModelConfiguredException
import dev.huecoder.md3agent.data.chat.ChatRepository
import dev.huecoder.md3agent.data.db.MessageRole
import dev.huecoder.md3agent.data.db.MessageStatus
import dev.huecoder.md3agent.data.settings.AgentProfile
import dev.huecoder.md3agent.data.settings.GroupMessage
import dev.huecoder.md3agent.data.settings.GroupMessageKind
import dev.huecoder.md3agent.data.settings.GroupProfile
import dev.huecoder.md3agent.data.settings.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class GroupRunState(
    val runningGroupId: String? = null,
    val runningMemberName: String? = null,
)

class GroupViewModel(
    private val settingsRepo: SettingsRepository,
    private val chats: ChatRepository,
    private val runner: ConversationRunner,
    private val scope: CoroutineScope,
) : ViewModel() {

    private val _runState = MutableStateFlow(GroupRunState())
    val runState: StateFlow<GroupRunState> = _runState.asStateFlow()

    fun saveGroup(group: GroupProfile) {
        scope.launch { settingsRepo.updateAgents { it.upsertGroup(group) } }
    }

    fun deleteGroup(id: String) {
        scope.launch { settingsRepo.updateAgents { it.removeGroup(id) } }
    }

    fun sendMessage(groupId: String, text: String) {
        val message = text.trim()
        if (message.isEmpty() || _runState.value.runningGroupId != null) return
        _runState.value = GroupRunState(runningGroupId = groupId)
        scope.launch {
            try {
                execute(groupId, message)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                appendToGroup(
                    groupId,
                    GroupMessage(
                        id = UUID.randomUUID().toString(),
                        kind = GroupMessageKind.ERROR,
                        text = e.message ?: e.javaClass.simpleName,
                        createdAt = System.currentTimeMillis(),
                    ),
                )
            } finally {
                _runState.value = GroupRunState()
            }
        }
    }

    private suspend fun execute(groupId: String, userText: String) {
        appendToGroup(
            groupId,
            GroupMessage(
                id = UUID.randomUUID().toString(),
                kind = GroupMessageKind.USER,
                text = userText,
                createdAt = System.currentTimeMillis(),
            ),
        )
        val current = settingsRepo.current()
        val group = current.agents.groups.firstOrNull { it.id == groupId } ?: return
        val memberNames = group.agentIds.mapNotNull { current.agents.find(it)?.name }
        for (agentId in group.agentIds) {
            val agent = current.agents.find(agentId) ?: continue
            _runState.update { it.copy(runningMemberName = agent.name) }
            val snapshot = settingsRepo.current().agents.groups.firstOrNull { it.id == groupId } ?: group
            val (kind, reply) = askAgent(agent, snapshot, memberNames, userText)
            appendToGroup(
                groupId,
                GroupMessage(
                    id = UUID.randomUUID().toString(),
                    kind = kind,
                    agentId = agent.id,
                    agentName = agent.name,
                    text = reply,
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    private suspend fun appendToGroup(groupId: String, message: GroupMessage) {
        settingsRepo.updateAgents { settings ->
            val group = settings.groups.firstOrNull { it.id == groupId }
            if (group == null) settings else settings.upsertGroup(group.copy(messages = group.messages + message))
        }
    }

    private suspend fun askAgent(
        agent: AgentProfile,
        group: GroupProfile,
        memberNames: List<String>,
        userText: String,
    ): Pair<GroupMessageKind, String> {
        val prompt = buildString {
            append(userText)
            append("\n\n[Chat em grupo \"").append(group.name).append("\" com ")
            append(memberNames.joinToString(", "))
            append(". Você é ").append(agent.name).append(". Responda apenas a sua parte, como ")
            append(agent.name).append(", na língua do usuário, de forma direta. Não faça síntese das respostas dos outros.\n")
            val recent = group.messages.takeLast(12).filter { it.kind != GroupMessageKind.ERROR }
            if (recent.isNotEmpty()) {
                append("\nTrecho recente do grupo:\n")
                for (m in recent) {
                    append(if (m.kind == GroupMessageKind.USER) "Usuário" else m.agentName)
                        .append(": ").append(m.text).append("\n")
                }
            }
            append("]")
        }
        val current = settingsRepo.current()
        val summaries = chats.observeSummaries().first()
        val existing = summaries
            .filter { it.trashedAt == null && it.archivedAt == null && current.agents.forChat(it.agentId).id == agent.id }
            .maxByOrNull { it.updatedAt }
        val baseline = if (existing != null) {
            chats.history(existing.id).filter { it.role == MessageRole.ASSISTANT }.map { it.id }.toSet()
        } else {
            emptySet()
        }
        val chatId = try {
            if (existing != null) {
                runner.send(existing.id, prompt, emptyList())
                existing.id
            } else {
                runner.startChat(prompt, emptyList(), agentId = agent.id).id
            }
        } catch (e: NoModelConfiguredException) {
            return GroupMessageKind.ERROR to ""
        }
        val (content, error) = awaitReply(chatId, baseline)
        return if (content != null) GroupMessageKind.AGENT to content else GroupMessageKind.ERROR to (error ?: "")
    }

    private suspend fun awaitReply(chatId: String, baseline: Set<String>): Pair<String?, String?> {
        val deadline = System.currentTimeMillis() + 180_000L
        while (System.currentTimeMillis() < deadline) {
            val history = chats.history(chatId)
            val last = history.lastOrNull { it.role == MessageRole.ASSISTANT && it.id !in baseline }
            if (last != null) {
                when (last.status) {
                    MessageStatus.COMPLETE ->
                        return last.content.takeIf { it.isNotBlank() } to if (last.content.isBlank()) "Resposta vazia" else null
                    MessageStatus.ERROR ->
                        return null to (last.errorText ?: last.content.takeIf { it.isNotBlank() } ?: "Erro")
                    MessageStatus.CANCELLED -> return null to "Cancelado"
                    MessageStatus.STREAMING -> Unit
                }
            }
            delay(700)
        }
        return null to "Tempo esgotado (180s)"
    }
}
