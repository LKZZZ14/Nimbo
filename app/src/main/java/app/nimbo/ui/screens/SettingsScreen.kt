package app.nimbo.ui.screens

import android.os.Build
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.nimbo.R
import app.nimbo.ui.MainViewModel
import app.nimbo.ui.components.NimboBottomBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel, onOpenTrash: () -> Unit, onTab: (String) -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val detected by vm.detected.collectAsStateWithLifecycle()
    var token by remember(s.botToken) { mutableStateOf(s.botToken) }
    var chat by remember(s.chatId) { mutableStateOf(s.chatId) }
    var showToken by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_settings)) }
            )
        },
        bottomBar = { NimboBottomBar("settings", onTab) }
    ) { pad ->
        Column(
            modifier = Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard(R.string.settings_telegram) {
                Text(
                    stringResource(R.string.settings_steps),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(stringResource(R.string.field_token)) },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = chat,
                    onValueChange = { chat = it },
                    label = { Text(stringResource(R.string.field_chat)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                detected.forEach { c ->
                    AssistChip(
                        onClick = { chat = c.id },
                        label = { Text("${c.title} (${c.id})") }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { vm.detectChats(token) }, enabled = !busy) {
                        Text(stringResource(R.string.btn_detect))
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = { vm.saveAndTest(token, chat) }, enabled = !busy) {
                        Text(stringResource(R.string.btn_save_test))
                    }
                    if (busy) {
                        Spacer(Modifier.width(12.dp))
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    }
                }
            }

            SectionCard(R.string.settings_backup) {
                SwitchRow(
                    title = stringResource(R.string.auto_backup),
                    subtitle = stringResource(R.string.auto_backup_desc),
                    checked = s.autoBackup,
                    onChange = vm::setAutoBackup
                )
                SwitchRow(
                    title = stringResource(R.string.wifi_only),
                    subtitle = null,
                    checked = s.wifiOnly,
                    onChange = vm::setWifiOnly
                )
                SwitchRow(
                    title = stringResource(R.string.compress_videos),
                    subtitle = stringResource(R.string.compress_videos_desc),
                    checked = s.compressVideos,
                    onChange = vm::setCompressVideos
                )
                if (s.compressVideos) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "high" to R.string.compress_high,
                            "medium" to R.string.compress_medium,
                            "low" to R.string.compress_low
                        ).forEach { (level, label) ->
                            FilterChip(
                                selected = s.compressLevel == level,
                                onClick = { vm.setCompressLevel(level) },
                                label = { Text(stringResource(label)) }
                            )
                        }
                    }
                }
                FilledTonalButton(onClick = vm::uploadAllPending, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.btn_backup_all))
                }
                Text(
                    stringResource(R.string.backup_limits),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SectionCard(R.string.settings_appearance) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "system" to R.string.theme_system,
                        "light" to R.string.theme_light,
                        "dark" to R.string.theme_dark
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = s.themeMode == mode,
                            onClick = { vm.setThemeMode(mode) },
                            label = { Text(stringResource(label)) }
                        )
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SwitchRow(
                        title = stringResource(R.string.dynamic_colors),
                        subtitle = stringResource(R.string.dynamic_desc),
                        checked = s.dynamicColor,
                        onChange = vm::setDynamicColor
                    )
                }
                Text(stringResource(R.string.grid_columns), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4, 5, 6).forEach { n ->
                        FilterChip(
                            selected = s.columns == n,
                            onClick = { vm.setColumns(n) },
                            label = { Text(n.toString()) }
                        )
                    }
                }
            }

            SectionCard(R.string.settings_about) {
                OutlinedButton(onClick = onOpenTrash, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Delete, null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.open_trash))
                }
                Text(
                    stringResource(R.string.about_text),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    stringResource(R.string.credits),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun SectionCard(titleRes: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(titleRes),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth()
    )
}
