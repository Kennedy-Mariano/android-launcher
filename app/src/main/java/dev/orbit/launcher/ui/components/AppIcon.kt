package dev.orbit.launcher.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.orbit.launcher.data.AppInfo
import dev.orbit.launcher.data.IconSpec
import dev.orbit.launcher.data.toComposeShape
import dev.orbit.launcher.ui.theme.LocalIconLoader
import dev.orbit.launcher.ui.theme.LocalLauncherSettings

val BaseIconSize = 54.dp

@Composable
fun rememberIconSpec(): IconSpec {
    val s = LocalLauncherSettings.current
    val scheme = MaterialTheme.colorScheme
    return IconSpec(
        shape = s.iconShape,
        pack = s.iconPack,
        themed = s.themedIcons,
        themedFg = scheme.onPrimaryContainer.toArgb(),
        themedBg = scheme.primaryContainer.toArgb(),
    )
}

@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val loader = LocalIconLoader.current
    val spec = rememberIconSpec()
    var bitmap by remember(app.key, spec) { mutableStateOf(loader?.cached(app.key, spec)) }
    LaunchedEffect(app.key, spec) {
        if (bitmap == null && loader != null) bitmap = loader.load(app, spec)
    }
    val bmp = bitmap
    if (bmp != null) {
        Image(bitmap = bmp, contentDescription = app.label, modifier = modifier.size(size))
    } else {
        Box(
            modifier
                .size(size)
                .clip(spec.shape.toComposeShape())
                .background(Color.White.copy(alpha = 0.15f))
        )
    }
}

private val labelShadow = Shadow(Color.Black.copy(alpha = 0.55f), Offset(0f, 1.5f), 6f)

/** Icon + label as used on the home screen, dock and drawer. */
@Composable
fun AppTile(
    app: AppInfo,
    showLabel: Boolean,
    labelColor: Color,
    modifier: Modifier = Modifier,
    shadow: Boolean = true,
    iconSizeOverride: Dp? = null,
) {
    val s = LocalLauncherSettings.current
    val iconSize = iconSizeOverride ?: (BaseIconSize * s.iconScale)
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AppIcon(app, iconSize)
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = app.label,
                color = labelColor,
                fontSize = (12.5f * s.labelScale).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = if (shadow) TextStyle(shadow = labelShadow) else TextStyle.Default,
            )
        }
    }
}
