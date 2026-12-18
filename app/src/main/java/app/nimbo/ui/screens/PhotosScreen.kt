package app.nimbo.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.BackupBanner
import app.nimbo.ui.components.EmptyState
import app.nimbo.ui.components.MediaCell
import app.nimbo.ui.components.MediaGrid
import app.nimbo.ui.components.NimboBottomBar
import app.nimbo.ui.components.SelectionTopBar
import coil.compose.AsyncImage

/** Fotos e vídeos do aparelho: serve para escolher o que vai para o backup. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    vm: MainViewModel,
    onOpenViewer: () -> Unit,
    onOpenSettings: () -> Unit,
    onTab: (String) -> Unit
) {
    val groups by vm.deviceGroups.collectAsStateWithLifecycle()
    val device by vm.device.collectAsStateWithLifecycle()
    val backed by vm.backedUp.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val upload by vm.upload.collectAsStateWithLifecycle()
    val pending by vm.pendingCount.collectAsStateWithLifecycle()

    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionTopBar(count = selected.size, onClose = { selected = emptySet() }) {
                    IconButton(onClick = {
                        vm.uploadSelected(selected.filter { it !in backed }.toSet())
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.CloudUpload, stringResource(R.string.action_upload))
                    }
                }
            } else {
                TopAppBar(
                    title = {
                        Text(
                            stringResource(R.string.tab_photos).uppercase(),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.em
                        )
                    }
                )
            }
        },
        bottomBar = { NimboBottomBar("photos", onTab) }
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
                    EmptyState(Icons.Rounded.PhotoLibrary, stringResource(R.string.empty_photos))
                } else {
                    MediaGrid(
                        groups = groups,
                        columns = settings.columns,
                        itemKey = { it.id },
                        onColumnsChange = vm::setColumns
                    ) { m ->
                        MediaCell(
                            selected = m.id in selected,
                            selecting = selecting,
                            isVideo = m.isVideo,
                            durationMs = m.durationMs,
                            backedUp = m.id in backed,
                            onClick = {
                                if (selecting) {
                                    selected = if (m.id in selected) selected - m.id else selected + m.id
                                } else {
                                    vm.openLocal(device, device.indexOfFirst { it.id == m.id }.coerceAtLeast(0))
                                    onOpenViewer()
                                }
                            },
                            onLongClick = { selected = selected + m.id }
                        ) {
                            AsyncImage(
                                model = m.uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
