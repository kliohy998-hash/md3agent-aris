package dev.huecoder.md3agent.feature.team

import androidx.lifecycle.ViewModel
import dev.huecoder.md3agent.conversation.ConversationRunner
import dev.huecoder.md3agent.conversation.NoModelConfiguredException
import dev.huecoder.md3agent.data.chat.ChatRepository
import dev.huecoder.md3agent.data.db.MessageRole
import dev.huecoder.md3agent.data.db.MessageStatus
import dev.huecoder.md3agent.data.settings.SettingsRepository
import dev.huecoder.md3agent.data.settings.TeamProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TeamRunState(
    val runningTeamId: String? = null,
    val runningMemberName: String? = null,
    val synthesizing: Boolean = false,
    val noModel: Boolean = false,
    val errorMessage: String? = null,
)

class TeamViewModel(
    private val settingsRepo: SettingsRepository,
    private val chats: ChatRepository,
    private val runner: ConversationRunner,
    private val scope: CoroutineScope,
) : ViewModel() {

    private val _runState = MutableStateFlow(TeamRunState())
    val runState: StateFlow<TeamRunState> = _runState.asStateFlow()

    fun saveTeam(team: TeamProfile) {
        scope.launch { settingsRepo.updateAgents { it.upsertTeam(team) } }
    }

    fun deleteTeam(id: String) {
        scope.launch { settingsRepo.updateAgents { it.removeTeam(id) } }
    }

    fun runTeam(teamId: String) {
        if (_runState.value.runningTeamId != null) return
        _runState.value = TeamRunState(runningTeamId = teamId)
        scope.launch {
            try {
                execute(teamId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _runState.value = TeamRunState(errorMessage = e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private suspend fun execute(teamId: String) {
        val current = settingsRepo.current()
        val team = current.agents.teams.firstOrNull { it.id == teamId } ?: run {
            _runState.value = TeamRunState()
            return
        }
        val coordinator = current.agent(team.coordinatorId)
        val members = team.memberIds.mapNotNull { current.agents.find(it) }.filter { it.id != coordinator.id }
        val contributions = mutableListOf<String>()
        val errors = mutableListOf<String>()

        for (member in members) {
            _runState.update { it.copy(runningMemberName = member.name, synthesizing = false) }
            val prompt = buildString {
                append("Voce faz parte do time \"").append(team.name).append("\". O coordenador e ").append(coordinator.name).append(".\n\n")
                append("Briefing do time:\n").append(team.briefing).append("\n\n")
                append("De a sua contribuicao para esse briefing, como ").append(member.name).append(". Seja direto e especifico, na lingua do usuario.")
            }
            val chatId = try {
                runner.startChat(prompt, emptyList(), agentId = member.id).id
            } catch (e: NoModelConfiguredException) {
                _runState.value = TeamRunState(noModel = true)
                return
            }
            val (content, error) = awaitReply(chatId)
            if (content != null) {
                contributions += member.name + ":\n" + content
            } else {
                errors += member.name + ": " + (error ?: "Erro")
            }
        }

        _runState.update { it.copy(runningMemberName = null, synthesizing = true) }
        val synthPrompt = buildString {
            append("Voce e o coordenador do time \"").append(team.name).append("\".\n\n")
            append("Briefing do time:\n").append(team.briefing).append("\n\n")
            append("Contribuicoes dos membros:\n\n")
            contributions.forEach { append(it.take(4000)).append("\n\n") }
            if (errors.isNotEmpty()) {
                append("Observacao: estes membros nao responderam: ").append(errors.joinToString("; ")).append("\n\n")
            }
            append("Escreva a sintese final para o usuario, na lingua do usuario. Una as contribuicoes, resolva contradicoes e deixe claro o que faltou.")
        }
        val synthChatId = try {
            runner.startChat(synthPrompt, emptyList(), agentId = coordinator.id).id
        } catch (e: NoModelConfiguredException) {
            _runState.value = TeamRunState(noModel = true)
            return
        }
        val (synth, synthError) = awaitReply(synthChatId)
        if (synth == null) errors += coordinator.name + ": " + (synthError ?: "Erro")
        val finished = team.copy(
            lastRunAt = System.currentTimeMillis(),
            lastResult = synth.orEmpty(),
            lastErrors = errors.joinToString("\n"),
            lastSynthesisChatId = if (synth != null) synthChatId else "",
        )
        settingsRepo.updateAgents { it.upsertTeam(finished) }
        _runState.value = TeamRunState()
    }

    private suspend fun awaitReply(chatId: String): Pair<String?, String?> {
        val deadline = System.currentTimeMillis() + 180_000L
        while (System.currentTimeMillis() < deadline) {
            val history = chats.history(chatId)
            val last = history.lastOrNull { it.role == MessageRole.ASSISTANT }
            if (last != null) {
                when (last.status) {
                    MessageStatus.COMPLETE -> return last.content to null
                    MessageStatus.ERROR -> return null to (last.errorText ?: last.content.takeIf { it.isNotBlank() } ?: "Erro")
                    MessageStatus.CANCELLED -> return null to "Cancelado"
                    MessageStatus.STREAMING -> Unit
                }
            }
            delay(700)
        }
        return null to "Tempo esgotado (180s)"
    }
}
