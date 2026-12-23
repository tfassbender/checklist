package com.tfassbender.checklist.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.domain.CheckListSummary
import com.tfassbender.checklist.domain.Overview
import com.tfassbender.checklist.ui.SessionViewModel
import com.tfassbender.checklist.ui.theme.success

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(session: Session, account: SessionViewModel, onOpen: (String) -> Unit, onOpenSettings: () -> Unit) {
    val vm = viewModel(key = "overview|${session.id}") { OverviewViewModel(session) { account.sessionExpired(session) } }
    // also runs when the user comes back from a list
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }

    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    var deactivateId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessage(vm.message, snackbar) { vm.message = null }

    val lists = vm.lists
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                title = {
                    val title = if (session.username.endsWith("s")) R.string.overview_title_ending_with_s else R.string.overview_title
                    Text(stringResource(title, session.username), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                actions = {
                    ActionIcon(
                        if (searching) R.drawable.ic_x else R.drawable.ic_search,
                        stringResource(if (searching) R.string.overview_hide_search else R.string.overview_search),
                    ) {
                        searching = !searching
                        query = ""
                    }
                    AccountMenu(session, onOpenSettings, account::logout, onLogoutAll = { account.logoutAll { vm.message = it } })
                },
            )
        },
        floatingActionButton = {
            if (!lists.isNullOrEmpty()) {
                FloatingActionButton(
                    onClick = { creating = true },
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                ) { Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.overview_create_list)) }
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (searching) SearchField(query) { query = it }
            PullToRefreshBox(vm.refreshing, vm::refresh, Modifier.fillMaxSize()) {
                val overview = remember(lists, query) { Overview(lists.orEmpty(), query) }
                val loadError = vm.loadError
                when {
                    lists == null && loadError != null ->
                        EmptyMessage(stringResource(loadError), action = stringResource(R.string.common_try_again), onAction = vm::refresh)
                    lists == null -> LoadingContent()
                    lists.isEmpty() -> EmptyMessage(
                        stringResource(R.string.overview_get_started), stringResource(R.string.overview_no_lists_yet), R.drawable.ic_checklist,
                        stringResource(R.string.overview_create_list), onAction = { creating = true },
                    )
                    overview.isEmpty -> EmptyMessage(
                        stringResource(R.string.overview_no_match, query.trim()), stringResource(R.string.overview_no_lists_found), R.drawable.ic_search,
                        stringResource(R.string.overview_clear_search), onAction = { query = "" },
                    )
                    else -> ListGrid(
                        overview, totalCount = if (query.isBlank()) null else lists.size, onOpen = onOpen,
                        onToggleActive = { if (it.active) deactivateId = it.id else vm.activate(it.id) },
                        onDelete = { deleteId = it.id },
                    )
                }
            }
        }
    }

    if (creating) {
        TextDialog(
            stringResource(R.string.overview_create_list), stringResource(R.string.overview_list_name), stringResource(R.string.common_create),
            onConfirm = vm::create, onDismiss = { creating = false },
        )
    }
    lists?.find { it.id == deleteId }?.let { list ->
        ConfirmDialog(
            stringResource(R.string.overview_delete_list), stringResource(R.string.overview_delete_message, list.name),
            stringResource(R.string.common_delete), danger = true, onConfirm = { vm.delete(list.id) }, onDismiss = { deleteId = null },
        )
    }
    lists?.find { it.id == deactivateId }?.let { list ->
        DeactivateDialog(list.name, onConfirm = { vm.deactivate(list.id) }, onDismiss = { deactivateId = null })
    }
}

