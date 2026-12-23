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
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.filled.Language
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private val Green = Color(0xFF3DDC84)
private val Blue = Color(0xFF64B5F6)

/**
 * Pop-up windows (dialogs and sheets) get their own copy of the activity context, which has the
 * phone's language. Wrapping their content in this puts the app's chosen language back.
 */
@Composable
private fun InLanguage(content: @Composable () -> Unit) {
    val cfg by Store.config.collectAsState()
    val act = LocalAct.current
    val lctx = remember(act, cfg.language) { act.localized(cfg.language) }
    CompositionLocalProvider(LocalContext provides lctx, content = content)
}

// ===================================================================== root

@Composable
fun AppRoot() {
    val cfg by Store.config.collectAsState()
    val baseCtx = LocalContext.current
    val lctx = remember(baseCtx, cfg.language) { baseCtx.localized(cfg.language) }
    val act = baseCtx as ComponentActivity
    CompositionLocalProvider(
        LocalContext provides lctx,
        LocalAct provides act,
        LocalOnBackPressedDispatcherOwner provides act,
        LocalActivityResultRegistryOwner provides act,
    ) {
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
                EggOverlay()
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
}

/**
 * Easter egg: a stack of cards shown once on first launch. Closing the top card slides it away
 * and reveals the next one underneath.
 */
@Composable
private fun EggOverlay() {
    val ctx = LocalContext.current
    var cards by remember { mutableStateOf<List<EggCard>?>(null) }
    LaunchedEffect(Unit) { cards = Eggs.pending(ctx) }
    val list = cards ?: return
    var index by remember { mutableIntStateOf(0) }
    if (index >= list.size) return

    val slide = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val next: () -> Unit = {
        if (!slide.isRunning) {
            scope.launch {
                slide.animateTo(1f, tween(260))
                index++
                slide.snapTo(0f)
            }
        }
    }
    BackHandler(enabled = true) { next() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            val cardHeight = maxHeight * 0.5f
            Box(Modifier.fillMaxWidth().height(cardHeight)) {
                // Deepest card first so the top card is drawn last.
                for (k in minOf(list.size - 1, index + 2) downTo index) {
                    val layer: Modifier = if (k == index) {
                        Modifier.graphicsLayer {
                            translationX = -slide.value * size.width * 1.2f
                            rotationZ = -6f * slide.value
                            alpha = 1f - slide.value
                        }
                    } else {
                        Modifier.graphicsLayer {
                            val d = (k - index) - slide.value
                            translationY = d * 16.dp.toPx()
                            scaleX = 1f - 0.05f * d
                            scaleY = 1f - 0.05f * d
                            alpha = 1f - 0.25f * d
                        }
                    }
                    EggCardView(
                        card = list[k],
                        number = k + 1,
                        total = list.size,
                        showContent = k == index,
                        onOk = next,
                        modifier = Modifier.fillMaxSize().then(layer),
                    )
                }
            }
        }
    }
}

@Composable
private fun EggCardView(
    card: EggCard, number: Int, total: Int, showContent: Boolean, onOk: () -> Unit, modifier: Modifier,
) {
    val cs = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .clip(shape)
            .background(cs.surface)
            .border(1.dp, cs.primary.copy(alpha = 0.6f), shape)
            .padding(22.dp)
    ) {
        if (showContent) {
            Text("$number / $total", color = cs.onSurfaceVariant, fontSize = 13.sp, modifier = Modifier.align(Alignment.End))
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    card.text,
                    fontSize = card.sizeSp.sp,
                    lineHeight = (card.sizeSp * 1.15f).sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = cs.onSurface,
                )
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cs.primary)
                    .clickable(onClick = onOk)
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("OK", color = cs.onPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        }
    }
}

/** Full-screen white light for the "Screen" mode. */
@Composable
private fun ScreenLight() {
    val cfg by Store.config.collectAsState()
    val lit by Torch.lit.collectAsState()
    val on = lit && cfg.mode == Mode.SCREEN
    val activity = LocalAct.current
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
            Text(stringResource(R.string.tap_off), color = Color.Gray, modifier = Modifier.padding(40.dp))
        }
    }
}

