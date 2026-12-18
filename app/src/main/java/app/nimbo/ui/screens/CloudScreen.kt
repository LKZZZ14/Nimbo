package app.nimbo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.BackupBanner
import app.nimbo.ui.components.ConfirmRemoveDialog
import app.nimbo.ui.components.EmptyState
import app.nimbo.ui.components.MediaCell
import app.nimbo.ui.components.MediaGrid
import app.nimbo.ui.components.NimboBottomBar
import app.nimbo.ui.components.RemoteImage
import app.nimbo.ui.components.SelectionTopBar

/** Tela inicial: o que já está guardado no Telegram, agrupado por dia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudScreen(
    vm: MainViewModel,
    onOpenViewer: () -> Unit,
    onOpenSettings: () -> Unit,
    onTab: (String) -> Unit
) {
    val groups by vm.cloudGroups.collectAsStateWithLifecycle()
    val items by vm.cloud.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val upload by vm.upload.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf(emptySet<Long>()) }
    var confirmRemove by remember { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    if (confirmRemove) {
        ConfirmRemoveDialog(
            count = selected.size,
            onConfirm = {
                vm.removeFromCloud(selected)
                selected = emptySet()
                confirmRemove = false
            },
            onDismiss = { confirmRemove = false }
        )
    }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionTopBar(count = selected.size, onClose = { selected = emptySet() }) {
                    IconButton(onClick = {
                        vm.saveToDevice(items.filter { it.id in selected })
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.Download, stringResource(R.string.action_save_device))
                    }
                    IconButton(onClick = { confirmRemove = true }) {
                        Icon(Icons.Rounded.CloudOff, stringResource(R.string.action_remove_cloud))
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.app_name).uppercase(),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.em
                        )
                    }
                )
            }
        },
        bottomBar = { NimboBottomBar("cloud", onTab) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            BackupBanner(
                upload = upload,
                showSetup = !settings.configured,
                pendingCount = if (settings.configured) pending else 0,
                onSetup = onOpenSettings,
                onBackupNow = vm::uploadAllPending,
                onDismissError = vm::dismissUploadError
            )
            Box(Modifier.weight(1f)) {
                if (groups.isEmpty()) {
                    EmptyState(Icons.Rounded.Cloud, stringResource(R.string.empty_cloud))
                } else {
                    MediaGrid(
                        groups = groups,
                        columns = settings.columns,
                        itemKey = { it.id },
                        onColumnsChange = vm::setColumns
                    ) { item ->
                        MediaCell(
                            selected = item.id in selected,
                            selecting = selecting,
                            isVideo = item.isVideo,
                            durationMs = 0L,
                            backedUp = false,
                            onClick = {
                                if (selecting) {
                                    selected = if (item.id in selected) selected - item.id else selected + item.id
                                } else {
                                    vm.openCloud(items, items.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                                    onOpenViewer()
                                }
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
}