@Composable
fun DeactivateDialog(listName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) = ConfirmDialog(
    stringResource(R.string.list_deactivate), stringResource(R.string.list_deactivate_message, listName),
    stringResource(R.string.common_deactivate), onConfirm = onConfirm, onDismiss = onDismiss,
)

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    // only when it was opened, not when the user comes back from a list with an active search
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    OutlinedTextField(
        value = query, onValueChange = onChange, singleLine = true,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).focusRequester(focus),
        placeholder = { Text(stringResource(R.string.overview_search)) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

/** [totalCount]: the number of all lists if only some of them are shown. */
@Composable
private fun ListGrid(
    overview: Overview,
    totalCount: Int?,
    onOpen: (String) -> Unit,
    onToggleActive: (CheckListSummary) -> Unit,
    onDelete: (CheckListSummary) -> Unit,
) {
    LazyVerticalGrid(
        GridCells.Adaptive(minSize = 300.dp), Modifier.fillMaxSize(),
        // the space at the bottom keeps the last card clear of the button
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) { StatusText(overview, totalCount) }
        section(R.string.overview_active_lists, overview.active, onOpen, onToggleActive, onDelete)
        section(R.string.overview_inactive_lists, overview.inactive, onOpen, onToggleActive, onDelete)
    }
}

private fun LazyGridScope.section(
    title: Int,
    lists: List<CheckListSummary>,
    onOpen: (String) -> Unit,
    onToggleActive: (CheckListSummary) -> Unit,
    onDelete: (CheckListSummary) -> Unit,
) {
    if (lists.isEmpty()) return
    item(key = title, span = { GridItemSpan(maxLineSpan) }) {
        Text(stringResource(title), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    items(lists, key = { it.id }) { list ->
        ListCard(list, onOpen = { onOpen(list.id) }, onToggleActive = { onToggleActive(list) }, onDelete = { onDelete(list) }, Modifier.animateItem())
    }
}

@Composable
private fun StatusText(overview: Overview, totalCount: Int?) {
    val active = overview.active.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.overview_active_count, it, it) }
        ?.let { if (overview.incompleteCount > 0) "$it ${stringResource(R.string.overview_incomplete_count, overview.incompleteCount)}" else it }
    val inactive = overview.inactive.size.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.overview_inactive_count, it, it) }
    val counts = if (active != null && inactive != null) stringResource(R.string.overview_and, active, inactive) else active ?: inactive.orEmpty()

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            if (totalCount == null) counts else "$counts ${stringResource(R.string.overview_filtered_from, totalCount)}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (overview.allCompleted) CompletedLabel(stringResource(R.string.overview_all_completed))
    }
}

@Composable
fun CompletedLabel(text: String, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.success
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, Modifier.size(20.dp), tint = color)
        Text(text, color = color, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun ListCard(list: CheckListSummary, onOpen: () -> Unit, onToggleActive: () -> Unit, onDelete: () -> Unit, modifier: Modifier) {
    val done = list.active && list.complete
    BorderedCard(modifier) {
        Column(Modifier.clickable(onClick = onOpen).padding(start = 16.dp, top = 8.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (done) Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.success)
                Text(list.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (!list.active) InactiveLabel()
                ListMenu(list, onToggleActive, onDelete)
            }
            Text(
                when {
                    list.itemCount == 0 -> stringResource(R.string.list_no_items)
                    list.active -> stringResource(R.string.list_done, list.checkedCount, list.itemCount)
                    else -> pluralStringResource(R.plurals.list_item_count, list.itemCount, list.itemCount)
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (list.active && list.itemCount > 0) {
                LinearProgressIndicator(
                    progress = { list.checkedCount.toFloat() / list.itemCount },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp, end = 16.dp),
                    color = if (done) MaterialTheme.colorScheme.success else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {},
                )
            }
        }
    }
}

@Composable
private fun InactiveLabel() {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurfaceVariant) {
        Text(stringResource(R.string.list_inactive), Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ListMenu(list: CheckListSummary, onToggleActive: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ActionIcon(R.drawable.ic_more, stringResource(R.string.overview_list_menu, list.name)) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(if (list.active) R.string.list_deactivate else R.string.list_activate)) },
                onClick = { open = false; onToggleActive() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.overview_delete_list), color = MaterialTheme.colorScheme.error) },
                onClick = { open = false; onDelete() },
            )
        }
    }
}
