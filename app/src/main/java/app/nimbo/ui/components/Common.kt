package app.nimbo.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.nimbo.R
import app.nimbo.data.UploadUi
import app.nimbo.ui.theme.ButtonShape
import app.nimbo.ui.theme.Cut

class Tab(val route: String, @StringRes val label: Int, val icon: ImageVector)

val Tabs = listOf(
    Tab("photos", R.string.tab_photos, Icons.Rounded.PhotoLibrary),
    Tab("cloud", R.string.tab_cloud, Icons.Rounded.Cloud),
    Tab("settings", R.string.title_settings, Icons.Rounded.Settings)
)

/** Barra flutuante no estilo do Prisma: cantos cortados, ícone com nome. */
@Composable
fun NimboBottomBar(current: String, onNavigate: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = Cut(28.dp),
            color = colors.surfaceContainerHigh,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Tabs.forEach { t ->
                    val selected = current == t.route
                    Column(
                        modifier = Modifier
                            .width(84.dp)
                            .clip(Cut(20.dp))
                            .clickable { onNavigate(t.route) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .clip(Cut(16.dp))
                                .background(if (selected) colors.primaryContainer else Color.Transparent)
                                .padding(horizontal = 16.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                t.icon,
                                contentDescription = null,
                                tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            stringResource(t.label),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, actions: @Composable RowScope.() -> Unit) {
    TopAppBar(
        title = { Text(stringResource(R.string.selected_count, count)) },
        navigationIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close))
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    )
}

@Composable
fun EmptyState(
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    buttonLabel: String? = null,
    onButton: (() -> Unit)? = null
) {
    Box(modifier = modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon, null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (buttonLabel != null && onButton != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onButton, shape = ButtonShape) { Text(buttonLabel) }
            }
        }
    }
}

@Composable
fun BackupBanner(
    upload: UploadUi,
    showSetup: Boolean,
    pendingCount: Int,
    onSetup: () -> Unit,
    onBackupNow: () -> Unit,
    onDismissError: () -> Unit
) {
    val container = MaterialTheme.colorScheme.secondaryContainer
    val onContainer = MaterialTheme.colorScheme.onSecondaryContainer
    val shape = Cut(16.dp)
    val mod = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
    when {
        upload.running || upload.waiting -> Surface(
            color = container, contentColor = onContainer, shape = shape, modifier = mod
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(
                    text = if (upload.running) {
                        stringResource(R.string.upload_running, upload.done, upload.total)
                    } else {
                        stringResource(R.string.upload_waiting)
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(8.dp))
                if (upload.running && upload.total > 0) {
                    LinearProgressIndicator(
                        progress = { upload.done.toFloat() / upload.total },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }
        upload.error != null -> Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shape = shape,
            modifier = mod
        ) {
            Row(
                Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.upload_failed, upload.error),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onDismissError) { Text(stringResource(R.string.upload_dismiss)) }
            }
        }
        showSetup -> Surface(color = container, contentColor = onContainer, shape = shape, modifier = mod) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.setup_banner_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.setup_banner_body), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.width(12.dp))
                Button(onClick = onSetup, shape = ButtonShape) { Text(stringResource(R.string.setup_banner_button)) }
            }
        }
        pendingCount > 0 -> Surface(color = container, contentColor = onContainer, shape = shape, modifier = mod) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.pending_banner, pendingCount),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(12.dp))
                Button(onClick = onBackupNow, shape = ButtonShape) { Text(stringResource(R.string.pending_button)) }
            }
        }
    }
}

@Composable
fun ConfirmRemoveDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.dialog_remove_title)) },
        text = { Text(stringResource(R.string.dialog_remove_body, count)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.dialog_remove_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
