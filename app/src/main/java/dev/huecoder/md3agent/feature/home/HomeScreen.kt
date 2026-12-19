package dev.huecoder.md3agent.feature.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.composables.icons.materialsymbols.rounded.Download
import com.composables.icons.materialsymbols.rounded.Edit
import com.composables.icons.materialsymbols.rounded.Share
import java.io.File
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.composables.icons.materialsymbols.MaterialSymbols
import com.composables.icons.materialsymbols.rounded.Close
import com.composables.icons.materialsymbols.rounded.Menu
import com.composables.icons.materialsymbols.rounded.Select_all
import dev.huecoder.md3agent.R
import dev.huecoder.md3agent.feature.models.ModelPickerSheet
import dev.huecoder.md3agent.ui.avatar.AgentLook
import dev.huecoder.md3agent.ui.components.BackButton
import dev.huecoder.md3agent.ui.components.appViewModel
import dev.huecoder.md3agent.ui.files.shareFiles

@Composable
fun HomeScreen(
    onOpenChat: (chatId: String?) -> Unit,
    onOpenMessage: (chatId: String, messageId: String) -> Unit,
    onOpenSettings: () -> Unit,
    collection: ChatFilter? = null,
    onBack: () -> Unit = {},
    onOpenDrawer: () -> Unit = {},
    onEditAgent: (String?) -> Unit = {},
    onOpenMemory: () -> Unit = {},
    onOpenReminders: () -> Unit = {},
) {
    val viewModel = appViewModel { HomeViewModel(it.chats, it.settings, it.conversations, collection ?: ChatFilter.All) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var pickingModel by remember { mutableStateOf(false) }
    val topBarScroll = TopAppBarDefaults.pinnedScrollBehavior()
    var dialog by remember { mutableStateOf<HomeDialog?>(null) }
    var selectedAgentId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    val importPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import { context.contentResolver.openInputStream(uri) }
    }

    BackHandler(enabled = state.isSelecting || (collection == null && selectedAgentId != null)) {
        if (state.isSelecting) viewModel.clearSelection() else selectedAgentId = null
    }
    LaunchedEffect(viewModel) {
        viewModel.notices.collectLatest { notice ->
            val count = notice.chatIds.size
            val message = when (notice) {
                is HomeNotice.Trashed -> resources.getQuantityString(R.plurals.home_notice_trashed, count, count)
                is HomeNotice.Archived -> resources.getQuantityString(R.plurals.home_notice_archived, count, count)
                is HomeNotice.Imported -> resources.getQuantityString(R.plurals.home_notice_imported, count, count)
                HomeNotice.TransferFailed -> resources.getString(R.string.home_transfer_failed)
            }
            val undo = resources.getString(R.string.home_undo).takeUnless { notice == HomeNotice.TransferFailed }
            val result = snackbar.showSnackbar(message, actionLabel = undo, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) viewModel.undo(notice)
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(topBarScroll.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    val title = when {
                        state.isSelecting -> pluralStringResource(R.plurals.home_selected, state.selection.size, state.selection.size)
                        collection is ChatFilter.Folder -> state.folders.firstOrNull { it.id == collection.id }?.name.orEmpty()
                        collection == ChatFilter.Archive -> stringResource(R.string.home_archive)
                        collection == ChatFilter.Trash -> stringResource(R.string.home_trash)
                        collection == null && selectedAgentId != null ->
                            state.agents.find(selectedAgentId)?.name ?: stringResource(R.string.aris_agents_title)
                        else -> stringResource(R.string.aris_agents_title)
                    }
                    Text(title, maxLines = 1)
                },
                navigationIcon = {
                    when {
                        state.isSelecting -> BarAction(MaterialSymbols.Rounded.Close, R.string.home_selection_close, viewModel::clearSelection)
                        collection != null -> BackButton(onBack)
                        collection == null && selectedAgentId != null -> BackButton { selectedAgentId = null }
                        else -> BarAction(MaterialSymbols.Rounded.Menu, R.string.home_menu, onOpenDrawer)
                    }
                },
                actions = {
                    if (state.isSelecting) {
                        BarAction(MaterialSymbols.Rounded.Select_all, R.string.home_select_all, viewModel::selectAll)
                        state.selection.singleOrNull()?.takeIf { state.filter != ChatFilter.Trash }?.let { only ->
                            BarAction(MaterialSymbols.Rounded.Edit, R.string.home_rename) { dialog = HomeDialog.RenameChat(only) }
                        }
                        if (state.filter != ChatFilter.Trash) {
                            BarAction(MaterialSymbols.Rounded.Share, R.string.home_export) {
                                viewModel.export(state.selection, File(context.cacheDir, "exports"), context::shareArchive)
                            }
                        }
                        selectionActions(state.filter).forEach { action ->
                            BarAction(action.icon, action.label) { dialog = viewModel.perform(action, state.selection) }
                        }
                    } else if (state.filter == ChatFilter.Trash) {
                        TextButton(onClick = { dialog = HomeDialog.EmptyTrash }, enabled = state.visibleIds.isNotEmpty(), modifier = Modifier.padding(end = 8.dp)) {
                            Text(stringResource(R.string.home_empty_trash))
                        }
                    } else if (collection == null) {
                        BarAction(MaterialSymbols.Rounded.Download, R.string.home_import) { importPicker.launch(arrayOf("*/*")) }
                        if (state.hasProvider) DefaultAgentButton(
                            look = AgentLook.of(state.agents.active),
                            onClick = { pickingModel = true },
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                },
                scrollBehavior = topBarScroll,
            )
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.padding(bottom = SNACKBAR_LIFT)) },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
            when {
                !state.isLoaded -> Unit
                !state.hasProvider -> SetupPrompt(onOpenSettings, Modifier.padding(padding))
                collection == null -> {
                    val allEntries = state.groups.flatMap { it.chats }
                    val counts = allEntries.groupBy { state.agents.forChat(it.chat.agentId).id }.mapValues { it.value.size }
                    val agentId = selectedAgentId?.takeIf { state.agents.find(it) != null }
                    if (agentId == null) {
                        AgentsList(
                            state = state,
                            counts = counts,
                            contentPadding = padding,
                            onOpenAgent = { selectedAgentId = it },
                            onNewAgent = { onEditAgent(null) },
                        )
                    } else {
                        val agent = state.agents.find(agentId) ?: state.agents.active
                        val mine = allEntries.filter { state.agents.forChat(it.chat.agentId).id == agent.id }
                        val latest = mine.maxByOrNull { it.sortedAt }
                        val groups = state.groups
                            .map { group -> group.copy(chats = group.chats.filter { state.agents.forChat(it.chat.agentId).id == agent.id }) }
                            .filter { it.chats.isNotEmpty() }
                        AgentDetail(
                            agent = agent,
                            isActive = agent.id == state.agents.active.id,
                            groups = groups,
                            activity = state.activity,
                            agents = state.agents,
                            selection = state.selection,
                            swipes = RowSwipes(
                                right = RowAction.resolve(state.swipeRight, state.filter, isRight = true),
                                left = RowAction.resolve(state.swipeLeft, state.filter, isRight = false),
                            ),
                            contentPadding = padding,
                            hasLatest = latest != null,
                            onNewChat = {
                                viewModel.selectDefaultAgent(agent.id)
                                onOpenChat(null)
                            },
                            onContinue = { latest?.let { onOpenChat(it.id) } },
                            onEdit = { onEditAgent(agent.id) },
                            onMemory = onOpenMemory,
                            onReminders = onOpenReminders,
                            onClick = { id ->
                                if (state.isSelecting) viewModel.toggleSelection(id) else onOpenChat(id)
                            },
                            onLongClick = viewModel::toggleSelection,
                            onAction = { action, id -> dialog = viewModel.perform(action, setOf(id)) },
                            onSelectRange = viewModel::selectRange,
                            onRangeEnd = viewModel::endRange,
                        )
                    }
                }
                !state.hasChats -> EmptyChats(Modifier.padding(padding))
                else -> ChatList(
                    groups = state.groups,
                    activity = state.activity,
                    agents = state.agents,
                    selection = state.selection,
                    swipes = RowSwipes(
                        right = RowAction.resolve(state.swipeRight, state.filter, isRight = true),
                        left = RowAction.resolve(state.swipeLeft, state.filter, isRight = false),
                    ),
                    emptyText = state.filter.emptyText,
                    contentPadding = padding,
                    onClick = { id ->
                        when {
                            state.isSelecting -> viewModel.toggleSelection(id)
                            state.filter == ChatFilter.Trash -> dialog = HomeDialog.Trashed(id)
                            else -> onOpenChat(id)
                        }
                    },
                    onLongClick = viewModel::toggleSelection,
                    onAction = { action, id -> dialog = viewModel.perform(action, setOf(id)) },
                    onSelectRange = viewModel::selectRange,
                    onRangeEnd = viewModel::endRange,
                    header = {
                        if (collection == null) HomeFilters(
                            onOpenChat = onOpenChat,
                            onOpenMessage = onOpenMessage,
                            folders = state.folders,
                            filter = state.filter,
                            onFilter = viewModel::setFilter,
                            onFolderMenu = { dialog = HomeDialog.FolderMenu(it.id) },
                        )
                    },
                )
            }
        }
    }

    HomeDialogHost(dialog, state, viewModel, onChange = { dialog = it })
    if (pickingModel) {
        ModelPickerSheet(
            model = state.defaultSelection,
            agentId = state.agents.active.id,
            onSelectModel = viewModel::selectDefaultModel,
            onSelectAgent = viewModel::selectDefaultAgent,
            onDismiss = { pickingModel = false },
        )
    }
}

private fun android.content.Context.shareArchive(file: dev.huecoder.md3agent.data.files.ViewableFile) = shareFiles(listOf(file))

private fun selectionActions(filter: ChatFilter): List<RowAction> = when (filter) {
    ChatFilter.Trash -> listOf(RowAction.RESTORE, RowAction.DELETE_FOREVER)
    ChatFilter.Archive -> listOf(RowAction.MOVE, RowAction.UNARCHIVE, RowAction.TRASH)
    else -> listOf(RowAction.MOVE, RowAction.ARCHIVE, RowAction.TRASH)
}

@get:StringRes
private val ChatFilter.emptyText: Int
    get() = when (this) {
        ChatFilter.Archive -> R.string.home_archive_empty
        ChatFilter.Trash -> R.string.home_trash_empty
        else -> R.string.home_group_empty
    }

private val SNACKBAR_LIFT = 88.dp

@Composable
private fun BarAction(icon: ImageVector, @StringRes label: Int, onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(icon, contentDescription = stringResource(label))
    }
}
