package dev.huecoder.md3agent.feature.team

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Play_arrow
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.data.settings.TeamProfile
import dev.huecoder.md3agent.feature.settings.SettingsViewModel
import dev.huecoder.md3agent.ui.avatar.AgentLook
import dev.huecoder.md3agent.ui.components.AgentAvatar
import dev.huecoder.md3agent.ui.components.appViewModel
import java.util.UUID

@Composable
fun TeamScreen(onOpenChat: (String?) -> Unit, onOpenAgents: () -> Unit) {
    val viewModel = appViewModel { TeamViewModel(it.settings, it.chats, it.conversations, it.applicationScope) }
    val settingsViewModel = appViewModel { SettingsViewModel(it.settings) }
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val runState by viewModel.runState.collectAsStateWithLifecycle()
    val agentSettings = settings?.agents

    var formOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var briefing by rememberSaveable { mutableStateOf("") }
    var coordinatorId by rememberSaveable { mutableStateOf<String?>(null) }
    var memberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var formError by remember { mutableStateOf<Int?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }

    fun openCreate() {
        editingId = null
        name = ""
        briefing = ""
        coordinatorId = agentSettings?.agents?.firstOrNull()?.id
        memberIds = emptySet()
        formError = null
        formOpen = true
    }

    fun openEdit(team: TeamProfile) {
        editingId = team.id
        name = team.name
        briefing = team.briefing
        coordinatorId = team.coordinatorId
        memberIds = team.memberIds.toSet()
        formError = null
        formOpen = true
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.aris_team_title)) }) },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            if (agentSettings == null) {
                Unit
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            stringResource(R.string.aris_team_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (runState.noModel) {
                        item {
                            Text(
                                stringResource(R.string.aris_team_no_model),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    runState.errorMessage?.let { message ->
                        item {
                            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (agentSettings.agents.size < 3) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    stringResource(R.string.aris_team_need_agents),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                OutlinedButton(onClick = onOpenAgents) {
                                    Text(stringResource(R.string.aris_team_open_agents))
                                }
                            }
                        }
                    }
                    item {
                        Button(onClick = { openCreate() }, enabled = agentSettings.agents.size >= 3 && !formOpen) {
                            Icon(MaterialSymbols.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.aris_team_create))
                        }
                    }
                    if (formOpen) {
                        item(key = "team-form") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; formError = null },
                                    label = { Text(stringResource(R.string.aris_team_name)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(stringResource(R.string.aris_team_coordinator), style = MaterialTheme.typography.titleSmall)
                                agentSettings.agents.forEach { agent ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                coordinatorId = agent.id
                                                memberIds = memberIds - agent.id
                                                formError = null
                                            }
                                            .padding(vertical = 4.dp),
                                    ) {
                                        RadioButton(
                                            selected = coordinatorId == agent.id,
                                            onClick = {
                                                coordinatorId = agent.id
                                                memberIds = memberIds - agent.id
                                                formError = null
                                            },
                                        )
                                        AgentAvatar(isWorking = false, size = 36.dp, look = AgentLook.of(agent))
                                        Spacer(Modifier.width(12.dp))
                                        Text(agent.name, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                Text(stringResource(R.string.aris_team_members), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    stringResource(R.string.aris_team_pick_members_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                agentSettings.agents.forEach { agent ->
                                    val isCoordinator = coordinatorId == agent.id
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !isCoordinator) {
                                                memberIds = if (memberIds.contains(agent.id)) memberIds - agent.id else memberIds + agent.id
                                                formError = null
                                            }
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Checkbox(
                                            checked = memberIds.contains(agent.id) && !isCoordinator,
                                            onCheckedChange = { checked ->
                                                memberIds = if (checked) memberIds + agent.id else memberIds - agent.id
                                                formError = null
                                            },
                                            enabled = !isCoordinator,
                                        )
                                        AgentAvatar(isWorking = false, size = 36.dp, look = AgentLook.of(agent))
                                        Spacer(Modifier.width(12.dp))
                                        Text(agent.name, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                OutlinedTextField(
                                    value = briefing,
                                    onValueChange = { briefing = it; formError = null },
                                    label = { Text(stringResource(R.string.aris_team_briefing)) },
                                    placeholder = { Text(stringResource(R.string.aris_team_briefing_hint)) },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                formError?.let { errorRes ->
                                    Text(stringResource(errorRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val coordinator = coordinatorId
                                        val contributors = agentSettings.agents
                                            .filter { memberIds.contains(it.id) && it.id != coordinator }
                                            .map { it.id }
                                        formError = when {
                                            agentSettings.agents.size < 3 -> R.string.aris_team_need_agents
                                            name.isBlank() -> R.string.aris_team_name_needed
                                            coordinator == null -> R.string.aris_team_members_needed
                                            contributors.size < 2 -> R.string.aris_team_members_needed
                                            briefing.isBlank() -> R.string.aris_team_briefing_needed
                                            else -> null
                                        }
                                        if (formError == null && coordinator != null) {
                                            val existing = agentSettings.teams.firstOrNull { it.id == editingId }
                                            viewModel.saveTeam(
                                                TeamProfile(
                                                    id = editingId ?: UUID.randomUUID().toString(),
                                                    name = name.trim(),
                                                    coordinatorId = coordinator,
                                                    memberIds = contributors,
                                                    briefing = briefing.trim(),
                                                    lastRunAt = existing?.lastRunAt ?: 0L,
                                                    lastResult = existing?.lastResult.orEmpty(),
                                                    lastErrors = existing?.lastErrors.orEmpty(),
                                                    lastSynthesisChatId = existing?.lastSynthesisChatId.orEmpty(),
                                                ),
                                            )
                                            formOpen = false
                                        }
                                    }) {
                                        Text(stringResource(R.string.settings_save))
                                    }
                                    TextButton(onClick = { formOpen = false }) {
                                        Text(stringResource(R.string.home_delete_chat_cancel))
                                    }
                                }
                            }
                        }
                    }
                    if (agentSettings.teams.isEmpty() && !formOpen) {
                        item {
                            Text(
                                stringResource(R.string.aris_team_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(agentSettings.teams, key = { it.id }) { team ->
                        val coordinator = agentSettings.find(team.coordinatorId)
                        val members = team.memberIds.mapNotNull { agentSettings.find(it) }
                        val running = runState.runningTeamId == team.id
                        val runningMember = runState.runningMemberName
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(team.name, style = MaterialTheme.typography.titleMedium)
                                if (coordinator != null) {
                                    Text(
                                        stringResource(R.string.aris_team_coordinator) + ": " + coordinator.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                if (members.isNotEmpty()) {
                                    Text(
                                        stringResource(R.string.aris_team_members) + ": " + members.joinToString(", ") { it.name },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(team.briefing, style = MaterialTheme.typography.bodyMedium)
                                if (running) {
                                    val progressText = when {
                                        runState.synthesizing -> stringResource(R.string.aris_team_synthesizing)
                                        runningMember != null -> stringResource(R.string.aris_team_running_member, runningMember)
                                        else -> stringResource(R.string.aris_team_running)
                                    }
                                    Text(progressText, style = MaterialTheme.typography.bodyMedium)
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Button(
                                            onClick = { viewModel.runTeam(team.id) },
                                            enabled = coordinator != null && members.size >= 2,
                                        ) {
                                            Icon(MaterialSymbols.Rounded.Play_arrow, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(stringResource(R.string.aris_team_run))
                                        }
                                        TextButton(onClick = { openEdit(team) }) {
                                            Text(stringResource(R.string.aris_team_edit))
                                        }
                                        TextButton(onClick = { deleteId = team.id }) {
                                            Text(stringResource(R.string.aris_team_delete), color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                                if (team.lastResult.isNotBlank()) {
                                    Text(stringResource(R.string.aris_team_last_result), style = MaterialTheme.typography.labelLarge)
                                    Text(team.lastResult, style = MaterialTheme.typography.bodyMedium)
                                    if (team.lastSynthesisChatId.isNotBlank()) {
                                        TextButton(onClick = { onOpenChat(team.lastSynthesisChatId) }) {
                                            Text(stringResource(R.string.aris_team_open_synthesis))
                                        }
                                    }
                                }
                                if (team.lastErrors.isNotBlank()) {
                                    Text(stringResource(R.string.aris_team_last_errors), style = MaterialTheme.typography.labelLarge)
                                    Text(team.lastErrors, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                }
                                Text(
                                    stringResource(R.string.aris_team_saved_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (deleteId != null) {
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.aris_team_delete_confirm_title)) },
            text = { Text(stringResource(R.string.aris_team_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    deleteId?.let { viewModel.deleteTeam(it) }
                    deleteId = null
                }) {
                    Text(stringResource(R.string.aris_team_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) {
                    Text(stringResource(R.string.home_delete_chat_cancel))
                }
            },
        )
    }
}
