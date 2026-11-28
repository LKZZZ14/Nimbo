package app.nimbo.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.BackupBanner
import app.nimbo.ui.components.EmptyState
import app.nimbo.ui.components.MediaCell
import app.nimbo.ui.components.MediaGrid
import app.nimbo.ui.components.NimboBottomBar
import app.nimbo.ui.components.SelectionTopBar
import app.nimbo.ui.components.groupByDay
import coil.compose.AsyncImage

/** Galeria do aparelho. Com [albumId] mostra só aquele álbum (sem barra de abas). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosScreen(
    vm: MainViewModel,
    albumId: Long?,
    onBack: () -> Unit,
    onOpenViewer: () -> Unit,
    onOpenSettings: () -> Unit,
    onTab: (String) -> Unit,
    onTrashDevice: (List<Uri>) -> Unit
) {
    val allGroups by vm.deviceGroups.collectAsStateWithLifecycle()
    val device by vm.device.collectAsStateWithLifecycle()
    val backed by vm.backedUp.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val upload by vm.upload.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val list = remember(device, albumId) {
        if (albumId == null) device else device.filter { it.bucketId == albumId }
    }
    val groups = remember(list, allGroups, albumId) {
        if (albumId == null) allGroups else groupByDay(context, list) { it.date }
    }

    var selected by remember { mutableStateOf(emptySet<Long>()) }
    val selecting = selected.isNotEmpty()
    BackHandler(selecting) { selected = emptySet() }

    val title = if (albumId == null) stringResource(R.string.tab_photos)
    else list.firstOrNull()?.bucketName.orEmpty()

    Scaffold(
        topBar = {
            if (selecting) {
                SelectionTopBar(count = selected.size, onClose = { selected = emptySet() }) {
                    IconButton(onClick = {
                        vm.uploadSelected(selected)
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.CloudUpload, stringResource(R.string.action_upload))
                    }
                    IconButton(onClick = {
                        onTrashDevice(list.filter { it.id in selected }.map { it.uri })
                        selected = emptySet()
                    }) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete_device))
                    }
                }
            } else {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        if (albumId != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, stringResource(R.string.title_settings))
                        }
                    }
                )
            }
        },
        bottomBar = { if (albumId == null) NimboBottomBar("photos", onTab) }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (albumId == null) {
                BackupBanner(
                    upload = upload,
                    showSetup = !settings.configured,
                    onSetup = onOpenSettings,
                    onDismissError = vm::dismissUploadError
                )
            }
            Box(Modifier.weight(1f)) {
                if (groups.isEmpty()) {
                    EmptyState(Icons.Rounded.PhotoLibrary, stringResource(R.string.empty_photos))
                } else {
                    MediaGrid(groups = groups, columns = settings.columns, itemKey = { it.id }) { m ->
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
                                    vm.openLocal(list, list.indexOfFirst { it.id == m.id }.coerceAtLeast(0))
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
