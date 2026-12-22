package com.example.shakelight

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val Green = Color(0xFF3DDC84)
private val Blue = Color(0xFF64B5F6)

// ===================================================================== root

@Composable
fun AppRoot() {
    val cfg by Store.config.collectAsState()
    AppTheme(cfg.theme, accentColor(cfg)) {
        val ctx = LocalContext.current
        var crash by remember { mutableStateOf(CrashLog.read(ctx)) }
        var page by remember { mutableStateOf(0) }
        BackHandler(enabled = page == 1) { page = 0 }

        // Status and navigation bar icons must follow the app theme, not the phone's.
        val dark = isDark(cfg.theme, androidx.compose.foundation.isSystemInDarkTheme())
        val view = LocalView.current
        SideEffect {
            val w = (view.context as? ComponentActivity)?.window
            if (w != null) {
                val ctl = WindowCompat.getInsetsController(w, view)
                ctl.isAppearanceLightStatusBars = !dark
                ctl.isAppearanceLightNavigationBars = !dark
            }
        }

        // Surface sets the default text colour, so text is readable in both themes.
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground,
        ) {
            Box(Modifier.fillMaxSize()) {
                if (page == 0) MainScreen(onSettings = { page = 1 }) else SettingsScreen(onBack = { page = 0 })
                ScreenLight()
            }
        }
        crash?.let { text ->
            AlertDialog(
                onDismissRequest = {},
                title = { Text("ShakeLight crashed last time") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text(text, fontSize = 11.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { copyText(ctx, text) }) { Text("Copy") } },
                dismissButton = { TextButton(onClick = { CrashLog.clear(ctx); crash = null }) { Text("Dismiss") } },
            )
        }
    }
}

/** Full-screen white light for the "Screen" mode. */
@Composable
private fun ScreenLight() {
    val cfg by Store.config.collectAsState()
    val lit by Torch.lit.collectAsState()
    val on = lit && cfg.mode == Mode.SCREEN
    val activity = LocalContext.current as ComponentActivity
    DisposableEffect(on, cfg.brightnessPct) {
        val w = activity.window
        if (on) {
            val lp = w.attributes
            lp.screenBrightness = (cfg.brightnessPct / 100f).coerceIn(0.05f, 1f)
            w.attributes = lp
            w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            val lp = w.attributes
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            w.attributes = lp
            w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    if (on) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.White)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                    Torch.turnOff()
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Text("Tap to turn off", color = Color.Gray, modifier = Modifier.padding(40.dp))
        }
    }
}

private fun statusText(s: Engine.Status) = when (s) {
    Engine.Status.OFF -> "Shake is off"
    Engine.Status.APP_ONLY -> "Listening while app is open"
    Engine.Status.ALWAYS -> "Always listening"
    Engine.Status.POCKET -> "In pocket, paused"
    Engine.Status.PAUSED_NIGHT -> "Paused until evening"
    Engine.Status.PAUSED_BATTERY -> "Paused, low battery"
}

private fun statusColor(s: Engine.Status) = when (s) {
    Engine.Status.ALWAYS, Engine.Status.APP_ONLY -> Green
    Engine.Status.POCKET -> Blue
    Engine.Status.OFF -> Color.Gray
    else -> Red
}

// ==================================================================== main

