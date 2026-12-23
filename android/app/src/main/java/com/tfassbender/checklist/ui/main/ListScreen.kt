package com.tfassbender.checklist.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tfassbender.checklist.R
import com.tfassbender.checklist.data.Session
import com.tfassbender.checklist.domain.CheckList
import com.tfassbender.checklist.domain.CheckListItem
import com.tfassbender.checklist.ui.SessionViewModel
import com.tfassbender.checklist.ui.theme.success

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(session: Session, listId: String, account: SessionViewModel, onBack: () -> Unit) {
    val vm = viewModel(key = "list|${session.id}|$listId") { ListViewModel(session, listId) { account.sessionExpired(session) } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.reload() }

    val list = vm.list
    var editing by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var resetting by rememberSaveable { mutableStateOf(false) }
    var deactivating by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    SnackbarMessage(vm.message, snackbar) { vm.message = null }

    // an empty list opens for editing
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(list != null) {
        if (list != null && !opened) {
            opened = true
            editing = list.items.isEmpty()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = { ActionIcon(R.drawable.ic_arrow_back, stringResource(R.string.common_back), onClick = onBack) },
                title = { if (list != null) ListTitle(list, onRename = if (editing) ({ renaming = true }) else null) },
                actions = {
                    if (list != null) {
                        ActionIcon(
                            if (editing) R.drawable.ic_x else R.drawable.ic_pencil,
                            stringResource(if (editing) R.string.list_stop_editing else R.string.list_edit),
                        ) { editing = !editing }
                    }
                },
            )
        },
        bottomBar = {
            when {
                list == null -> Unit
                editing -> AddItemBar(focusAtStart = list.items.isEmpty(), onAdd = vm::addItem, onError = { vm.message = it })
                list.items.isNotEmpty() -> ActionBar(
                    list, onReset = { resetting = true },
                    onToggleActive = { if (list.active) deactivating = true else vm.activate() },
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(vm.refreshing, vm::refresh, Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            val loadError = vm.loadError
            when {
                list != null -> ListContent(list, editing, vm)
                loadError != null -> EmptyMessage(stringResource(loadError), action = stringResource(R.string.common_try_again), onAction = vm::refresh)
                else -> LoadingContent()
            }
        }
    }

    if (list == null) return
    if (renaming) {
        TextDialog(
            stringResource(R.string.list_rename), stringResource(R.string.overview_list_name), stringResource(R.string.common_save),
            initial = list.name, onConfirm = vm::rename, onDismiss = { renaming = false },
        )
    }
    if (resetting) {
        ConfirmDialog(
            stringResource(R.string.list_reset), stringResource(R.string.list_reset_message), stringResource(R.string.common_reset),
            onConfirm = vm::reset, onDismiss = { resetting = false },
        )
    }
    if (deactivating) DeactivateDialog(list.name, onConfirm = vm::deactivate, onDismiss = { deactivating = false })
}

@Composable
private fun ListTitle(list: CheckList, onRename: (() -> Unit)?) {
    Row(
        if (onRename == null) Modifier else Modifier.clickable(onClickLabel = stringResource(R.string.list_rename), onClick = onRename),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (list.active && list.complete) {
            Icon(painterResource(R.drawable.ic_check_circle), contentDescription = null, tint = MaterialTheme.colorScheme.success)
        }
        Column(Modifier.weight(1f, fill = false)) {
            Text(list.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (list.items.isEmpty()) stringResource(R.string.list_no_items) else stringResource(R.string.list_done, list.checkedCount, list.items.size),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onRename != null) Icon(painterResource(R.drawable.ic_pencil), contentDescription = null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ListContent(list: CheckList, editing: Boolean, vm: ListViewModel) {
    var editItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val drag = rememberDragToReorder(listState)
    val items = (drag.order?.let(list::withOrder) ?: list).items
    val ids = items.map { it.id }

    // show an added item (only one the user just added, not a longer list after reloading)
    var lastCount by remember { mutableStateOf(items.size) }
    LaunchedEffect(items.size) {
        if (editing && items.size == lastCount + 1) listState.animateScrollToItem(items.size) // the notes come first
        lastCount = items.size
    }

    LazyColumn(
        Modifier.fillMaxSize(), listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "notes") { NotesCard(list.notes, vm::changeNotes) }
        items(items, key = { it.id }) { item ->
            val dragged = drag.draggedId == item.id
            ItemRow(
                item, editing,
                onCheck = { vm.check(item.id, it) }, onEdit = { editItemId = item.id }, onDelete = { vm.deleteItem(item.id) },
                modifier = if (dragged) Modifier.zIndex(1f).graphicsLayer { translationY = drag.offset(item.id) } else Modifier.animateItem(),
                elevated = dragged,
                handle = { DragHandle(item, ids, drag, vm::reorder) },
            )
        }
        if (items.isEmpty()) {
            item(key = "empty") {
                Text(
                    stringResource(if (editing) R.string.list_no_items_yet else R.string.list_nothing_to_do),
                    Modifier.padding(vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    items.find { it.id == editItemId }?.let { item ->
        TextDialog(
            stringResource(R.string.list_edit_item), stringResource(R.string.list_item_description), stringResource(R.string.common_save),
            initial = item.description, onConfirm = { text, onDone -> vm.describeItem(item.id, text, onDone) }, onDismiss = { editItemId = null },
        )
    }
}

@Composable
private fun ItemRow(
    item: CheckListItem,
    editing: Boolean,
    onCheck: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
    elevated: Boolean,
    handle: @Composable () -> Unit,
) {
    Surface(
        modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (elevated) 8.dp else 0.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (editing) handle()
            Row(
                Modifier.weight(1f).toggleable(item.checked, role = Role.Checkbox, onValueChange = onCheck)
                    .heightIn(min = 52.dp).padding(start = if (editing) 0.dp else 14.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(item.checked, onCheckedChange = null)
                Text(
                    item.description,
                    color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                )
            }
            if (editing) {
                ActionIcon(R.drawable.ic_pencil, stringResource(R.string.list_edit_item_named, item.description), onClick = onEdit)
                ActionIcon(R.drawable.ic_trash, stringResource(R.string.list_delete_item_named, item.description), tint = MaterialTheme.colorScheme.error, onClick = onDelete)
            }
        }
    }
}

/** Screen readers get "Move up" and "Move down" instead of dragging. */
@Composable
private fun DragHandle(item: CheckListItem, ids: List<String>, drag: DragToReorder, onReorder: (List<String>) -> Unit) {
    val index = ids.indexOf(item.id)
    val label = stringResource(R.string.list_drag, item.description)
    val up = stringResource(R.string.list_move_up)
    val down = stringResource(R.string.list_move_down)
    fun moveTo(target: Int): Boolean {
        onReorder(ids.toMutableList().apply { add(target, removeAt(index)) })
        return true
    }
    Box(
        Modifier.size(48.dp).dragHandle(drag, item.id, ids, onReorder).semantics {
            contentDescription = label
            customActions = listOfNotNull(
                CustomAccessibilityAction(up) { moveTo(index - 1) }.takeIf { index > 0 },
                CustomAccessibilityAction(down) { moveTo(index + 1) }.takeIf { index < ids.lastIndex },
            )
        },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(R.drawable.ic_drag), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun NotesCard(notes: String, onSave: (String, (Int?) -> Unit) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var editing by rememberSaveable { mutableStateOf(false) }

    if (notes.isEmpty()) {
        TextButton(onClick = { editing = true }) {
            Icon(painterResource(R.drawable.ic_plus), contentDescription = null, Modifier.padding(end = 8.dp).size(18.dp))
            Text(stringResource(R.string.notes_add))
        }
    } else {
        BorderedCard {
            Row(
                Modifier.clickable(onClickLabel = stringResource(if (expanded) R.string.notes_hide else R.string.notes_show)) { expanded = !expanded }
                    .heightIn(min = 48.dp).padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(painterResource(R.drawable.ic_chevron_down), contentDescription = null, Modifier.size(18.dp).rotate(if (expanded) 0f else -90f))
                Text(stringResource(R.string.notes_title), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (expanded) ActionIcon(R.drawable.ic_pencil, stringResource(R.string.notes_edit)) { editing = true }
            }
            if (expanded) Text(notes, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (editing) {
        TextDialog(
            stringResource(if (notes.isEmpty()) R.string.notes_add else R.string.notes_edit), stringResource(R.string.notes_title),
            stringResource(R.string.common_save), initial = notes, multiLine = true, onConfirm = onSave, onDismiss = { editing = false },
        )
    }
}

@Composable
private fun BottomBar(content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.navigationBarsPadding().imePadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun ActionBar(list: CheckList, onReset: () -> Unit, onToggleActive: () -> Unit) = BottomBar {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { if (list.complete) CompletedLabel(stringResource(R.string.list_all_done)) }
        FilledTonalButton(onClick = onToggleActive) { Text(stringResource(if (list.active) R.string.common_deactivate else R.string.common_activate)) }
        FilledTonalButton(onClick = onReset, enabled = list.checkedCount > 0) { Text(stringResource(R.string.common_reset)) }
    }
}

/** Stays above the keyboard, so several items can be added one after the other. */
@Composable
private fun AddItemBar(focusAtStart: Boolean, onAdd: (String, (Int?) -> Unit) -> Unit, onError: (Int) -> Unit) = BottomBar {
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (focusAtStart) focus.requestFocus() }

    fun add() {
        val sent = text
        if (busy || sent.isBlank()) return
        busy = true
        onAdd(sent.trim()) { error ->
            busy = false
            if (error != null) onError(error) else if (text == sent) text = ""
        }
    }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedTextField(
            value = text, onValueChange = { text = it }, singleLine = true,
            modifier = Modifier.weight(1f).focusRequester(focus),
            placeholder = { Text(stringResource(R.string.list_new_item)) },
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
        )
        Button(onClick = ::add, enabled = text.isNotBlank() && !busy) { Text(stringResource(R.string.common_add)) }
    }
}
