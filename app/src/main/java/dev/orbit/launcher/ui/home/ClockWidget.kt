package dev.orbit.launcher.ui.home

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.orbit.launcher.data.ClockStyle
import dev.orbit.launcher.data.LauncherSettings
import dev.orbit.launcher.system.SystemActions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class BatteryState(val level: Int, val charging: Boolean)

@Composable
fun rememberNow(): State<Long> = produceState(System.currentTimeMillis()) {
    while (true) {
        val now = System.currentTimeMillis()
        value = now
        delay(60_000 - now % 60_000 + 20)
    }
}

@Composable
fun rememberBattery(): State<BatteryState> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(BatteryState(100, false)) }
    DisposableEffect(context) {
        fun parse(i: Intent): BatteryState {
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryState((level * 100 / scale).coerceIn(0, 100), charging)
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                state.value = parse(intent)
            }
        }
        val sticky = ContextCompat.registerReceiver(
            context, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_EXPORTED
        )
        sticky?.let { state.value = parse(it) }
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }
    return state
}

private fun is24h(context: Context, s: LauncherSettings) =
    if (s.followSystemTimeFormat) DateFormat.is24HourFormat(context) else s.use24h

private fun format(pattern: String, time: Long): String {
    val best = DateFormat.getBestDateTimePattern(Locale.getDefault(), pattern)
    return SimpleDateFormat(best, Locale.getDefault()).format(Date(time))
}

private fun timeText(context: Context, s: LauncherSettings, time: Long): String =
    SimpleDateFormat(if (is24h(context, s)) "HH:mm" else "h:mm", Locale.getDefault()).format(Date(time))

private fun nextAlarm(context: Context, s: LauncherSettings): String? {
    if (!s.clockShowAlarm) return null
    val am = context.getSystemService(AlarmManager::class.java) ?: return null
    val trigger = am.nextAlarmClock?.triggerTime ?: return null
    if (trigger - System.currentTimeMillis() > 24 * 60 * 60 * 1000L) return format("EEE " + if (is24h(context, s)) "Hm" else "hm", trigger)
    return SimpleDateFormat(if (is24h(context, s)) "HH:mm" else "h:mm a", Locale.getDefault()).format(Date(trigger))
}

private val textShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f)

@Composable
fun ClockWidget(s: LauncherSettings, contentColor: Color, modifier: Modifier = Modifier) {
    when (s.clockStyle) {
        ClockStyle.ORBIT_CIRCLE -> CircleClock(s, modifier)
        ClockStyle.LARGE_DIGITAL -> LargeDigitalClock(s, contentColor, modifier)
        ClockStyle.ANALOG -> AnalogClock(s, contentColor, modifier)
        ClockStyle.MINIMAL -> MinimalClock(s, contentColor, modifier)
        ClockStyle.NONE -> Unit
    }
}

// ---- Circle -------------------------------------------------------------------------------

