package app.nimbo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.EmptyState
import app.nimbo.ui.components.MediaCell
import app.nimbo.ui.components.MediaGrid
import app.nimbo.ui.components.RemoteImage
import app.nimbo.ui.components.SelectionTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(vm: MainViewModel, onBack: () -> Unit) {
    val groups by vm.trashGroups.collectAsStateWithLifecycle()
    val items by vm.trash.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmDelete by remember { mutableStateOf<Set<Long>?>(null) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionTopBar(count = selected.size, onClose = { selected = emptySet() }) {
                    IconButton(onClick = {
                        vm.restore(selected)
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.RestoreFromTrash, stringResource(R.string.action_restore))
                    }
                    IconButton(onClick = { confirmDelete = selected }) {
                        Icon(Icons.Rounded.DeleteForever, stringResource(R.string.action_delete_forever))
                    }
                }
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.title_trash)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
                        }
                    },
                    actions = {
                        if (items.isNotEmpty()) {
                            TextButton(onClick = { confirmDelete = items.map { it.id }.toSet() }) {
                                Text(stringResource(R.string.action_empty_trash))
                            }
                        }
                    }
                )
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Text(
                stringResource(R.string.trash_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Box(Modifier.weight(1f)) {
                if (groups.isEmpty()) {
                    EmptyState(Icons.Rounded.Delete, stringResource(R.string.empty_trash))
                } else {
                    MediaGrid(groups = groups, columns = settings.columns, itemKey = { it.id }, onColumnsChange = vm::setColumns) { item ->
                        MediaCell(
                            selected = item.id in selected,
                            selecting = selecting,
                            isVideo = item.isVideo,
                            durationMs = 0L,
                            backedUp = false,
                            onClick = {
                                selected = if (item.id in selected) selected - item.id else selected + item.id
                            },
                            onLongClick = { selected = selected + item.id }
                        ) {
                            RemoteImage(
                                fileId = item.thumbFileId ?: if (item.isVideo) null else item.fileId,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }

    val pending = confirmDelete
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(stringResource(R.string.dialog_delete_title)) },
            text = { Text(stringResource(R.string.dialog_delete_body, pending.size)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteForever(pending)
                    confirmDelete = null
                    selected = emptySet()
                }) { Text(stringResource(R.string.action_delete_forever)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            }
        )
    }
}