@Composable
private fun statusText(s: Engine.Status) = stringResource(
    when (s) {
        Engine.Status.OFF -> R.string.status_off
        Engine.Status.APP_ONLY -> R.string.status_app_only
        Engine.Status.ALWAYS -> R.string.status_always
        Engine.Status.POCKET -> R.string.status_pocket
        Engine.Status.PAUSED_NIGHT -> R.string.status_night
        Engine.Status.PAUSED_BATTERY -> R.string.status_battery
    }
)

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
            ) { Icon(Icons.Filled.Tune, stringResource(R.string.settings)) }
        }

        Spacer(Modifier.weight(1f))
        Box(Modifier.align(Alignment.CenterHorizontally)) {
            PowerButton(lit, canLight) { Torch.toggle() }
        }
        Spacer(Modifier.height(24.dp))

        // Permission state is re-read every time the app comes back to the front.
        val ctx = LocalContext.current
        var tick by remember { mutableIntStateOf(0) }
        val activity = LocalAct.current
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
            PermButton(Icons.Filled.DirectionsWalk, stringResource(R.string.perm_activity), activityOk) {
                if (activityOk || Build.VERSION.SDK_INT < 29) openAppSettings(ctx)
                else activityLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(if (lit) R.string.light_on else R.string.light_off),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Spacer(Modifier.height(6.dp))
                val hint = when {
                    !canLight -> stringResource(R.string.hint_no_flash)
                    cfg.shakeEnabled -> stringResource(
                        when {
                            cfg.gesture == Gesture.SHAKE && cfg.shakes == 2 -> R.string.hint_shakes_2
                            cfg.gesture == Gesture.SHAKE -> R.string.hint_shakes_3
                            cfg.shakes == 2 -> R.string.hint_chops_2
                            else -> R.string.hint_chops_3
                        }
                    )
                    else -> stringResource(R.string.hint_tap)
                }
                Text(hint, color = cs.onSurfaceVariant, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
            PermButton(Icons.Filled.BatteryChargingFull, stringResource(R.string.perm_battery), batteryOk) {
                requestBatteryExemption(ctx, batteryOk)
            }
        }

        // Warnings name whatever is missing.
        val wActivity = stringResource(R.string.warn_activity)
        val wBattery = stringResource(R.string.warn_battery)
        val wDetect = stringResource(R.string.warn_nodetect)
        val warnings = buildList {
            if (!activityOk) add(wActivity)
            if (!batteryOk) add(wBattery)
            if (cfg.shakeEnabled && cfg.algos == 0) add(wDetect)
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
        val vOn = stringResource(R.string.v_on)
        val vOff = stringResource(R.string.v_off)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickTile(Icons.Filled.Vibration, stringResource(R.string.shake), if (cfg.shakeEnabled) vOn else vOff, cfg.shakeEnabled) {
                Store.update { it.copy(shakeEnabled = !it.shakeEnabled) }
            }
            QuickTile(Icons.Filled.Shield, stringResource(R.string.protection), if (cfg.protection) vOn else vOff, cfg.protection) {
                Store.update { it.copy(protection = !it.protection) }
            }
            QuickTile(
                Icons.Filled.Timer, stringResource(R.string.auto_off),
                if (cfg.autoOffMin == 0) vOff else stringResource(R.string.minutes_fmt, cfg.autoOffMin), cfg.autoOffMin != 0,
            ) {
                val opts = listOf(0, 1, 5, 10, 30)
                val next = opts[(opts.indexOf(cfg.autoOffMin) + 1) % opts.size]
                Store.update { it.copy(autoOffMin = next) }
            }
            QuickTile(Icons.Filled.NightsStay, stringResource(R.string.background), if (cfg.background) vOn else vOff, cfg.background) {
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
                contentDescription = stringResource(R.string.toggle_light),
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
                    stringResource(
                        when (m) {
                            Mode.TORCH -> R.string.mode_torch
                            Mode.STROBE -> R.string.mode_strobe
                            Mode.SOS -> R.string.mode_sos
                            Mode.SCREEN -> R.string.mode_screen
                        }
                    ),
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
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = cs.primary) }
            Text(
                stringResource(R.string.settings), fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                color = cs.primary, modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showHelp = true }) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, stringResource(R.string.help), tint = cs.primary)
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.shake), Modifier.weight(1f))
                TextButton(onClick = { showForce = true }) {
                    Icon(Icons.Filled.Sensors, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.test), fontWeight = FontWeight.SemiBold)
                }
            }
            Panel {
                ToggleRow(Icons.Filled.Vibration, stringResource(R.string.toggle_shake), null, cfg.shakeEnabled) {
                    Store.update { c -> c.copy(shakeEnabled = it) }
                }
                Divider()
                SegRow(
                    Icons.Filled.SwapHoriz, stringResource(R.string.gesture),
                    listOf(stringResource(R.string.gesture_shake), stringResource(R.string.gesture_chop)), cfg.gesture.ordinal,
                ) {
                    Store.update { c -> c.copy(gesture = Gesture.entries[it]) }
                }
                Divider()
                NavRow(Icons.Filled.Speed, stringResource(R.string.force), String.format(Locale.US, "%.1f g", cfg.forceG)) {
                    showForce = true
                }
                Divider()
                SegRow(
                    Icons.Filled.Repeat,
                    stringResource(if (cfg.gesture == Gesture.SHAKE) R.string.shakes else R.string.chops),
                    listOf(stringResource(R.string.twice), stringResource(R.string.three_times)),
                    if (cfg.shakes == 2) 0 else 1,
                ) { Store.update { c -> c.copy(shakes = if (it == 0) 2 else 3) } }
                Divider()
                ToggleRow(
                    Icons.Filled.Shield, stringResource(R.string.protection_title),
                    stringResource(R.string.protection_desc), cfg.protection,
                ) { Store.update { c -> c.copy(protection = it) } }
                Divider()
                ToggleRow(
                    Icons.Filled.PhoneAndroid, stringResource(R.string.pocket_title),
                    stringResource(R.string.pocket_desc),
                    cfg.pocketGuard,
                ) { Store.update { c -> c.copy(pocketGuard = it) } }
                Divider()
                SliderRow(
                    Icons.Filled.Timer, stringResource(R.string.confirm_title),
                    stringResource(R.string.confirm_desc),
                    cfg.confirmMs.toFloat(), 100f..600f,
                    String.format(Locale.US, "%.2f s", cfg.confirmMs / 1000f),
                ) { v -> Store.update { c -> c.copy(confirmMs = (v / 10f).roundToInt() * 10) } }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(stringResource(R.string.sec_detection), Modifier.weight(1f))
                TextButton(onClick = { showForce = true }) {
                    Icon(Icons.Filled.Sensors, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.test), fontWeight = FontWeight.SemiBold)
                }
            }
            Panel {
                Algo.entries.forEachIndexed { i, a ->
                    if (i > 0) Divider()
                    ToggleRow(Icons.Filled.Sensors, stringResource(a.titleRes), stringResource(a.blurbRes), (cfg.algos and a.bit) != 0) { on ->
                        Store.update { c ->
                            c.copy(algos = if (on) c.algos or a.bit else c.algos and a.bit.inv())
                        }
                    }
                }
            }
            if (cfg.algos == 0) {
                Text(
                    stringResource(R.string.no_detect_settings),
                    color = Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                )
            }
            Text(
                stringResource(R.string.detect_footer),
                color = cs.onSurfaceVariant, fontSize = 13.sp,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )

            SectionLabel(stringResource(R.string.sec_appearance))
            Panel {
                SegRow(
                    Icons.Filled.DarkMode, stringResource(R.string.theme),
                    listOf(stringResource(R.string.theme_dark), stringResource(R.string.theme_light), stringResource(R.string.theme_system)),
                    when (cfg.theme) { ThemePref.DARK -> 0; ThemePref.LIGHT -> 1; ThemePref.SYSTEM -> 2 },
                ) {
                    Store.update { c -> c.copy(theme = listOf(ThemePref.DARK, ThemePref.LIGHT, ThemePref.SYSTEM)[it]) }
                }
                Divider()
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowIcon(Icons.Filled.Palette)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.accent), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    AccentRow(cfg) { showPicker = true }
                }
            }

            SectionLabel(stringResource(R.string.sec_light))
            Panel {
                val autoOpts = listOf(0, 1, 5, 10, 30)
                SegRow(
                    Icons.Filled.Timer, stringResource(R.string.auto_off),
                    listOf(stringResource(R.string.v_off), "1m", "5m", "10m", "30m"),
                    autoOpts.indexOf(cfg.autoOffMin).coerceAtLeast(0),
                ) { Store.update { c -> c.copy(autoOffMin = autoOpts[it]) } }
                Divider()
                SegRow(
                    Icons.Filled.Vibration, stringResource(R.string.vibration),
                    listOf(stringResource(R.string.v_off), stringResource(R.string.vib_light), stringResource(R.string.vib_strong)),
                    cfg.vibration.ordinal,
                ) { Store.update { c -> c.copy(vibration = Vib.entries[it]) } }
            }

            SectionLabel(stringResource(R.string.background))
            Panel {
                ToggleRow(
                    Icons.Filled.NightsStay, stringResource(R.string.work_bg),
                    stringResource(R.string.work_bg_desc), cfg.background,
                ) { Store.update { c -> c.copy(background = it) } }
                Divider()
                val listenValue = stringResource(if (cfg.onlyAtNight) R.string.only_night else R.string.always) +
                    (if (cfg.pauseBelowPct > 0) stringResource(R.string.pause_below_fmt, cfg.pauseBelowPct) else "")
                NavRow(Icons.Filled.BatteryAlert, stringResource(R.string.when_listen), listenValue) { showListen = true }
            }

            SectionLabel(stringResource(R.string.sec_language))
            Panel {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RowIcon(Icons.Filled.Language)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.sec_language), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Segmented(
                        Language.entries.map { it.nativeName },
                        cfg.language.ordinal,
                        { Store.update { c -> c.copy(language = Language.entries[it]) } },
                    )
                }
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
    val sTitle = stringResource(R.string.custom_colour)
    val sApply = stringResource(R.string.apply)
    val sCancel = stringResource(R.string.cancel)
    val sHex = stringResource(R.string.hex)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(sTitle) },
        confirmButton = { TextButton(onClick = { onApply(argb() or 0xFF000000.toInt()) }) { Text(sApply) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(sCancel) } },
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
                        label = { Text(sHex) },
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
        text.uppercase(),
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
            colors = SwitchDefaults.colors(
                checkedTrackColor = cs.primary,
                checkedThumbColor = cs.onPrimary,
                // Off state must stay visible on both themes: light thumb, clear outline.
                uncheckedThumbColor = cs.onSurfaceVariant,
                uncheckedTrackColor = cs.surfaceVariant,
                uncheckedBorderColor = cs.onSurfaceVariant.copy(alpha = 0.7f),
            ),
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
        InLanguage {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()
        ) {
            Text(
                stringResource(if (cfg.gesture == Gesture.SHAKE) R.string.shake_force else R.string.chop_force),
                fontSize = 26.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.force_intro),
                color = cs.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            LiveMeter(live, cfg.forceG, 8f)
            Spacer(Modifier.height(12.dp))
            Algo.entries.forEachIndexed { i, a ->
                AlgoRow(stringResource(a.titleRes), algoHits.getOrElse(i) { 0 }, (algoFlash and a.bit) != 0, (cfg.algos and a.bit) != 0)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                when {
                    hits == 1 -> stringResource(R.string.detected_one)
                    hits > 1 -> stringResource(R.string.detected_n, hits)
                    else -> stringResource(
                        when {
                            cfg.gesture == Gesture.SHAKE && cfg.shakes == 2 -> R.string.give_shakes_2
                            cfg.gesture == Gesture.SHAKE -> R.string.give_shakes_3
                            cfg.shakes == 2 -> R.string.give_chops_2
                            else -> R.string.give_chops_3
                        }
                    )
                },
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                stringResource(if (cfg.gesture == Gesture.SHAKE) R.string.shake_explain else R.string.chop_explain),
                color = cs.onSurfaceVariant, fontSize = 13.sp,
            )
            Spacer(Modifier.height(20.dp))
            val presets = listOf(
                stringResource(R.string.preset_gentle) to 2.5f,
                stringResource(R.string.preset_normal) to 4.0f,
                stringResource(R.string.preset_firm) to 6.0f,
            )
            val presetIdx = presets.indexOfFirst { abs(it.second - cfg.forceG) < 0.05f }
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.force), color = cs.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (presetIdx < 0) Text(stringResource(R.string.custom), color = cs.primary, fontWeight = FontWeight.SemiBold)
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
            Text(stringResource(R.string.drag_hint), color = cs.onSurfaceVariant, fontSize = 13.sp)
        }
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
        if (enabled) Text(stringResource(R.string.on_tag), color = cs.primary, fontSize = 12.sp)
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
        InLanguage {
        Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.when_listen), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.listen_sub), color = cs.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Panel {
                ToggleRow(
                    Icons.Filled.NightsStay, stringResource(R.string.only_night), stringResource(R.string.night_desc),
                    cfg.onlyAtNight,
                ) { Store.update { c -> c.copy(onlyAtNight = it) } }
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    RowIcon(Icons.Filled.BatteryAlert)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(stringResource(R.string.low_batt_title), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.low_batt_desc), color = cs.onSurfaceVariant, fontSize = 13.sp)
                    }
                }
                val opts = listOf(0, 10, 15, 20, 30)
                Spacer(Modifier.height(10.dp))
                Segmented(
                    listOf(stringResource(R.string.v_off), "10%", "15%", "20%", "30%"),
                    opts.indexOf(cfg.pauseBelowPct).coerceAtLeast(0),
                    { Store.update { c -> c.copy(pauseBelowPct = opts[it]) } },
                )
                Spacer(Modifier.height(12.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.while_open), color = cs.onSurfaceVariant)
        }
        }
    }
}

@Composable
private fun HelpDialog(onDismiss: () -> Unit) {
    val gotIt = stringResource(R.string.got_it)
    val title = stringResource(R.string.help_title)
    val lines = listOf(
        stringResource(R.string.help_1), stringResource(R.string.help_2), stringResource(R.string.help_3),
        stringResource(R.string.help_4), stringResource(R.string.help_5),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(gotIt) } },
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                lines.forEach { Text(it) }
            }
        },
    )
}