@Composable
fun MainScreen(onSettings: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val lit by Torch.lit.collectAsState()
    val status by Engine.status.collectAsState()
    val cs = MaterialTheme.colorScheme
    val canLight = Torch.available || cfg.mode == Mode.SCREEN

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(cs.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.FlashlightOn, null, tint = cs.primary, modifier = Modifier.size(30.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("ShakeLight", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(statusColor(status)))
                    Spacer(Modifier.width(8.dp))
                    Text(statusText(status), color = cs.onSurfaceVariant, fontSize = 14.sp)
                }
            }
            IconButton(
                onClick = onSettings,
                modifier = Modifier.size(52.dp).border(1.dp, cs.outline, CircleShape),
            ) { Icon(Icons.Filled.Tune, "Settings") }
        }

        Spacer(Modifier.weight(1f))
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            PowerButton(lit, canLight) { Torch.toggle() }
        }
        Spacer(Modifier.height(24.dp))

        // Permission state is re-read every time the app comes back to the front.
        val ctx = LocalContext.current
        var tick by remember { mutableIntStateOf(0) }
        val activity = ctx as ComponentActivity
        DisposableEffect(activity) {
            val obs = LifecycleEventObserver { _, e ->
                if (e == Lifecycle.Event.ON_RESUME) {
                    tick++
                    Engine.refresh()
                }
            }
            activity.lifecycle.addObserver(obs)
            onDispose { activity.lifecycle.removeObserver(obs) }
        }
        val activityOk = remember(tick) { hasActivityPermission(ctx) }
        val batteryOk = remember(tick) { isBatteryExempt(ctx) }
        val activityLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            tick++
            Engine.refresh()
            // Denied for good (or denied twice): the system prompt will not show again.
            if (!granted && !activity.shouldShowRequestPermissionRationale(Manifest.permission.ACTIVITY_RECOGNITION)) {
                openAppSettings(ctx)
            }
        }

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PermButton(Icons.Filled.DirectionsWalk, "Activity access", activityOk) {
                if (activityOk || Build.VERSION.SDK_INT < 29) openAppSettings(ctx)
                else activityLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (lit) "Light on" else "Light off",
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                val hint = when {
                    !canLight -> "No flashlight found on this device"
                    cfg.shakeEnabled -> {
                        val n = if (cfg.shakes == 2) "two" else "three"
                        val g = if (cfg.gesture == Gesture.SHAKE) "shakes" else "chops"
                        "Tap, or give it $n quick $g"
                    }
                    else -> "Tap to switch the light"
                }
                Text(hint, color = cs.onSurfaceVariant, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            PermButton(Icons.Filled.BatteryChargingFull, "Battery optimization", batteryOk) {
                requestBatteryExemption(ctx, batteryOk)
            }
        }

        // Warnings name whatever is missing.
        val warnings = buildList {
            if (!activityOk) add("Activity access not granted, walking protection may not work")
            if (!batteryOk) add("Battery optimization still on, it may stop in the background")
            if (cfg.shakeEnabled && cfg.algos == 0) add("No detection method selected, shaking won't switch the light")
        }
        if (warnings.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            warnings.forEach {
                Text(
                    it, color = Red, fontSize = 12.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.weight(1f))

        ModeTabs(cfg.mode)
        Spacer(Modifier.height(12.dp))
        BrightnessCard(cfg.brightnessPct)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(Icons.Filled.Vibration, "Shake", if (cfg.shakeEnabled) "On" else "Off", cfg.shakeEnabled) {
                Store.update { it.copy(shakeEnabled = !it.shakeEnabled) }
            }
            QuickTile(Icons.Filled.Shield, "Protection", if (cfg.protection) "On" else "Off", cfg.protection) {
                Store.update { it.copy(protection = !it.protection) }
            }
            QuickTile(
                Icons.Filled.Timer, "Auto-off",
                if (cfg.autoOffMin == 0) "Off" else "${cfg.autoOffMin} min", cfg.autoOffMin != 0,
            ) {
                val opts = listOf(0, 1, 5, 10, 30)
                val next = opts[(opts.indexOf(cfg.autoOffMin) + 1) % opts.size]
                Store.update { it.copy(autoOffMin = next) }
            }
            QuickTile(Icons.Filled.NightsStay, "Background", if (cfg.background) "On" else "Off", cfg.background) {
                Store.update { it.copy(background = !it.background) }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PowerButton(lit: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "pulse").animateFloat(
        initialValue = 0.10f,
        targetValue = 0.28f,
        animationSpec = infiniteRepeatable(tween(1300), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(290.dp)) {
        Box(
            Modifier.size(290.dp).clip(CircleShape)
                .background(if (lit) cs.primary.copy(alpha = pulse * 0.5f) else Color.Transparent)
                .border(1.dp, cs.outline.copy(alpha = 0.5f), CircleShape)
        )
        Box(
            Modifier.size(250.dp).clip(CircleShape)
                .background(if (lit) cs.primary.copy(alpha = pulse) else Color.Transparent)
                .border(1.dp, cs.outline.copy(alpha = 0.7f), CircleShape)
        )
        Box(
            Modifier
                .size(210.dp)
                .clip(CircleShape)
                .background(
                    if (lit) Brush.radialGradient(
                        listOf(lerp(cs.primary, Color.White, 0.4f), cs.primary, lerp(cs.primary, Color.Black, 0.25f))
                    )
                    else Brush.radialGradient(listOf(cs.surfaceVariant, cs.surface))
                )
                .border(1.dp, if (lit) cs.primary else cs.outline, CircleShape)
                .clickable(enabled = enabled, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (lit) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                contentDescription = "Toggle light",
                tint = if (lit) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.size(88.dp),
            )
        }
    }
}

@Composable
private fun ModeTabs(mode: Mode) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(cs.surface).border(1.dp, cs.outline, shape).padding(6.dp)
    ) {
        Mode.entries.forEach { m ->
            val sel = m == mode
            val tint = if (sel) cs.primary else cs.onSurfaceVariant
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (sel) cs.primary.copy(alpha = 0.16f) else Color.Transparent)
                    .clickable { Torch.setMode(m) }
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (m) {
                    Mode.TORCH -> Icon(Icons.Filled.FlashlightOn, null, tint = tint, modifier = Modifier.size(24.dp))
                    Mode.STROBE -> Icon(Icons.Filled.Bolt, null, tint = tint, modifier = Modifier.size(24.dp))
                    Mode.SOS -> Text("SOS", color = tint, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.height(24.dp))
                    Mode.SCREEN -> Icon(Icons.Filled.LightMode, null, tint = tint, modifier = Modifier.size(24.dp))
                }
                Text(
                    when (m) {
                        Mode.TORCH -> "Torch"
                        Mode.STROBE -> "Strobe"
                        Mode.SOS -> "SOS"
                        Mode.SCREEN -> "Screen"
                    },
                    color = tint, fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun BrightnessCard(pct: Int) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(cs.surface).border(1.dp, cs.outline, shape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.BrightnessMedium, null, tint = cs.onSurfaceVariant)
        Slider(
            value = pct.toFloat(),
            onValueChange = { Torch.setBrightness(it.roundToInt()) },
            valueRange = 1f..100f,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
            colors = SliderDefaults.colors(activeTrackColor = cs.primary, thumbColor = cs.onSurface),
        )
        Text("$pct%", fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.QuickTile(
    icon: ImageVector, label: String, value: String, active: Boolean, onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .weight(1f)
            .clip(shape)
            .background(cs.surface)
            .border(1.dp, if (active) cs.primary.copy(alpha = 0.6f) else cs.outline, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp))
                .background(if (active) cs.primary.copy(alpha = 0.16f) else cs.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (active) cs.primary else cs.onSurfaceVariant) }
        Spacer(Modifier.height(8.dp))
        Text(label, color = cs.onSurfaceVariant, fontSize = 12.sp)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

// ====================================================== permission helpers

private fun hasActivityPermission(ctx: Context) =
    Build.VERSION.SDK_INT < 29 ||
        ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

private fun isBatteryExempt(ctx: Context) =
    (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)

private fun openAppSettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

private fun requestBatteryExemption(ctx: Context, alreadyExempt: Boolean) {
    val list = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        if (alreadyExempt) {
            ctx.startActivity(list)
        } else {
            ctx.startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    } catch (_: Exception) {
        try {
            ctx.startActivity(list)
        } catch (_: Exception) {
        }
    }
}

/** Small square button on the main screen. Glows red while its permission is missing. */
@Composable
private fun PermButton(icon: ImageVector, description: String, granted: Boolean, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val pulse by rememberInfiniteTransition(label = "permPulse").animateFloat(
        initialValue = 0.12f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "permPulseAlpha",
    )
    val shape = RoundedCornerShape(16.dp)
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(60.dp)) {
        if (!granted) Box(Modifier.size(60.dp).clip(RoundedCornerShape(20.dp)).background(Red.copy(alpha = pulse)))
        Box(
            Modifier
                .size(46.dp)
                .clip(shape)
                .background(if (granted) cs.surfaceVariant else Red.copy(alpha = 0.18f))
                .border(1.dp, if (granted) cs.primary.copy(alpha = 0.6f) else Red, shape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, description, tint = if (granted) cs.primary else Red, modifier = Modifier.size(24.dp))
        }
    }
}

// ================================================================ settings

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val cs = MaterialTheme.colorScheme
    var showForce by remember { mutableStateOf(false) }
    var showListen by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = cs.primary) }
            Text(
                "Settings", fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                color = cs.primary, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showHelp = true }) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, "Help", tint = cs.primary)
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel("SHAKE", Modifier.weight(1f))
                TextButton(onClick = { showForce = true }) {
                    Icon(Icons.Filled.Sensors, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Test", fontWeight = FontWeight.SemiBold)
                }
            }
            Panel {
                ToggleRow(Icons.Filled.Vibration, "Shake to toggle", null, cfg.shakeEnabled) {
                    Store.update { c -> c.copy(shakeEnabled = it) }
                }
                Divider()
                SegRow(Icons.Filled.SwapHoriz, "Gesture", listOf("Shake", "Chop"), cfg.gesture.ordinal) {
                    Store.update { c -> c.copy(gesture = Gesture.entries[it]) }
                }
                Divider()
                NavRow(Icons.Filled.Speed, "Force", String.format(Locale.US, "%.1f g", cfg.forceG)) {
                    showForce = true
                }
                Divider()
                SegRow(
                    Icons.Filled.Repeat,
                    if (cfg.gesture == Gesture.SHAKE) "Shakes" else "Chops",
                    listOf("Twice", "3 times"),
                    if (cfg.shakes == 2) 0 else 1,
                ) { Store.update { c -> c.copy(shakes = if (it == 0) 2 else 3) } }
                Divider()
                ToggleRow(
                    Icons.Filled.Shield, "Accident protection",
                    "Ignores walking steps and drops", cfg.protection,
                ) { Store.update { c -> c.copy(protection = it) } }
                Divider()
                ToggleRow(
                    Icons.Filled.PhoneAndroid, "Pocket guard",
                    "Ignores shakes and switches the light off when the phone is in a pocket",
                    cfg.pocketGuard,
                ) { Store.update { c -> c.copy(pocketGuard = it) } }
                Divider()
                SliderRow(
                    Icons.Filled.Timer, "Confirm delay",
                    "Wait after a gesture before switching. Shorter is faster, longer is safer in a pocket",
                    cfg.confirmMs.toFloat(), 100f..600f,
                    String.format(Locale.US, "%.2f s", cfg.confirmMs / 1000f),
                ) { v -> Store.update { c -> c.copy(confirmMs = (v / 10f).roundToInt() * 10) } }
            }

            SectionLabel("DETECTION")
            Panel {
                Algo.entries.forEachIndexed { i, a ->
                    if (i > 0) Divider()
                    ToggleRow(Icons.Filled.Sensors, a.title, a.blurb, (cfg.algos and a.bit) != 0) { on ->
                        Store.update { c ->
                            c.copy(algos = if (on) c.algos or a.bit else c.algos and a.bit.inv())
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { showForce = true }) {
                        Icon(Icons.Filled.Sensors, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (cfg.algos == 0) {
                Text(
                    "No detection method selected. Shaking won't switch the light.",
                    color = Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            Text(
                "The light switches when any enabled method fires. Test shows all three side by side. " +
                    "Running more than one at a time can cause misfires, so Flick alone is recommended.",
                color = cs.onSurfaceVariant, fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )

            SectionLabel("APPEARANCE")
            Panel {
                SegRow(
                    Icons.Filled.DarkMode, "Theme",
                    listOf("Dark", "Light", "System"),
                    when (cfg.theme) { ThemePref.DARK -> 0; ThemePref.LIGHT -> 1; ThemePref.SYSTEM -> 2 },
                ) {
                    Store.update { c -> c.copy(theme = listOf(ThemePref.DARK, ThemePref.LIGHT, ThemePref.SYSTEM)[it]) }
                }
                Divider()
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowIcon(Icons.Filled.Palette)
                        Spacer(Modifier.width(14.dp))
                        Text("Accent colour", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    AccentRow(cfg) { showPicker = true }
                }
            }

            SectionLabel("LIGHT")
            Panel {
                val autoOpts = listOf(0, 1, 5, 10, 30)
                SegRow(
                    Icons.Filled.Timer, "Auto-off",
                    listOf("Off", "1m", "5m", "10m", "30m"),
                    autoOpts.indexOf(cfg.autoOffMin).coerceAtLeast(0),
                ) { Store.update { c -> c.copy(autoOffMin = autoOpts[it]) } }
                Divider()
                SegRow(
                    Icons.Filled.Vibration, "Vibration",
                    listOf("Off", "Light", "Strong"), cfg.vibration.ordinal,
                ) { Store.update { c -> c.copy(vibration = Vib.entries[it]) } }
            }

            SectionLabel("BACKGROUND")
            Panel {
                ToggleRow(
                    Icons.Filled.NightsStay, "Work in background",
                    "Shake works when closed or locked", cfg.background,
                ) { Store.update { c -> c.copy(background = it) } }
                Divider()
                val listenValue = buildString {
                    append(if (cfg.onlyAtNight) "Only at night" else "Always")
                    if (cfg.pauseBelowPct > 0) append(", pause below ${cfg.pauseBelowPct}%")
                }
                NavRow(Icons.Filled.BatteryAlert, "When to listen", listenValue) { showListen = true }
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (showForce) ForceSheet { showForce = false }
    if (showListen) ListenSheet { showListen = false }
    if (showHelp) HelpDialog { showHelp = false }
    if (showPicker) {
        ColorPickerDialog(
            initial = Color(cfg.customAccent),
            onDismiss = { showPicker = false },
            onApply = { argb ->
                Store.update { c -> c.copy(accent = 8, customAccent = argb) }
                showPicker = false
            },
        )
    }
}

// ------------------------------------------------------------------ accent

@Composable
private fun AccentRow(cfg: Config, onCustom: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val rainbow = remember {
        Brush.sweepGradient(
            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
        )
    }
    Row(Modifier.fillMaxWidth()) {
        Accents.forEachIndexed { i, color ->
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(if (cfg.accent == i) 3.dp else 1.dp, if (cfg.accent == i) cs.onSurface else cs.outline, CircleShape)
                        .clickable { Store.update { c -> c.copy(accent = i) } },
                )
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            val sel = cfg.accent == 8
            Box(
                Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(rainbow)
                    .border(if (sel) 3.dp else 1.dp, if (sel) cs.onSurface else cs.outline, CircleShape)
                    .clickable(onClick = onCustom),
                contentAlignment = Alignment.Center,
            ) {
                if (sel) Box(Modifier.size(11.dp).clip(CircleShape).background(Color(cfg.customAccent).copy(alpha = 1f)))
            }
        }
    }
}

/** Colour wheel (hue and saturation), brightness slider, and typed R, G, B or hex values. */
@Composable
private fun ColorPickerDialog(initial: Color, onDismiss: () -> Unit, onApply: (Int) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val start = remember {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(initial.toArgb(), hsv)
        hsv
    }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }

    fun argb() = android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value))
    fun hex(c: Int) = String.format(Locale.US, "%02X%02X%02X", (c shr 16) and 255, (c shr 8) and 255, c and 255)

    val first = argb()
    var rT by remember { mutableStateOf(((first shr 16) and 255).toString()) }
    var gT by remember { mutableStateOf(((first shr 8) and 255).toString()) }
    var bT by remember { mutableStateOf((first and 255).toString()) }
    var hexT by remember { mutableStateOf(hex(first)) }

    fun syncTexts() {
        val c = argb()
        rT = ((c shr 16) and 255).toString()
        gT = ((c shr 8) and 255).toString()
        bT = (c and 255).toString()
        hexT = hex(c)
    }

    /** Typed values go the other way: update the wheel and the other text fields. */
    fun fromRgb(r: Int, g: Int, b: Int, except: Char) {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(r, g, b, hsv)
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        if (except != 'r') rT = r.toString()
        if (except != 'g') gT = g.toString()
        if (except != 'b') bT = b.toString()
        if (except != 'h') hexT = hex(0xFF000000.toInt() or (r shl 16) or (g shl 8) or b)
    }

    val current = Color(argb())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom colour") },
        confirmButton = { TextButton(onClick = { onApply(argb() or 0xFF000000.toInt()) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(
                    Modifier
                        .size(220.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                fun pick(pos: Offset) {
                                    val radius = size.width / 2f
                                    val dx = pos.x - radius
                                    val dy = pos.y - radius
                                    val d = sqrt(dx * dx + dy * dy)
                                    hue = ((Math.toDegrees(atan2(dy, dx).toDouble()) + 360.0) % 360.0).toFloat()
                                    sat = (d / radius).coerceIn(0f, 1f)
                                    syncTexts()
                                }
                                pick(down.position)
                                do {
                                    val ev = awaitPointerEvent()
                                    ev.changes.forEach { ch ->
                                        if (ch.pressed) {
                                            pick(ch.position)
                                            ch.consume()
                                        }
                                    }
                                } while (ev.changes.any { it.pressed })
                            }
                        },
                ) {
                    val radius = size.minDimension / 2f
                    drawCircle(
                        Brush.sweepGradient(
                            listOf(0f, 60f, 120f, 180f, 240f, 300f, 360f).map { Color.hsv(it % 360f, 1f, 1f) }
                        ),
                        radius,
                    )
                    drawCircle(Brush.radialGradient(listOf(Color.White, Color.Transparent), radius = radius), radius)
                    drawCircle(Color.Black.copy(alpha = 1f - value), radius)
                    val ang = Math.toRadians(hue.toDouble())
                    val pos = Offset(
                        radius + (cos(ang) * sat * radius).toFloat(),
                        radius + (sin(ang) * sat * radius).toFloat(),
                    )
                    drawCircle(current, 13.dp.toPx(), pos)
                    drawCircle(Color.White, 13.dp.toPx(), pos, style = Stroke(3.dp.toPx()))
                    drawCircle(Color.Black.copy(alpha = 0.5f), 15.dp.toPx(), pos, style = Stroke(1.dp.toPx()))
                }
                Spacer(Modifier.height(8.dp))
                Slider(
                    value = value,
                    onValueChange = { value = it; syncTexts() },
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(activeTrackColor = current, thumbColor = cs.onSurface),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(current)
                            .border(1.dp, cs.outline, RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = hexT,
                        onValueChange = { t ->
                            val clean = t.removePrefix("#").uppercase().filter { it in "0123456789ABCDEF" }.take(6)
                            hexT = clean
                            if (clean.length == 6) {
                                val v = clean.toInt(16)
                                fromRgb((v shr 16) and 255, (v shr 8) and 255, v and 255, 'h')
                            }
                        },
                        label = { Text("Hex") },
                        prefix = { Text("#") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val num = KeyboardOptions(keyboardType = KeyboardType.Number)
                    OutlinedTextField(
                        value = rT, label = { Text("R") }, singleLine = true, keyboardOptions = num,
                        modifier = Modifier.weight(1f),
                        onValueChange = { t ->
                            val d = t.filter { it.isDigit() }.take(3)
                            rT = d
                            d.toIntOrNull()?.let { if (it in 0..255) fromRgb(it, gT.toIntOrNull() ?: 0, bT.toIntOrNull() ?: 0, 'r') }
                        },
                    )
                    OutlinedTextField(
                        value = gT, label = { Text("G") }, singleLine = true, keyboardOptions = num,
                        modifier = Modifier.weight(1f),
                        onValueChange = { t ->
                            val d = t.filter { it.isDigit() }.take(3)
                            gT = d
                            d.toIntOrNull()?.let { if (it in 0..255) fromRgb(rT.toIntOrNull() ?: 0, it, bT.toIntOrNull() ?: 0, 'g') }
                        },
                    )
                    OutlinedTextField(
                        value = bT, label = { Text("B") }, singleLine = true, keyboardOptions = num,
                        modifier = Modifier.weight(1f),
                        onValueChange = { t ->
                            val d = t.filter { it.isDigit() }.take(3)
                            bT = d
                            d.toIntOrNull()?.let { if (it in 0..255) fromRgb(rT.toIntOrNull() ?: 0, gT.toIntOrNull() ?: 0, it, 'b') }
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.padding(top = 18.dp, bottom = 8.dp, start = 4.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.5.sp,
    )
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(cs.surface).border(1.dp, cs.outline, shape)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
private fun Divider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), modifier = Modifier.padding(start = 54.dp))
}

@Composable
private fun RowIcon(icon: ImageVector) {
    val cs = MaterialTheme.colorScheme
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(cs.primary.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = cs.primary, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun ToggleRow(
    icon: ImageVector, title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (subtitle != null) Text(subtitle, color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = cs.primary, checkedThumbColor = cs.onPrimary),
        )
    }
}

@Composable
private fun SliderRow(
    icon: ImageVector, title: String, subtitle: String,
    value: Float, range: ClosedFloatingPointRange<Float>, label: String, onChange: (Float) -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RowIcon(icon)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = cs.onSurfaceVariant, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Text(label, color = cs.primary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(activeTrackColor = cs.primary, thumbColor = cs.onSurface),
        )
    }
}

@Composable
private fun NavRow(icon: ImageVector, title: String, value: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(value, color = cs.primary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Icon(Icons.Filled.ChevronRight, null, tint = cs.onSurfaceVariant)
    }
}

@Composable
private fun SegRow(
    icon: ImageVector, title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        RowIcon(icon)
        Spacer(Modifier.width(14.dp))
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(92.dp))
        Segmented(options, selected, onSelect, Modifier.weight(1f))
    }
}

@Composable
private fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Row(modifier.clip(shape).background(cs.surfaceVariant).padding(4.dp)) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (sel) cs.background else Color.Transparent)
                    .border(
                        if (sel) BorderStroke(1.dp, cs.outline) else BorderStroke(0.dp, Color.Transparent),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(i) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (sel) cs.onSurface else cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

// ================================================================= sheets

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForceSheet(onDismiss: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val live by Engine.liveG.collectAsState()
    val hits by Engine.testHits.collectAsState()
    val algoHits by Engine.algoHits.collectAsState()
    val algoFlash by Engine.algoFlash.collectAsState()
    val cs = MaterialTheme.colorScheme

    DisposableEffect(Unit) {
        Engine.setTestMode(true)
        onDispose { Engine.setTestMode(false) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()
        ) {
            val unit = if (cfg.gesture == Gesture.SHAKE) "shake" else "chop"
            Text(if (cfg.gesture == Gesture.SHAKE) "Shake force" else "Chop force", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                "Try it now. The bar shows how hard you are moving the phone. All three methods run side by side below; the light does not switch while this is open.",
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            LiveMeter(live, cfg.forceG, 8f)
            Spacer(Modifier.height(12.dp))
            Algo.entries.forEachIndexed { i, a ->
                AlgoRow(a.title, algoHits.getOrElse(i) { 0 }, (algoFlash and a.bit) != 0, (cfg.algos and a.bit) != 0)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                if (hits > 0) "Detected $hits time${if (hits == 1) "" else "s"}" else
                    "Give it ${if (cfg.shakes == 2) "two" else "three"} quick ${unit}s. A short pause between them is fine.",
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (cfg.gesture == Gesture.SHAKE)
                    "Each shake is a quick back-and-forth that passes the line. Higher force means you have to shake harder."
                else
                    "Only the fast flick counts. The slower return stroke is ignored, so a lopsided chop works. Higher force means a harder flick.",
                color = cs.onSurfaceVariant, fontSize = 13.sp,
            )
            Spacer(Modifier.height(20.dp))
            val presets = listOf("Gentle" to 2.5f, "Normal" to 4.0f, "Firm" to 6.0f)
            val presetIdx = presets.indexOfFirst { abs(it.second - cfg.forceG) < 0.05f }
            Row(Modifier.fillMaxWidth()) {
                Text("Force", color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (presetIdx < 0) Text("Custom", color = cs.primary, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(8.dp))
            Segmented(presets.map { it.first }, presetIdx, { Store.update { c -> c.copy(forceG = presets[it].second) } })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = cfg.forceG,
                    onValueChange = { v -> Store.update { c -> c.copy(forceG = (v * 10).roundToInt() / 10f) } },
                    valueRange = 1.5f..8f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(activeTrackColor = cs.primary, thumbColor = cs.onSurface),
                )
                Spacer(Modifier.width(12.dp))
                Text(String.format(Locale.US, "%.1f g", cfg.forceG), fontWeight = FontWeight.SemiBold)
            }
            Text("Drag for an exact force", color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AlgoRow(name: String, hits: Int, flashing: Boolean, enabled: Boolean) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(if (flashing) cs.primary else cs.outline))
        Spacer(Modifier.width(12.dp))
        Text(name, modifier = Modifier.weight(1f), fontWeight = if (enabled) FontWeight.SemiBold else FontWeight.Normal)
        if (enabled) Text("on", color = cs.primary, fontSize = 12.sp)
        Spacer(Modifier.width(12.dp))
        Text("$hits", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.width(36.dp))
    }
}

@Composable
private fun LiveMeter(live: Float, threshold: Float, max: Float) {
    val cs = MaterialTheme.colorScheme
    val frac = (live / max).coerceIn(0f, 1f)
    val tf = (threshold / max).coerceIn(0f, 1f)
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(40.dp).clip(RoundedCornerShape(14.dp)).background(cs.surfaceVariant)
    ) {
        Box(
            Modifier.fillMaxHeight().fillMaxWidth(frac)
                .background(if (live >= threshold) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.45f))
        )
        Box(Modifier.offset(x = maxWidth * tf).width(3.dp).fillMaxHeight().background(cs.onSurface))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListenSheet(onDismiss: () -> Unit) {
    val cfg by Store.config.collectAsState()
    val cs = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text("When to listen", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("Save battery by listening only when you need the light.", color = cs.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Panel {
                ToggleRow(
                    Icons.Filled.NightsStay, "Only at night", "Background listening from 18:00 to 07:00",
                    cfg.onlyAtNight,
                ) { Store.update { c -> c.copy(onlyAtNight = it) } }
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Filled.BatteryAlert)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Pause on low battery", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text("Stops background shake below this level until you charge", color = cs.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
                val opts = listOf(0, 10, 15, 20, 30)
                Spacer(Modifier.height(10.dp))
                Segmented(
                    listOf("Off", "10%", "15%", "20%", "30%"),
                    opts.indexOf(cfg.pauseBelowPct).coerceAtLeast(0),
                    { Store.update { c -> c.copy(pauseBelowPct = opts[it]) } },
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("While the app is open, shake always works.", color = cs.onSurfaceVariant)
        }
    }
}

@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
        title = { Text("How it works") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Shake (or chop) the phone to switch the light. Open Settings > Test to see your live force and tune it.")
                Text("Brightness follows the system flashlight level in both directions, so changing it in the quick panel moves the slider here.")
                Text("Pocket guard: when the proximity sensor is covered (and it is dark, or the light is on) the app ignores shakes and turns the light off. This is the app's own sensor check, not Samsung's setting.")
                Text("Accident protection ignores steps and drops. Steps need the Physical activity permission: tap the walking button on the main screen to grant it.")
                Text("Tap the battery button on the main screen so Android does not stop the app in the background.")
            }
        },
    )
}
