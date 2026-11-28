package app.nimbo.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.nimbo.data.TelegramFiles
import coil.compose.AsyncImage
import java.io.File

private sealed interface RemoteState {
    data object Loading : RemoteState
    data object Failed : RemoteState
    class Ready(val file: File) : RemoteState
}

/** Mostra uma imagem guardada no Telegram, baixando (e guardando em cache) sob demanda. */
@Composable
fun RemoteImage(
    fileId: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val state by produceState<RemoteState>(
        initialValue = if (fileId == null) RemoteState.Failed else RemoteState.Loading,
        key1 = fileId
    ) {
        value = if (fileId == null) {
            RemoteState.Failed
        } else {
            val f = TelegramFiles.get(fileId)
            if (f != null) RemoteState.Ready(f) else RemoteState.Failed
        }
    }
    val s = state
    if (s is RemoteState.Ready) {
        AsyncImage(
            model = s.file,
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale
        )
    } else {
        Box(
            modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            if (s is RemoteState.Failed) {
                Icon(
                    Icons.Rounded.BrokenImage, null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
