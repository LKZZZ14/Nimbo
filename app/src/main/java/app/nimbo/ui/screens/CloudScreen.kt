package app.nimbo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.BackupBanner
import app.nimbo.ui.components.EmptyState
import app.nimbo.ui.components.MediaCell
import app.nimbo.ui.components.MediaGrid
import app.nimbo.ui.components.NimboBottomBar
import app.nimbo.ui.components.RemoteImage
import app.nimbo.ui.components.SelectionTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CloudScreen(
    vm: MainViewModel,
    onOpenViewer: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrash: () -> Unit,
    onTab: (String) -> Unit
) {
    val groups by vm.cloudGroups.collectAsStateWithLifecycle()
    val items by vm.cloud.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val upload by vm.upload.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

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
                    IconButton(onClick = {
                        vm.trashCloud(selected)
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.action_move_trash))
                    }
                }
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.tab_cloud)) },
                    actions = {
                        IconButton(onClick = onOpenTrash) {
                            Icon(Icons.Rounded.Delete, stringResource(R.string.title_trash))
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, stringResource(R.string.title_settings))
                        }
                    }
                )
            }
        },
        bottomBar = { NimboBottomBar("cloud", onTab) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            BackupBanner(
                upload = upload,
                showSetup = false,
                onSetup = onOpenSettings,
                onDismissError = vm::dismissUploadError
            )
            Box(Modifier.weight(1f)) {
                when {
                    !settings.configured -> EmptyState(
                        Icons.Rounded.Cloud,
                        stringResource(R.string.setup_banner_body),
                        buttonLabel = stringResource(R.string.setup_banner_button),
                        onButton = onOpenSettings
                    )
                    groups.isEmpty() -> EmptyState(Icons.Rounded.Cloud, stringResource(R.string.empty_cloud))
                    else -> MediaGrid(groups = groups, columns = settings.columns, itemKey = { it.id }) { item ->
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