@Composable
private fun CircleClock(s: LauncherSettings, modifier: Modifier) {
    val context = LocalContext.current
    val now by rememberNow()
    val battery by rememberBattery()
    val accent = MaterialTheme.colorScheme.primary
    var face by rememberSaveable { mutableIntStateOf(0) }
    val faces = if (s.clockShowBattery) 3 else 2

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d: Dp = min(min(maxWidth * 0.62f, maxHeight * 0.96f), 250.dp)
        val ringColor = when {
            battery.charging -> Color(0xFF66BB6A)
            battery.level <= 15 -> Color(0xFFEF5350)
            else -> accent
        }
        Box(
            Modifier
                .size(d)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = s.widgetOpacity))
                .clickable { face = (face + 1) % faces }
                .drawBehind {
                    val stroke = 3.dp.toPx()
                    val inset = 7.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(Color.White.copy(alpha = 0.18f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
                    if (s.clockShowBattery) {
                        drawArc(
                            ringColor, -90f, 360f * battery.level / 100f, false, Offset(inset, inset), arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            val scale = d.value / 220f
            AnimatedContent(
                targetState = face % faces,
                transitionSpec = {
                    (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith (fadeOut() + scaleOut(targetScale = 1.15f))
                },
                label = "clockFace",
            ) { f ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    when (f) {
                        0 -> {
                            Text(
                                timeText(context, s, now),
                                color = Color.White,
                                fontSize = (54 * scale).sp,
                                fontWeight = FontWeight.Light,
                                style = TextStyle(shadow = textShadow),
                            )
                            Text(format("EEEMMMd", now), color = Color.White.copy(alpha = 0.9f), fontSize = (15 * scale).sp)
                            nextAlarm(context, s)?.let {
                                Spacer(Modifier.height((6 * scale).dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Alarm, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size((14 * scale).dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(it, color = Color.White.copy(alpha = 0.8f), fontSize = (12 * scale).sp)
                                }
                            }
                        }
                        1 -> if (s.clockShowBattery) {
                            Icon(
                                if (battery.charging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                                null, tint = ringColor, modifier = Modifier.size((28 * scale).dp),
                            )
                            Text("${battery.level}%", color = Color.White, fontSize = (46 * scale).sp, fontWeight = FontWeight.Light)
                            Text(
                                if (battery.charging) "Charging" else "Battery",
                                color = Color.White.copy(alpha = 0.85f), fontSize = (14 * scale).sp,
                                modifier = Modifier.clickable { SystemActions.openBatterySettings(context) },
                            )
                        } else DateFace(now, scale)
                        else -> DateFace(now, scale)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateFace(now: Long, scale: Float) {
    val context = LocalContext.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { SystemActions.openCalendar(context) },
    ) {
        Text(format("EEEE", now).uppercase(), color = Color.White.copy(alpha = 0.85f), fontSize = (13 * scale).sp, letterSpacing = 2.sp)
        Text(format("d", now), color = Color.White, fontSize = (60 * scale).sp, fontWeight = FontWeight.Light)
        Text(format("MMMM", now), color = Color.White.copy(alpha = 0.9f), fontSize = (15 * scale).sp)
    }
}

// ---- Large digital ---------------------------------------------------------------------------

@Composable
private fun LargeDigitalClock(s: LauncherSettings, color: Color, modifier: Modifier) {
    val context = LocalContext.current
    val now by rememberNow()
    val battery by rememberBattery()
    Column(
        modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            timeText(context, s, now),
            color = color,
            fontSize = 84.sp,
            fontWeight = FontWeight.Thin,
            style = TextStyle(shadow = textShadow),
            modifier = Modifier.clickable { SystemActions.openClock(context) },
        )
        val extras = buildList {
            add(format("EEEEMMMMd", now))
            if (s.clockShowBattery) add("${battery.level}%")
            nextAlarm(context, s)?.let { add("⏰ $it") }
        }
        Text(
            extras.joinToString("  ·  "),
            color = color.copy(alpha = 0.9f),
            fontSize = 16.sp,
            style = TextStyle(shadow = textShadow),
            modifier = Modifier.clickable { SystemActions.openCalendar(context) },
        )
    }
}

// ---- Minimal ---------------------------------------------------------------------------------

@Composable
private fun MinimalClock(s: LauncherSettings, color: Color, modifier: Modifier) {
    val context = LocalContext.current
    val now by rememberNow()
    val battery by rememberBattery()
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            format("EEEEMMMMd", now),
            color = color,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            style = TextStyle(shadow = textShadow),
            modifier = Modifier.clickable { SystemActions.openCalendar(context) },
        )
        val extras = buildList {
            add(timeText(context, s, now))
            if (s.clockShowBattery) add("${battery.level}%" + if (battery.charging) " ⚡" else "")
            nextAlarm(context, s)?.let { add("⏰ $it") }
        }
        Text(
            extras.joinToString("  ·  "),
            color = color.copy(alpha = 0.85f),
            fontSize = 15.sp,
            style = TextStyle(shadow = textShadow),
            modifier = Modifier.clickable { SystemActions.openClock(context) },
        )
    }
}

// ---- Analog ----------------------------------------------------------------------------------

@Composable
private fun AnalogClock(s: LauncherSettings, color: Color, modifier: Modifier) {
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000 - value % 1_000)
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val d = min(min(maxWidth * 0.6f, maxHeight * 0.8f), 220.dp)
        Canvas(
            Modifier
                .size(d)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = s.widgetOpacity))
                .clickable { SystemActions.openClock(context) }
        ) {
            val cal = Calendar.getInstance().apply { timeInMillis = now }
            val r = size.minDimension / 2
            val c = center
            for (i in 0 until 12) {
                rotate(i * 30f, c) {
                    val long = i % 3 == 0
                    drawLine(
                        Color.White.copy(alpha = if (long) 0.9f else 0.5f),
                        Offset(c.x, c.y - r * 0.9f),
                        Offset(c.x, c.y - r * (if (long) 0.76f else 0.82f)),
                        strokeWidth = (if (long) 3.dp else 2.dp).toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
            val sec = cal.get(Calendar.SECOND)
            val min = cal.get(Calendar.MINUTE) + sec / 60f
            val hour = cal.get(Calendar.HOUR) + min / 60f
            fun hand(angle: Float, length: Float, width: Dp, col: Color) = rotate(angle, c) {
                drawLine(col, c, Offset(c.x, c.y - r * length), strokeWidth = width.toPx(), cap = StrokeCap.Round)
            }
            hand(hour * 30f, 0.5f, 5.dp, Color.White)
            hand(min * 6f, 0.7f, 3.5.dp, Color.White)
            hand(sec * 6f, 0.78f, 1.5.dp, accent)
            drawCircle(accent, radius = 4.dp.toPx(), center = c)
        }
        Text(
            format("EEEMMMd", now),
            color = color,
            fontSize = 13.sp,
            style = TextStyle(shadow = textShadow),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 0.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}
