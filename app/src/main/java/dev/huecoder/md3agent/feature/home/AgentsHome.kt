package dev.huecoder.md3agent.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import com.composables.icons.materialsymbols.rounded.Chevron_right
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.conversation.ChatActivity
import dev.huecoder.md3agent.data.settings.AgentProfile
import dev.huecoder.md3agent.data.settings.AgentSettings
import dev.huecoder.md3agent.feature.main.MainNavBarClearance
import dev.huecoder.md3agent.feature.main.MainTab
import dev.huecoder.md3agent.feature.main.ScrollToTopOnReselect
import dev.huecoder.md3agent.ui.avatar.AgentLook
import dev.huecoder.md3agent.ui.components.AgentAvatar
import dev.huecoder.md3agent.ui.components.SearchField
import dev.huecoder.md3agent.ui.components.ShapeBadge
import dev.huecoder.md3agent.ui.components.groupedListColors

@Composable
fun AgentsList(
    state: HomeUiState,
    counts: Map<String, Int>,
    contentPadding: PaddingValues,
    onOpenAgent: (String) -> Unit,
    onNewAgent: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val agents = state.agents.agents.filter { agent ->
        query.isBlank() || agent.name.contains(query, ignoreCase = true)
    }
    val listState = rememberLazyListState()
    ScrollToTopOnReselect(MainTab.CHATS, listState)
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding() + MainNavBarClearance,
        ),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item(key = "hint") {
            Text(
                stringResource(R.string.aris_agents_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
            )
        }
        item(key = "search") {
            SearchField(query, { query = it }, stringResource(R.string.aris_agents_search_hint), Modifier.padding(bottom = 12.dp))
        }
        if (agents.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(R.string.aris_agents_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 32.dp, horizontal = 12.dp),
                )
            }
        }
        itemsIndexed(agents, key = { _, agent -> agent.id }) { index, agent ->
            val count = counts[agent.id] ?: 0
            val isActive = agent.id == state.agents.active.id
            val parts = buildList {
                if (isActive) add(stringResource(R.string.aris_agent_active))
                add(pluralStringResource(R.plurals.aris_agent_chats, count, count))
            }
            SegmentedListItem(
                onClick = { onOpenAgent(agent.id) },
                shapes = ListItemDefaults.segmentedShapes(index, agents.size + 1),
                colors = groupedListColors(),
                leadingContent = { AgentAvatar(isWorking = false, size = 40.dp, look = AgentLook.of(agent)) },
                supportingContent = {
                    Text(parts.joinToString(" · "), maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                trailingContent = { Icon(MaterialSymbols.Rounded.Chevron_right, contentDescription = null) },
            ) { Text(agent.name, style = MaterialTheme.typography.titleMediumEmphasized) }
        }
        item(key = "add-agent") {
            SegmentedListItem(
                onClick = onNewAgent,
                shapes = ListItemDefaults.segmentedShapes(agents.size, agents.size + 1),
                colors = groupedListColors(),
                leadingContent = {
                    ShapeBadge(
                        MaterialSymbols.Rounded.Add,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    )
                },
            ) { Text(stringResource(R.string.agents_add), style = MaterialTheme.typography.titleMediumEmphasized) }
        }
    }
}

@Composable
fun AgentDetail(
    agent: AgentProfile,
    isActive: Boolean,
    groups: List<ChatGroup>,
    activity: Map<String, ChatActivity>,
    agents: AgentSettings,
    selection: Set<String>,
    swipes: RowSwipes,
    contentPadding: PaddingValues,
    hasLatest: Boolean,
    onNewChat: () -> Unit,
    onContinue: () -> Unit,
    onEdit: () -> Unit,
    onMemory: () -> Unit,
    onReminders: () -> Unit,
    onClick: (String) -> Unit,
    onLongClick: (String) -> Unit,
    onAction: (RowAction, String) -> Unit,
    onSelectRange: (anchor: String, current: String) -> Unit,
    onRangeEnd: () -> Unit,
) {
    var query by rememberSaveable(agent.id) { mutableStateOf("") }
    val shown = if (query.isBlank()) {
        groups
    } else {
        groups
            .map { group ->
                group.copy(
                    chats = group.chats.filter { entry ->
                        entry.chat.title.contains(query, ignoreCase = true) ||
                            entry.chat.lastMessage?.contains(query, ignoreCase = true) == true
                    },
                )
            }
            .filter { it.chats.isNotEmpty() }
    }
    ChatList(
        groups = shown,
        activity = activity,
        agents = agents,
        selection = selection,
        swipes = swipes,
        emptyText = R.string.aris_agent_empty_chats,
        contentPadding = contentPadding,
        onClick = onClick,
        onLongClick = onLongClick,
        onAction = onAction,
        onSelectRange = onSelectRange,
        onRangeEnd = onRangeEnd,
        header = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AgentAvatar(isWorking = false, size = 40.dp, look = AgentLook.of(agent))
                    Column {
                        Text(agent.name, style = MaterialTheme.typography.titleLargeEmphasized, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (isActive) {
                            Text(
                                stringResource(R.string.aris_agent_active),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Button(onClick = onNewChat, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.aris_agent_new_chat))
                }
                OutlinedButton(onClick = onContinue, enabled = hasLatest, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.aris_agent_continue))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.aris_agent_edit), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = onMemory, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.aris_agent_memory), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = onReminders, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.aris_agent_reminders), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                SearchField(query, { query = it }, stringResource(R.string.aris_agent_filter_hint))
            }
        },
    )
}
