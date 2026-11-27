package dev.orbit.launcher.ui.components

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.AppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MenuAction(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** Long-press popup: app shortcuts on top, then launcher actions. */
@Composable
fun AppMenu(
    expanded: Boolean,
    app: AppInfo,
    repo: AppRepository,
    actions: List<MenuAction>,
    onDismiss: () -> Unit,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.widthIn(min = 200.dp),
    ) {
        Column {
            Text(
                app.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            var shortcuts by remember(app.key) { mutableStateOf(emptyList<ShortcutInfo>()) }
            LaunchedEffect(app.key, expanded) {
                if (expanded) shortcuts = withContext(Dispatchers.IO) { repo.shortcuts(app) }
            }
            shortcuts.forEach { sc ->
                DropdownMenuItem(
                    text = { Text((sc.shortLabel ?: sc.longLabel ?: "").toString(), maxLines = 1) },
                    leadingIcon = { ShortcutIcon(sc, repo) },
                    onClick = {
                        onDismiss()
                        repo.startShortcut(sc)
                    },
                )
            }
            if (shortcuts.isNotEmpty()) HorizontalDivider(Modifier.padding(vertical = 4.dp))
            actions.forEach { a ->
                DropdownMenuItem(
                    text = { Text(a.label) },
                    leadingIcon = { Icon(a.icon, contentDescription = null) },
                    onClick = {
                        onDismiss()
                        a.onClick()
                    },
                )
            }
        }
    }
}

@Composable
private fun ShortcutIcon(shortcut: ShortcutInfo, repo: AppRepository) {
    var bmp by remember(shortcut.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(shortcut.id) {
        bmp = withContext(Dispatchers.IO) { repo.shortcutIcon(shortcut)?.toBitmap(72, 72)?.asImageBitmap() }
    }
    bmp?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
}
