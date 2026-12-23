package dev.huecoder.md3agent.feature.group

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Arrow_back
import com.composables.icons.materialsymbols.rounded.Send
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.data.settings.GroupMessageKind
import dev.huecoder.md3agent.data.settings.GroupProfile
import dev.huecoder.md3agent.feature.settings.SettingsViewModel
import dev.huecoder.md3agent.ui.avatar.AgentLook
import dev.huecoder.md3agent.ui.components.AgentAvatar
import dev.huecoder.md3agent.ui.components.appViewModel
import java.util.UUID

@Composable
fun GroupScreen(onOpenAgents: () -> Unit) {
    val viewModel = appViewModel { GroupViewModel(it.settings, it.chats, it.conversations, it.applicationScope) }
    val settingsViewModel = appViewModel { SettingsViewModel(it.settings) }
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    val runState by viewModel.runState.collectAsStateWithLifecycle()
    val agentSettings = settings?.agents

    var formOpen by rememberSaveable { mutableStateOf(false) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf("") }
    var memberIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var formError by remember { mutableStateOf<Int?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var openGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var draft by rememberSaveable(openGroupId) { mutableStateOf("") }

    fun openCreate() {
        editingId = null
        name = ""
        memberIds = emptySet()
        formError = null
        openGroupId = null
        formOpen = true
    }

    fun openEdit(group: GroupProfile) {
        editingId = group.id
        name = group.name
        memberIds = group.agentIds.toSet()
        formError = null
        formOpen = true
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.aris_group_title)) },
                navigationIcon = {
                    if (openGroupId != null && !formOpen) {
                        IconButton(onClick = { openGroupId = null }) {
                            Icon(MaterialSymbols.Rounded.Arrow_back, contentDescription = stringResource(R.string.common_back))
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (agentSettings == null) {
            Unit
        } else {
            val groups = agentSettings.groups
            val openGroup = groups.firstOrNull { it.id == openGroupId }
            when {
                formOpen -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item(key = "group-form") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it; formError = null },
                                    label = { Text(stringResource(R.string.aris_group_name)) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(stringResource(R.string.aris_group_members), style = MaterialTheme.typography.titleSmall)
                                agentSettings.agents.forEach { agent ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                memberIds = if (memberIds.contains(agent.id)) memberIds - agent.id else memberIds + agent.id
                                                formError = null
                                            }
                                            .padding(vertical = 4.dp),
                                    ) {
                                        Checkbox(
                                            checked = memberIds.contains(agent.id),
                                            onCheckedChange = { checked ->
                                                memberIds = if (checked) memberIds + agent.id else memberIds - agent.id
                                                formError = null
                                            },
                                        )
                                        AgentAvatar(isWorking = false, size = 36.dp, look = AgentLook.of(agent))
                                        Spacer(Modifier.width(12.dp))
                                        Text(agent.name, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                                formError?.let { errorRes ->
                                    Text(stringResource(errorRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = {
                                        val chosen = agentSettings.agents.filter { memberIds.contains(it.id) }.map { it.id }
                                        formError = when {
                                            name.isBlank() -> R.string.aris_group_name_needed
                                            chosen.size < 2 -> R.string.aris_group_members_needed
                                            else -> null
                                        }
                                        if (formError == null) {
                                            val existing = groups.firstOrNull { it.id == editingId }
                                            viewModel.saveGroup(
                                                GroupProfile(
                                                    id = editingId ?: UUID.randomUUID().toString(),
                                                    name = name.trim(),
                                                    agentIds = chosen,
                                                    messages = existing?.messages ?: emptyList(),
                                                ),
                                            )
                                            formOpen = false
                                        }
                                    }) {
                                        Text(stringResource(if (editingId == null) R.string.aris_group_create else R.string.aris_group_edit))
                                    }
                                    OutlinedButton(onClick = { formOpen = false }) {
                                        Text(stringResource(R.string.aris_group_cancel))
                                    }
                                }
                            }
                        }
                    }
                }
                openGroup != null -> {
                    val listState = rememberLazyListState()
                    LaunchedEffect(openGroup.messages.size) {
                        if (openGroup.messages.isNotEmpty()) listState.animateScrollToItem(openGroup.messages.lastIndex)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            openGroup.agentIds.mapNotNull { id -> agentSettings.find(id)?.name }.joinToString(", "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(openGroup.messages, key = { it.id }) { message ->
                                Card(Modifier.fillMaxWidth()) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        val label = when (message.kind) {
                                            GroupMessageKind.USER -> stringResource(R.string.aris_group_you)
                                            GroupMessageKind.AGENT -> message.agentName
                                            GroupMessageKind.ERROR ->
                                                if (message.text.isBlank()) {
                                                    stringResource(R.string.aris_group_agent_no_model, message.agentName)
                                                } else {
                                                    stringResource(R.string.aris_group_agent_error, message.agentName, message.text)
                                                }
                                        }
                                        Text(
                                            label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when (message.kind) {
                                                GroupMessageKind.USER -> MaterialTheme.colorScheme.primary
                                                GroupMessageKind.AGENT -> MaterialTheme.colorScheme.onSurface
                                                GroupMessageKind.ERROR -> MaterialTheme.colorScheme.error
                                            },
                                        )
                                        if (message.kind != GroupMessageKind.ERROR) {
                                            Text(message.text, style = MaterialTheme.typography.bodyLarge)
                                        }
                                    }
                                }
                            }
                        }
                        if (runState.runningGroupId == openGroup.id && runState.runningMemberName != null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text(
                                stringResource(R.string.aris_group_asking, runState.runningMemberName ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = { draft = it },
                                placeholder = { Text(stringResource(R.string.aris_group_message_hint)) },
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    val text = draft.trim()
                                    if (text.isNotEmpty()) {
                                        draft = ""
                                        viewModel.sendMessage(openGroup.id, text)
                                    }
                                },
                                enabled = runState.runningGroupId == null && draft.isNotBlank(),
                            ) {
                                Icon(MaterialSymbols.Rounded.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.aris_group_send))
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding() + 8.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            Text(
                                stringResource(R.string.aris_group_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (agentSettings.agents.size < 2) {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        stringResource(R.string.aris_group_need_agents),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(onClick = onOpenAgents) {
                                        Text(stringResource(R.string.aris_group_open_agents))
                                    }
                                }
                            }
                        }
                        item {
                            Button(onClick = { openCreate() }, enabled = agentSettings.agents.size >= 2) {
                                Icon(MaterialSymbols.Rounded.Add, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.aris_group_create))
                            }
                        }
                        if (groups.isEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.aris_group_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        items(groups, key = { it.id }) { group ->
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(group.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        group.agentIds.mapNotNull { id -> agentSettings.find(id)?.name }.joinToString(", "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    group.messages.lastOrNull()?.text?.takeIf { it.isNotBlank() }?.let { last ->
                                        Text(last, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            formOpen = false
                                            openGroupId = group.id
                                        }) {
                                            Text(stringResource(R.string.aris_group_open))
                                        }
                                        OutlinedButton(onClick = { openEdit(group) }) {
                                            Text(stringResource(R.string.aris_group_edit))
                                        }
                                        TextButton(onClick = { deleteId = group.id }) {
                                            Text(stringResource(R.string.aris_group_delete))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteId = null },
            title = { Text(stringResource(R.string.aris_group_delete_confirm_title)) },
            text = { Text(stringResource(R.string.aris_group_delete_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteGroup(id)
                    deleteId = null
                    if (openGroupId == id) openGroupId = null
                }) {
                    Text(stringResource(R.string.aris_group_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteId = null }) {
                    Text(stringResource(R.string.aris_group_cancel))
                }
            },
        )
    }
}
