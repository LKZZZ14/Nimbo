package app.nimbo.ui.screens

import android.content.Intent
import android.net.Uri
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.ViewerState
import app.nimbo.ui.components.RemoteImage
import app.nimbo.ui.components.ZoomableBox
import coil.compose.AsyncImage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ViewerScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onTrashDevice: (List<Uri>) -> Unit
) {
    val state = vm.viewer
    val count = when (state) {
        is ViewerState.Local -> state.items.size
        is ViewerState.Cloud -> state.items.size
        null -> 0
    }
    if (state == null || count == 0) {
        LaunchedEffect(Unit) { onBack() }
        return
    }

    val context = LocalContext.current
    val backed by vm.backedUp.collectAsStateWithLifecycle()
    val pager = rememberPagerState(initialPage = state.index.coerceIn(0, count - 1)) { count }
    var zoomed by remember { mutableStateOf(false) }
    LaunchedEffect(pager.currentPage) { zoomed = false }

    val page = pager.currentPage.coerceIn(0, count - 1)
    val title: String
    val info: String
    when (state) {
        is ViewerState.Local -> {
            val m = state.items[page]
            title = m.name
            info = DateUtils.formatDateTime(
                context, m.date,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR
            ) + " · " + Formatter.formatShortFileSize(context, m.size)
        }
        is ViewerState.Cloud -> {
            val c = state.items[page]
            title = c.name
            info = DateUtils.formatDateTime(
                context, c.dateTaken,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH or DateUtils.FORMAT_SHOW_YEAR
            ) + " · " + Formatter.formatShortFileSize(context, c.size)
        }
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                        Text(info, maxLines = 1, overflow = TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        bottomBar = {
            Surface(color = Color.Black, contentColor = Color.White) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    when (state) {
                        is ViewerState.Local -> {
                            val m = state.items[page]
                            val isBacked = m.id in backed
                            ViewerAction(
                                icon = if (isBacked) Icons.Rounded.CloudDone else Icons.Rounded.CloudUpload,
                                label = stringResource(if (isBacked) R.string.cd_backed_up else R.string.action_upload),
                                enabled = !isBacked
                            ) {
                                vm.uploadSelected(setOf(m.id))
                            }
                            ViewerAction(Icons.Rounded.Delete, stringResource(R.string.action_delete_device), true) {
                                onTrashDevice(listOf(m.uri))
                                onBack()
                            }
                        }
                        is ViewerState.Cloud -> {
                            val c = state.items[page]
                            ViewerAction(Icons.Rounded.Download, stringResource(R.string.action_save_device), true) {
                                vm.saveToDevice(listOf(c))
                            }
                            ViewerAction(Icons.Rounded.Delete, stringResource(R.string.action_move_trash), true) {
                                vm.trashCloud(setOf(c.id))
                                onBack()
                            }
                        }
                    }
                }
            }
        }
    ) { pad ->
        HorizontalPager(
            state = pager,
            modifier = Modifier.padding(pad).fillMaxSize(),
            userScrollEnabled = !zoomed,
            beyondViewportPageCount = 1,
            key = { idx ->
                when (state) {
                    is ViewerState.Local -> state.items[idx].id
                    is ViewerState.Cloud -> state.items[idx].id
                }
            }
        ) { p ->
            when (state) {
                is ViewerState.Local -> {
                    val m = state.items[p]
                    Box(Modifier.fillMaxSize()) {
                        ZoomableBox(onZoomChange = { zoomed = it }) {
                            AsyncImage(
                                model = m.uri,
                                contentDescription = m.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        if (m.isVideo) {
                            IconButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(m.uri, m.mime.ifBlank { "video/*" })
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    try {
                                        context.startActivity(intent)
                                    } catch (e: Exception) {
                                    }
                                },
                                modifier = Modifier.align(Alignment.Center).size(88.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.PlayCircle,
                                    stringResource(R.string.cd_play),
                                    tint = Color.White,
                                    modifier = Modifier.size(72.dp)
                                )
                            }
                        }
                    }
                }
                is ViewerState.Cloud -> {
                    val c = state.items[p]
                    Box(Modifier.fillMaxSize()) {
                        ZoomableBox(onZoomChange = { zoomed = it }) {
                            RemoteImage(
                                fileId = if (c.isVideo) c.thumbFileId else c.fileId,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }
                        if (c.isVideo) {
                            Text(
                                stringResource(R.string.cloud_video_note),
                                color = Color.White,
                                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerAction(icon: ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(icon, null, tint = if (enabled) Color.White else Color.White.copy(alpha = 0.5f))
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (enabled) Color.White else Color.White.copy(alpha = 0.5f))
    }
}
