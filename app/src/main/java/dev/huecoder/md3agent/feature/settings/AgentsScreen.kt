package dev.huecoder.md3agent.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Add
import dev.huecoder.md3agent.App
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.ui.avatar.AgentLook
import dev.huecoder.md3agent.ui.components.AgentAvatar
import dev.huecoder.md3agent.ui.components.SearchField
import dev.huecoder.md3agent.ui.components.SettingsScaffold
import dev.huecoder.md3agent.ui.components.ShapeBadge
import dev.huecoder.md3agent.ui.components.appViewModel
import dev.huecoder.md3agent.ui.components.groupedListColors
import kotlinx.coroutines.launch

@Composable
fun AgentsScreen(onBack: () -> Unit, onEditAgent: (agentId: String?) -> Unit) {
    val viewModel = appViewModel { SettingsViewModel(it.settings) }
    val repository = (LocalContext.current.applicationContext as App).container.settings
    val scope = rememberCoroutineScope()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }

    SettingsScaffold(title = stringResource(R.string.settings_agent), onBack = onBack) { padding ->
        val agents = settings?.agents ?: return@SettingsScaffold
        val visible = agents.agents.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
        val count = visible.size + 1
        val useForNewChats = stringResource(R.string.agents_use_for_new_chats)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            item {
                Text(
                    stringResource(R.string.agents_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 12.dp),
                )
            }
            item(key = "agent-search") {
                SearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = stringResource(R.string.aris_agents_search_hint),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                )
            }
            if (visible.isEmpty()) {
                item(key = "agents-empty") {
                    Text(
                        stringResource(R.string.aris_agents_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    )
                }
            }
            itemsIndexed(visible, key = { _, agent -> agent.id }) { index, agent ->
                val isActive = agent.id == agents.active.id
                SegmentedListItem(
                    onClick = { onEditAgent(agent.id) },
                    shapes = ListItemDefaults.segmentedShapes(index, count),
                    colors = groupedListColors(),
                    leadingContent = { AgentAvatar(isWorking = false, size = AVATAR_SIZE, look = AgentLook.of(agent)) },
                    trailingContent = {
                        RadioButton(
                            selected = isActive,
                            onClick = { scope.launch { repository.updateAgents { it.activate(agent.id) } } },
                            modifier = Modifier.semantics { contentDescription = useForNewChats },
                        )
                    },
                ) { Text(agent.name, style = MaterialTheme.typography.titleMediumEmphasized) }
            }
            item(key = "add-agent") {
                SegmentedListItem(
                    onClick = { onEditAgent(null) },
                    shapes = ListItemDefaults.segmentedShapes(count - 1, count),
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
}

private val AVATAR_SIZE = 40.dp
