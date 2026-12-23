package com.synoptic.logbook

import android.app.Activity
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Google Glass HUD & Apple Design System Palette
// ---------------------------------------------------------------------------
val GlassPitchBlack = Color(0xFF000000)
val GlassHudSurface = Color(0xFF0E141D)
val GlassHudSurfaceVariant = Color(0xFF151F2C)
val GlassHudBorder = Color(0xFF1D2E42)
val GlassHudCyan = Color(0xFF00E5FF)
val GlassHudCyanContainer = Color(0xFF003846)
val GlassHudCyanOnContainer = Color(0xFF80F2FF)
val GlassHudTextPrimary = Color(0xFFFFFFFF)
val GlassHudTextSecondary = Color(0xFF8E9BAE)
val GlassHudGreen = Color(0xFF00E676)
val GlassHudAmber = Color(0xFFFFAB00)
val GlassHudNeonRed = Color(0xFFFF3D71)

val AppleSnowBackground = Color(0xFFE8EEF5)
val AppleSnowSurface = Color(0xFFF8FAFC)
val AppleSnowSurfaceVariant = Color(0xFFFFFFFF)
val AppleSnowAutoSurface = Color(0xFFEFF4FA)
val AppleSnowBorder = Color(0xFFCBD5E1)
val AppleSnowTextPrimary = Color(0xFF0F172A)
val AppleSnowTextSecondary = Color(0xFF475569)
val AppleSystemBlue = Color(0xFF1E40AF)

val SoftDarkBackground = Color(0xFF090D16)
val SoftDarkSurface = Color(0xFF111827)
val SoftDarkSurfaceVariant = Color(0xFF1B2436)
val SoftDarkAutoSurface = Color(0xFF141C2B)
val SoftDarkBorder = Color(0xFF1F2937)
val SoftDarkInputBorder = Color(0xFF334155)
val SoftDarkPrimary = Color(0xFF3B82F6)
val SoftDarkOnPrimary = Color(0xFFFFFFFF)
val SoftDarkPrimaryContainer = Color(0xFF1E3A8A)
val SoftDarkOnPrimaryContainer = Color(0xFFDBEAFE)
val SoftDarkTextPrimary = Color(0xFFF8FAFC)
val SoftDarkTextSecondary = Color(0xFF94A3B8)
val SoftDarkGreen = Color(0xFF10B981)
val SoftDarkAmber = Color(0xFFF59E0B)
val SoftDarkError = Color(0xFFEF4444)

val IconLockOpen: ImageVector by lazy {
    ImageVector.Builder(
        name = "LockOpen",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(12f, 17f)
        curveTo(10.9f, 17f, 10f, 16.1f, 10f, 15f)
        reflectiveCurveTo(10.9f, 13f, 12f, 13f)
        reflectiveCurveTo(14f, 13.9f, 14f, 15f)
        reflectiveCurveTo(13.1f, 17f, 12f, 17f)
        close()
        moveTo(18f, 8f)
        horizontalLineToRelative(-1f)
        verticalLineTo(6f)
        curveTo(17f, 3.24f, 14.76f, 1f, 12f, 1f)
        curveTo(9.56f, 1f, 7.55f, 2.76f, 7.09f, 5.06f)
        lineToRelative(1.96f, 0.44f)
        curveTo(9.3f, 3.94f, 10.53f, 3f, 12f, 3f)
        curveTo(13.66f, 3f, 15f, 4.34f, 15f, 6f)
        verticalLineToRelative(2f)
        horizontalLineTo(6f)
        curveTo(4.9f, 8f, 4f, 8.9f, 4f, 10f)
        verticalLineToRelative(10f)
        curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
        horizontalLineToRelative(12f)
        curveTo(17.1f, 22f, 18f, 21.1f, 18f, 20f)
        verticalLineTo(10f)
        curveTo(18f, 8.9f, 17.1f, 8f, 16f, 8f)
        close()
    }.build()
}

val IconEditNote: ImageVector by lazy {
    ImageVector.Builder(
        name = "EditNote",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(3f, 10f)
        horizontalLineToRelative(11f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(3f, 6f)
        horizontalLineToRelative(11f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(3f, 14f)
        horizontalLineToRelative(7f)
        verticalLineToRelative(2f)
        horizontalLineTo(3f)
        close()
        moveTo(20.71f, 14.04f)
        curveTo(21.1f, 13.65f, 21.1f, 13.02f, 20.71f, 12.63f)
        lineToRelative(-1.34f, -1.34f)
        curveTo(18.97f, 10.9f, 18.34f, 10.9f, 17.95f, 11.29f)
        lineToRelative(-1.14f, 1.14f)
        lineToRelative(2.76f, 2.76f)
        lineToRelative(1.14f, -1.15f)
        close()
        moveTo(12f, 19.88f)
        verticalLineTo(22f)
        horizontalLineToRelative(2.12f)
        lineToRelative(6.12f, -6.12f)
        lineToRelative(-2.12f, -2.12f)
        lineTo(12f, 19.88f)
        close()
    }.build()
}

val IconFlashlight: ImageVector by lazy {
    ImageVector.Builder(
        name = "Flashlight",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).path(fill = SolidColor(Color.White)) {
        moveTo(6f, 2f)
        horizontalLineToRelative(12f)
        verticalLineToRelative(3f)
        horizontalLineTo(6f)
        close()
        moveTo(6f, 7f)
        horizontalLineToRelative(12f)
        verticalLineToRelative(1f)
        lineToRelative(-2f, 3f)
        verticalLineToRelative(11f)
        horizontalLineTo(8f)
        verticalLineTo(11f)
        lineTo(6f, 8f)
        close()
        moveTo(12f, 13.5f)
        curveToRelative(-0.83f, 0f, -1.5f, 0.67f, -1.5f, 1.5f)
        reflectiveCurveToRelative(0.67f, 1.5f, 1.5f, 1.5f)
        reflectiveCurveToRelative(1.5f, -0.67f, 1.5f, -1.5f)
        reflectiveCurveToRelative(-0.67f, -1.5f, -1.5f, -1.5f)
        close()
    }.build()
}

private val GlassDarkColorScheme = darkColorScheme(
    primary = GlassHudCyan,
    onPrimary = Color.Black,
    primaryContainer = GlassHudCyanContainer,
    onPrimaryContainer = GlassHudCyanOnContainer,
    background = GlassPitchBlack,
    onBackground = GlassHudTextPrimary,
    surface = GlassHudSurface,
    onSurface = GlassHudTextPrimary,
    surfaceVariant = GlassHudSurfaceVariant,
    onSurfaceVariant = GlassHudTextSecondary,
    outline = Color(0xFF00E5FF).copy(alpha = 0.28f),
    error = GlassHudNeonRed,
    onError = Color.Black
)

private val AppleLightColorScheme = lightColorScheme(
    primary = AppleSystemBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    background = AppleSnowBackground,
    onBackground = AppleSnowTextPrimary,
    surface = AppleSnowSurface,
    onSurface = AppleSnowTextPrimary,
    surfaceVariant = AppleSnowSurfaceVariant,
    onSurfaceVariant = AppleSnowTextSecondary,
    outline = AppleSnowBorder,
    error = SoftDarkError,
    onError = Color.White
)

private val SoftDarkColorScheme = darkColorScheme(
    primary = SoftDarkPrimary,
    onPrimary = SoftDarkOnPrimary,
    primaryContainer = SoftDarkPrimaryContainer,
    onPrimaryContainer = SoftDarkOnPrimaryContainer,
    background = SoftDarkBackground,
    onBackground = SoftDarkTextPrimary,
    surface = SoftDarkSurface,
    onSurface = SoftDarkTextPrimary,
    surfaceVariant = SoftDarkSurfaceVariant,
    onSurfaceVariant = SoftDarkTextSecondary,
    outline = SoftDarkBorder,
    error = SoftDarkError,
    onError = Color(0xFF1F0C11)
)

private fun isSoftDarkTheme(colors: androidx.compose.material3.ColorScheme): Boolean =
    colors.background == SoftDarkBackground

private fun themeGreen(colors: androidx.compose.material3.ColorScheme): Color =
    if (isSoftDarkTheme(colors)) SoftDarkGreen else GlassHudGreen

private fun themeAmber(colors: androidx.compose.material3.ColorScheme): Color =
    if (isSoftDarkTheme(colors)) SoftDarkAmber else GlassHudAmber

// ---------------------------------------------------------------------------
// Focus chain (FKey & FOCUS_CHAIN live in ObservationViewModel.kt)
val LocalIsScreenLocked = compositionLocalOf { false }
private val LocalCellFieldColors = staticCompositionLocalOf<TextFieldColors?> { null }

private data class CompactMetrics(
    val screenMarginH: Dp = 12.dp,
    val screenMarginV: Dp = 4.dp,
    val sectionGap: Dp = 6.dp,
    val cardPaddingH: Dp = 10.dp,
    val cardPaddingV: Dp = 6.dp,
    val rowGap: Dp = 5.dp,
    val fieldHeight: Dp = 44.dp
)

private val LocalCompactMetrics = staticCompositionLocalOf { CompactMetrics() }

/** Computes viewport-fitted spacing and field height so all 5 synoptic cards fit without scrolling. */
private fun computeCompactMetrics(availH: Dp): CompactMetrics {
    val h = availH.value
    val sectionGap = (h * 0.008f).coerceIn(4f, 8f)
    val cardPadV = (h * 0.007f).coerceIn(4f, 8f)
    val rowGap = (h * 0.006f).coerceIn(3f, 6f)
    val topChromeH = 82f
    val cardsChromeH = (4f * sectionGap) + (5f * (cardPadV * 2f + 15f)) + (4f * rowGap)
    val fieldHeight = ((h - topChromeH - cardsChromeH) / 9f).coerceIn(38f, 52f)
    return CompactMetrics(
        screenMarginH = 12.dp,
        screenMarginV = 4.dp,
        sectionGap = sectionGap.dp,
        cardPaddingH = 10.dp,
        cardPaddingV = cardPadV.dp,
        rowGap = rowGap.dp,
        fieldHeight = fieldHeight.dp
    )
}

private val REGEX_INT_SIGNED = Regex("^-?\\d*$")
private val REGEX_DECIMAL_1 = Regex("^-?\\d*(\\.\\d{0,1})?$")
private val REGEX_DECIMAL_2 = Regex("^-?\\d*(\\.\\d{0,2})?$")
private val REGEX_DECIMAL_ANY = Regex("^-?\\d*(\\.\\d*)?$")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: ObservationViewModel = viewModel()
            val drawerState = rememberDrawerState(DrawerValue.Closed)
            val scope = rememberCoroutineScope()
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current
            val activity = LocalContext.current as? Activity

            // Keep screen on while one-tap screen lock is active
            DisposableEffect(vm.isScreenLocked.value) {
                if (vm.isScreenLocked.value) {
                    activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Lifecycle sync: on resume, check if synoptic window rolled over; on pause, flush unsaved edits
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> vm.onResume()
                        Lifecycle.Event.ON_PAUSE -> vm.flushSave()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            // System back press / gesture navigation handlers
            BackHandler(enabled = vm.showSideNotepad.value) {
                vm.showSideNotepad.value = false
            }
            BackHandler(enabled = drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
            BackHandler(enabled = vm.currentScreen.value == AppScreen.HISTORY) {
                vm.openForm()
            }

            // Light, Soft Dark & Google Glass HUD Theme from Settings
            MaterialTheme(
                colorScheme = when (vm.themeMode.value) {
                    AppThemeMode.LIGHT -> AppleLightColorScheme
                    AppThemeMode.SOFT_DARK -> SoftDarkColorScheme
                    AppThemeMode.GLASS_HUD -> GlassDarkColorScheme
                }
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        gesturesEnabled = !vm.isScreenLocked.value,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = MaterialTheme.colorScheme.surface,
                                drawerContentColor = MaterialTheme.colorScheme.onSurface
                            ) {
                                // Inset Drawer header
                                Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                                    Text(
                                        "Synoptic Pad",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = (-0.5).sp
                                        )
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "Surface Meteorological Logbook",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            letterSpacing = 0.2.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                // History navigation target
                                NavigationDrawerItem(
                                    label = { Text("History") },
                                    icon = { Icon(Icons.Filled.List, contentDescription = null) },
                                    selected = vm.currentScreen.value == AppScreen.HISTORY,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        vm.openHistory()
                                    }
                                )

                                // Settings modal trigger (themes, Glass HUD, limits, cursor flow, picker options, updates)
                                NavigationDrawerItem(
                                    label = {
                                        Column {
                                            Text("Settings")
                                            Text(
                                                "${vm.themeMode.value.label} · v${vm.currentAppVersion}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                    selected = vm.showSettingsDialog.value,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        vm.showSettingsDialog.value = true
                                    }
                                )

                                // Share app download link (constant latest-release URL)
                                NavigationDrawerItem(
                                    label = {
                                        Column {
                                            Text("Share App")
                                            Text(
                                                "Send download link",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    icon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        UpdateManager.shareApp(context)
                                    }
                                )
                            }
                        }
                    ) {
                        when (vm.currentScreen.value) {
                            AppScreen.FORM -> LogbookScreen(vm) {
                                scope.launch { drawerState.open() }
                            }
                            AppScreen.HISTORY -> HistoryScreen(vm) {
                                scope.launch { drawerState.open() }
                            }
                        }
                    }

                    // Settings Dialog (Themes, Glass HUD, Validation Limits, Cursor Flow, Edit Picker, Updates)
                    if (vm.showSettingsDialog.value) {
                        SettingsDialog(
                            vm = vm,
                            onDismiss = { vm.showSettingsDialog.value = false }
                        )
                    }

                    // Aggressive OTA Update Dialog
                    if (vm.showUpdateDialog.value && vm.updateInfo.value != null) {
                        val info = vm.updateInfo.value!!
                        val progress = vm.downloadProgress.value
                        val isDownloading = progress != null

                        AlertDialog(
                            onDismissRequest = {
                                if (!isDownloading) vm.showUpdateDialog.value = false
                            },
                            shape = RoundedCornerShape(20.dp),
                            title = {
                                Text(
                                    text = "Update Available!",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge
                                )
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "A new version (${info.version}) is available.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (info.changelog.isNotBlank()) {
                                        Text(
                                            info.changelog,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isDownloading) {
                                        Spacer(Modifier.height(8.dp))
                                        LinearProgressIndicator(
                                            progress = progress ?: 0f,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Text(
                                            "Downloading: ${((progress ?: 0f) * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    vm.updateStatusMessage.value?.let { statusMsg ->
                                        Text(
                                            text = statusMsg,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = { vm.startDownloadAndUpdate(context) },
                                    enabled = !isDownloading
                                ) {
                                    Text(
                                        "Update Now!",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = { vm.showUpdateDialog.value = false },
                                    enabled = !isDownloading
                                ) {
                                    Text("Later")
                                }
                            }
                        )
                    }

                    // Validation & Limits Dialog
                    if (vm.showLimitsDialog.value) {
                        ValidationLimitsDialog(
                            limits = vm.validationLimits.value,
                            onSave = { newLimits ->
                                vm.updateLimits(newLimits)
                                vm.showLimitsDialog.value = false
                            },
                            onDismiss = { vm.showLimitsDialog.value = false }
                        )
                    }

                    // Add Custom Input Box Dialog
                    if (vm.showAddCustomFieldDialog.value) {
                        AddCustomFieldDialog(
                            onAdd = { label, type, unit ->
                                vm.addCustomFieldTemplate(label, type, unit)
                                vm.showAddCustomFieldDialog.value = false
                            },
                            onDismiss = { vm.showAddCustomFieldDialog.value = false }
                        )
                    }

                    // Per-Box Cursor Flow Dialog (Option B)
                    if (vm.showCursorFlowDialog.value) {
                        CursorFlowDialog(
                            overrides = vm.cursorNextOverrides.value,
                            onSetTarget = { from, target -> vm.setCursorNextTarget(from, target) },
                            onResetAll = { vm.resetAllCursorFlow() },
                            onDismiss = { vm.showCursorFlowDialog.value = false }
                        )
                    }

                    // Editable Picker & Note Tag Options Dialog
                    if (vm.showOptionsEditorDialog.value) {
                        OptionsEditorDialog(
                            selectedCategory = vm.editingOptionCategory.value,
                            onSelectCategory = { vm.editingOptionCategory.value = it },
                            items = vm.optionsStateFor(vm.editingOptionCategory.value).value,
                            onAdd = { text -> vm.addEditableOption(vm.editingOptionCategory.value, text) },
                            onRename = { idx, text -> vm.renameEditableOption(vm.editingOptionCategory.value, idx, text) },
                            onMove = { idx, delta -> vm.moveEditableOption(vm.editingOptionCategory.value, idx, delta) },
                            onRemove = { idx -> vm.removeEditableOption(vm.editingOptionCategory.value, idx) },
                            onReset = { vm.resetEditableOptions(vm.editingOptionCategory.value) },
                            onDismiss = { vm.showOptionsEditorDialog.value = false }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogbookScreen(vm: ObservationViewModel, onMenuClick: () -> Unit) {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val context = LocalContext.current
    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    }
    val torchCameraId = remember(cameraManager) {
        try {
            cameraManager?.cameraIdList?.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val isBack = chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                hasFlash && isBack
            } ?: cameraManager?.cameraIdList?.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
            null
        }
    }
    var isFlashlightOn by remember { mutableStateOf(false) }

    DisposableEffect(cameraManager, torchCameraId) {
        if (cameraManager == null || torchCameraId == null) {
            onDispose {}
        } else {
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    if (cameraId == torchCameraId) {
                        isFlashlightOn = enabled
                    }
                }

                override fun onTorchModeUnavailable(cameraId: String) {
                    if (cameraId == torchCameraId) {
                        isFlashlightOn = false
                    }
                }
            }
            cameraManager.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
            onDispose {
                cameraManager.unregisterTorchCallback(callback)
            }
        }
    }

    val isMainSynoptic = vm.isMainSynoptic

    // ---------- Focus chain (auto focus shifting) ----------
    val focusManager = LocalFocusManager.current
    val requesters = remember { FKey.values().associateWith { FocusRequester() } }
    val mainOnlyKeys = remember {
        setOf(FKey.MAX, FKey.MAX_SET, FKey.MIN, FKey.MIN_SET, FKey.EVAP, FKey.WATER)
    }
    val visibleChain = remember(isMainSynoptic) {
        FOCUS_CHAIN.filter { isMainSynoptic || it !in mainOnlyKeys }
    }

    val cursorOverrides = vm.cursorNextOverrides.value

    /** Move focus to the next chosen box (Option B override or default visible sequence); open pickers automatically. */
    fun advanceWith(from: FKey, chain: List<FKey>, overrides: Map<FKey, String>) {
        val nextKey = resolveNextFocusTarget(from, chain, overrides)
        if (nextKey == null) {
            focusManager.clearFocus()
            return
        }
        when (nextKey) {
            FKey.WIND_DIR -> { focusManager.clearFocus(); vm.showWindPicker.value = true }
            FKey.GROUND -> { focusManager.clearFocus(); vm.showGroundPicker.value = true }
            FKey.LOW_OKTA -> { focusManager.clearFocus(); vm.showLowOktaPicker.value = true }
            FKey.MED_OKTA -> { focusManager.clearFocus(); vm.showMedOktaPicker.value = true }
            FKey.HIGH_OKTA -> { focusManager.clearFocus(); vm.showHighOktaPicker.value = true }
            FKey.TOTAL_CLOUD -> { focusManager.clearFocus(); vm.showTotalOktaPicker.value = true }
            else -> runCatching { requesters[nextKey]?.requestFocus() }
        }
    }

    /** Memoized focus links for all cells: requester + onNext (null onNext => ImeAction.Done). */
    val focusLinks = remember(visibleChain, cursorOverrides) {
        FOCUS_CHAIN.associateWith { key ->
            if (resolveNextFocusTarget(key, visibleChain, cursorOverrides) == null) {
                requesters[key] to null
            } else {
                requesters[key] to { advanceWith(key, visibleChain, cursorOverrides) }
            }
        }
    }

    var shortTapUnlockHintTrigger by remember { mutableStateOf(0) }
    var showShortTapUnlockHint by remember { mutableStateOf(false) }

    LaunchedEffect(shortTapUnlockHintTrigger, vm.isScreenLocked.value) {
        if (shortTapUnlockHintTrigger > 0 && vm.isScreenLocked.value) {
            showShortTapUnlockHint = true
            delay(1800L)
            showShortTapUnlockHint = false
        } else {
            showShortTapUnlockHint = false
        }
    }

    val fieldColors = cellFieldColors()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val metrics = computeCompactMetrics(maxHeight)
        CompositionLocalProvider(
            LocalIsScreenLocked provides vm.isScreenLocked.value,
            LocalCellFieldColors provides fieldColors,
            LocalCompactMetrics provides metrics
        ) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .padding(horizontal = metrics.screenMarginH, vertical = metrics.screenMarginV),
                    verticalArrangement = Arrangement.spacedBy(metrics.sectionGap)
                ) {
                TopBarRow(
                    vm = vm,
                    isGlassDark = isGlassDark,
                    focusManager = focusManager,
                    onMenuClick = onMenuClick,
                    onShortTapWhileLocked = { shortTapUnlockHintTrigger++ }
                )

                SubHeaderRow(
                    vm = vm,
                    isGlassDark = isGlassDark,
                    cameraManager = cameraManager,
                    torchCameraId = torchCameraId,
                    isFlashlightOn = isFlashlightOn,
                    onFlashlightChange = { isFlashlightOn = it }
                )

                LockedBanner(
                    isLocked = vm.isScreenLocked.value,
                    showShortTapUnlockHint = showShortTapUnlockHint
                )

                AttachedNotesBanner(vm = vm)

                // ---------------- SECTION 1 ----------------
                SurfaceObservationCard(vm = vm, focusLinks = focusLinks)

                // ---------------- SECTION 2 ----------------
                PressureCard(vm = vm, focusLinks = focusLinks)

                // ---------------- SECTION 3 (0300 & 1200 UTC only) ----------------
                AnimatedVisibility(
                    visible = isMainSynoptic,
                    enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                            expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
                    exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                           shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
                ) {
                    MaxMinCard(vm = vm, focusLinks = focusLinks)
                }

                // ---------------- SECTION 4 ----------------
                RainGroundCard(vm = vm, focusLinks = focusLinks)

                // ---------------- SECTION 5 (0300 & 1200 UTC only) ----------------
                AnimatedVisibility(
                    visible = isMainSynoptic,
                    enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                            expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
                    exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                           shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
                ) {
                    EvapWaterCard(vm = vm, focusLinks = focusLinks)
                }
            }

            // Side Notepad slide-over panel
            AnimatedVisibility(
                visible = vm.showSideNotepad.value,
                enter = fadeIn() + slideInHorizontally(
                    initialOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                ),
                exit = fadeOut() + slideOutHorizontally(
                    targetOffsetX = { it },
                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 380f)
                )
            ) {
                SideNotepadPanel(
                    vm = vm,
                    onClose = { vm.showSideNotepad.value = false }
                )
            }

            MatrixPickerHost(
                vm = vm,
                isGlassDark = isGlassDark,
                onAdvance = { key -> advanceWith(key, visibleChain, cursorOverrides) }
            )
        }
    }
    }

    // ---------------- Delete confirmation ----------------
    DeleteConfirmDialogHost(vm = vm)

    // ---------------- Dialogs ----------------
    HourPickerDialogHost(vm = vm)
}

@Composable
private fun TopBarRow(
    vm: ObservationViewModel,
    isGlassDark: Boolean,
    focusManager: FocusManager,
    onMenuClick: () -> Unit,
    onShortTapWhileLocked: () -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onMenuClick,
                    enabled = !isLocked
                ) {
                    Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                }
                IconButton(
                    onClick = { vm.showDeleteConfirm.value = true },
                    enabled = vm.editingId.value != null && !isLocked
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete this observation")
                }
            }
        }
        SynopticHourCapsule(
            hourText = "${vm.selectedHour} UTC",
            isAuto = vm.isAuto && vm.isAutoDate,
            onClick = { if (!isLocked) vm.showHourPicker.value = true }
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Mini Notepad Button with active Cyan dot indicator
                Box(modifier = Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                    IconButton(
                        onClick = { vm.showSideNotepad.value = true },
                        enabled = !isLocked,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            IconEditNote,
                            contentDescription = "Open Mini Notepad",
                            tint = if (vm.showSideNotepad.value) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (vm.hasAttachedNotes) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                                .size(6.dp)
                                .background(MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(50))
                        )
                    }
                }
                // Screen Lock Pill: 1-Tap to Lock, 2-Second Hold to Unlock
                ScreenLockPillButton(
                    isLocked = isLocked,
                    isGlassDark = isGlassDark,
                    onLock = {
                        focusManager.clearFocus()
                        vm.showSideNotepad.value = false
                        vm.lockScreen()
                    },
                    onUnlock = { vm.unlockScreen() },
                    onShortTapWhileLocked = onShortTapWhileLocked
                )
            }
        }
    }
}

@Composable
private fun SubHeaderRow(
    vm: ObservationViewModel,
    isGlassDark: Boolean,
    cameraManager: CameraManager?,
    torchCameraId: String?,
    isFlashlightOn: Boolean,
    onFlashlightChange: (Boolean) -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    // Collect records here so Room updates only recompose this sub-header rather than the 26 form fields.
    @Suppress("UNUSED_VARIABLE")
    val records = vm.records.collectAsState().value
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isGlassDark -> Color.White.copy(alpha = 0.05f)
                    isSoftDark -> SoftDarkSurfaceVariant.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        isGlassDark -> Color.White.copy(alpha = 0.12f)
                        isSoftDark -> SoftDarkBorder
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    }
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                ) {
                    IconButton(
                        onClick = { vm.goOlder() },
                        enabled = vm.canGoOlder && !isLocked,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowLeft,
                            contentDescription = "Older entry",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = vm.posLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    IconButton(
                        onClick = { vm.goNewer() },
                        enabled = vm.canGoNewer && !isLocked,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            Icons.Filled.KeyboardArrowRight,
                            contentDescription = "Newer entry",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Flashlight toggle button right next to NEW capsule (locked when screen is locked)
            val canToggleFlash = torchCameraId != null && !isLocked
            val flashAmber = themeAmber(MaterialTheme.colorScheme)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    isFlashlightOn -> flashAmber.copy(alpha = 0.22f)
                    isGlassDark -> Color.White.copy(alpha = 0.05f)
                    isSoftDark -> SoftDarkSurfaceVariant.copy(alpha = 0.7f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                },
                border = BorderStroke(
                    1.dp,
                    when {
                        isFlashlightOn -> flashAmber.copy(alpha = 0.75f)
                        isGlassDark -> Color.White.copy(alpha = 0.12f)
                        isSoftDark -> SoftDarkBorder
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                    }
                )
            ) {
                IconButton(
                    onClick = {
                        val camId = torchCameraId ?: return@IconButton
                        val next = !isFlashlightOn
                        try {
                            cameraManager?.setTorchMode(camId, next)
                            onFlashlightChange(next)
                        } catch (_: Exception) {
                            // Ignore if torch unavailable or restricted
                        }
                    },
                    enabled = canToggleFlash,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = IconFlashlight,
                        contentDescription = if (isFlashlightOn) "Turn off flashlight" else "Turn on flashlight",
                        tint = when {
                            !canToggleFlash -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            isFlashlightOn -> flashAmber
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Text(
            text = vm.saveStatus.value ?: "Auto-saves as you type",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LockedBanner(
    isLocked: Boolean,
    showShortTapUnlockHint: Boolean
) {
    if (!isLocked) return
    val bannerScale by animateFloatAsState(
        targetValue = if (showShortTapUnlockHint) 1.02f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "lockBannerPulse"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = bannerScale
                scaleY = bannerScale
            },
        color = MaterialTheme.colorScheme.primary.copy(alpha = if (showShortTapUnlockHint) 0.22f else 0.12f),
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.primary.copy(alpha = if (showShortTapUnlockHint) 0.9f else 0.45f)
        ),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (showShortTapUnlockHint) {
                    "HOLD LOCKED BUTTON FOR 2 SECONDS TO UNLOCK"
                } else {
                    "SCREEN LOCKED • HOLD LOCKED 2s TO UNLOCK"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AttachedNotesBanner(vm: ObservationViewModel) {
    val isLocked = LocalIsScreenLocked.current
    if (!vm.hasAttachedNotes || isLocked) return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { vm.showSideNotepad.value = true },
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                IconEditNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            val previewSnippet = if (vm.remarks.value.isNotBlank()) {
                "Note: " + vm.remarks.value.replace("\n", " ").take(40) + (if (vm.remarks.value.length > 40) "…" else "")
            } else {
                "${vm.customFieldValues.count { it.value.isNotBlank() }} custom reading(s) attached"
            }
            Text(
                previewSnippet,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Text(
                "EDIT",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SurfaceObservationCard(
    vm: ObservationViewModel,
    focusLinks: Map<FKey, Pair<FocusRequester?, (() -> Unit)?>>
) {
    val rowGap = LocalCompactMetrics.current.rowGap
    SectionCard(title = "SURFACE OBSERVATION") {
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("Dry bulb", vm.dryBulb, Modifier.weight(1f), focusLinks[FKey.DRY], isError = vm.dryBulbError)
            DecimalField("Wet bulb", vm.wetBulb, Modifier.weight(1f), focusLinks[FKey.WET], isError = vm.wetBulbError)
            DecimalField("Dew pt", vm.dewPoint, Modifier.weight(1f), focusLinks[FKey.DEW], isAutoComputed = true)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("RH %", vm.rh, Modifier.weight(1f), focusLinks[FKey.RH], isAutoComputed = true)
            DecimalField("Vapour", vm.vapourPressure, Modifier.weight(1f), focusLinks[FKey.VAPOUR], maxDecimals = 2, isAutoComputed = true)
            VisibilityField(vm.visibility, Modifier.weight(1f), focusLinks[FKey.VIS])
        }
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            TextFieldCell("Wind kt", vm.windSpeed, Modifier.weight(1f), focusLinks[FKey.WIND_SPEED], keyboardType = KeyboardType.Number)
            PickerField(
                "Wind dir", vm.windDirection, Modifier.weight(1f), focusLinks[FKey.WIND_DIR]
            ) {
                vm.showWindPicker.value = true
            }
            PickerField("Cloud amt", vm.totalCloud, Modifier.weight(1f), focusLinks[FKey.TOTAL_CLOUD]) {
                vm.showTotalOktaPicker.value = true
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            TextFieldCell("Low cloud", vm.lowCloudType, Modifier.weight(1f), focusLinks[FKey.LOW_CT])
            TextFieldCell("Med cloud", vm.mediumCloudType, Modifier.weight(1f), focusLinks[FKey.MED_CT])
            TextFieldCell("High cloud", vm.highCloudType, Modifier.weight(1f), focusLinks[FKey.HIGH_CT])
        }
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            PickerField("Low okta", vm.lowCloudAmount, Modifier.weight(1f), focusLinks[FKey.LOW_OKTA]) {
                vm.showLowOktaPicker.value = true
            }
            PickerField("Med okta", vm.mediumCloudAmount, Modifier.weight(1f), focusLinks[FKey.MED_OKTA]) {
                vm.showMedOktaPicker.value = true
            }
            PickerField("High okta", vm.highCloudAmount, Modifier.weight(1f), focusLinks[FKey.HIGH_OKTA]) {
                vm.showHighOktaPicker.value = true
            }
        }
    }
}

@Composable
private fun PressureDiffField(
    vm: ObservationViewModel,
    modifier: Modifier = Modifier
) {
    val pressureChange = vm.pressureChange
    val diffColor = when {
        pressureChange.startsWith("+") -> themeGreen(MaterialTheme.colorScheme)
        pressureChange.startsWith("-") -> themeAmber(MaterialTheme.colorScheme)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val diffContainer = when {
        isGlassDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        isSoftDark -> SoftDarkAutoSurface
        else -> AppleSnowAutoSurface
    }
    val diffBorder = when {
        isGlassDark -> MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
        isSoftDark -> SoftDarkBorder
        else -> AppleSnowBorder.copy(alpha = 0.85f)
    }
    CompactOutlinedCell(
        value = pressureChange,
        onValueChange = {},
        label = "Diff",
        readOnly = true,
        textColor = diffColor,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = diffBorder,
            unfocusedBorderColor = diffBorder,
            focusedContainerColor = diffContainer,
            unfocusedContainerColor = diffContainer,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        modifier = modifier
    )
}

@Composable
private fun PressureCard(
    vm: ObservationViewModel,
    focusLinks: Map<FKey, Pair<FocusRequester?, (() -> Unit)?>>
) {
    val rowGap = LocalCompactMetrics.current.rowGap
    SectionCard(title = "PRESSURE (hPa)") {
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("SLP", vm.slp, Modifier.weight(1f), focusLinks[FKey.SLP], isError = vm.slpError)
            DecimalField("Past SLP", vm.pastSlp, Modifier.weight(1f), focusLinks[FKey.PAST_SLP], isError = vm.pastSlpError)
            PressureDiffField(vm = vm, modifier = Modifier.weight(1f))
            DecimalField("MSLP", vm.mslp, Modifier.weight(1f), focusLinks[FKey.MSLP], isAutoComputed = true)
        }
    }
}

@Composable
private fun MaxMinCard(
    vm: ObservationViewModel,
    focusLinks: Map<FKey, Pair<FocusRequester?, (() -> Unit)?>>
) {
    val rowGap = LocalCompactMetrics.current.rowGap
    SectionCard(title = "MAX / MIN TEMPS (°C)") {
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("Max", vm.maxTemp, Modifier.weight(1f), focusLinks[FKey.MAX], isError = vm.maxTempError)
            DecimalField("Max set", vm.maxTempAfterSet, Modifier.weight(1f), focusLinks[FKey.MAX_SET], isError = vm.maxTempSetError)
            DecimalField("Min", vm.minTemp, Modifier.weight(1f), focusLinks[FKey.MIN], isError = vm.minTempError)
            DecimalField("Min set", vm.minTempAfterSet, Modifier.weight(1f), focusLinks[FKey.MIN_SET], isError = vm.minTempSetError)
        }
    }
}

@Composable
private fun RainGroundCard(
    vm: ObservationViewModel,
    focusLinks: Map<FKey, Pair<FocusRequester?, (() -> Unit)?>>
) {
    val rowGap = LocalCompactMetrics.current.rowGap
    SectionCard(title = "RAIN & GROUND") {
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("Rain (mm)", vm.rain, Modifier.weight(1f), focusLinks[FKey.RAIN], isError = vm.rainError)
            PickerField("Ground", vm.ground, Modifier.weight(1f), focusLinks[FKey.GROUND]) {
                vm.showGroundPicker.value = true
            }
        }
    }
}

@Composable
private fun EvapWaterCard(
    vm: ObservationViewModel,
    focusLinks: Map<FKey, Pair<FocusRequester?, (() -> Unit)?>>
) {
    val rowGap = LocalCompactMetrics.current.rowGap
    SectionCard(title = "EVAPORATION & WATER") {
        Row(horizontalArrangement = Arrangement.spacedBy(rowGap)) {
            DecimalField("Evaporation (mm)", vm.evaporation, Modifier.weight(1f), focusLinks[FKey.EVAP])
            DecimalField("Water temp", vm.waterTemp, Modifier.weight(1f), focusLinks[FKey.WATER])
        }
    }
}

@Composable
private fun MatrixPickerHost(
    vm: ObservationViewModel,
    isGlassDark: Boolean,
    onAdvance: (FKey) -> Unit
) {
    // Unified Ambidextrous Matrix Picker for all 4 Cloud Amount fields + Wind Dir + Ground
    val activeMatrixPicker = when {
        vm.showTotalOktaPicker.value -> MatrixPickerTarget(
            title = "Total cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = vm.totalCloud.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                vm.totalCloud.value = it
                vm.showTotalOktaPicker.value = false
                onAdvance(FKey.TOTAL_CLOUD)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showTotalOktaPicker.value = false }
        )
        vm.showLowOktaPicker.value -> MatrixPickerTarget(
            title = "Low cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = vm.lowCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                vm.lowCloudAmount.value = it
                vm.showLowOktaPicker.value = false
                onAdvance(FKey.LOW_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showLowOktaPicker.value = false }
        )
        vm.showMedOktaPicker.value -> MatrixPickerTarget(
            title = "Medium cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = vm.mediumCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                vm.mediumCloudAmount.value = it
                vm.showMedOktaPicker.value = false
                onAdvance(FKey.MED_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showMedOktaPicker.value = false }
        )
        vm.showHighOktaPicker.value -> MatrixPickerTarget(
            title = "High cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = vm.highCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                vm.highCloudAmount.value = it
                vm.showHighOktaPicker.value = false
                onAdvance(FKey.HIGH_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showHighOktaPicker.value = false }
        )
        vm.showWindPicker.value -> MatrixPickerTarget(
            title = "Wind direction",
            options = vm.windDirectionOptions.value,
            selected = vm.windDirection.value,
            columns = 3,
            isOkta = false,
            onSelect = {
                vm.windDirection.value = it
                vm.showWindPicker.value = false
                onAdvance(FKey.WIND_DIR)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.WIND_DIR
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showWindPicker.value = false }
        )
        vm.showGroundPicker.value -> MatrixPickerTarget(
            title = "Ground condition",
            options = vm.groundOptions.value,
            selected = vm.ground.value,
            columns = 2,
            isOkta = false,
            onSelect = {
                vm.ground.value = it
                vm.showGroundPicker.value = false
                onAdvance(FKey.GROUND)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.GROUND
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { vm.showGroundPicker.value = false }
        )
        else -> null
    }

    BackHandler(enabled = activeMatrixPicker != null) {
        activeMatrixPicker?.onDismiss?.invoke()
    }

    AnimatedVisibility(
        visible = activeMatrixPicker != null,
        enter = fadeIn(tween(160)),
        exit = fadeOut(tween(140))
    ) {
        activeMatrixPicker?.let { target ->
            OptionMatrixSheet(
                title = target.title,
                options = target.options,
                selected = target.selected,
                columns = target.columns,
                isOkta = target.isOkta,
                thumbDock = vm.oktaThumbDock.value,
                isGlassDark = isGlassDark,
                onSelectDock = { vm.setOktaThumbDock(it) },
                onSelect = target.onSelect,
                onEditOptions = target.onEditOptions,
                onDismiss = target.onDismiss
            )
        }
    }
}

@Composable
private fun DeleteConfirmDialogHost(vm: ObservationViewModel) {
    if (!vm.showDeleteConfirm.value) return
    val records = vm.records.collectAsState().value
    val vi = vm.viewIndex.value
    val v = vi?.let { records.getOrNull(it) }
    AlertDialog(
        onDismissRequest = { vm.showDeleteConfirm.value = false },
        shape = RoundedCornerShape(20.dp),
        title = { Text("Delete this observation?") },
        text = {
            Text(
                if (v != null)
                    "${v.dateUtc} · ${v.synopticHourUtc} UTC will be permanently removed."
                else "This observation will be permanently removed."
            )
        },
        confirmButton = {
            TextButton(onClick = { vm.deleteCurrentRecord() }) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = { vm.showDeleteConfirm.value = false }) { Text("Cancel") }
        }
    )
}

@Composable
private fun HourPickerDialogHost(vm: ObservationViewModel) {
    if (!vm.showHourPicker.value) return
    HourPickerDialog(
        autoHour = vm.autoHour,
        selectedHour = vm.selectedHour,
        isAuto = vm.isAuto,
        selectedDate = vm.selectedDate,
        isAutoDate = vm.isAutoDate,
        onPickHour = { picked ->
            vm.selectHour(picked)
            vm.showHourPicker.value = false
        },
        onPickDate = { pickedDate ->
            vm.setManualDate(pickedDate)
        },
        onDismiss = { vm.showHourPicker.value = false }
    )
}

// ---------------------------------------------------------------------------
// History screen (Milestone 7)
// ---------------------------------------------------------------------------
@Composable
private fun HistoryScreen(vm: ObservationViewModel, onMenuClick: () -> Unit) {
    val records = vm.records.collectAsState().value
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .padding(8.dp)
    ) {
        // Header bar with hamburger + title + export + back
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
            }
            Text(
                "History",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (records.isNotEmpty()) {
                IconButton(onClick = { vm.exportCsv(context) }) {
                    Icon(Icons.Filled.Share, contentDescription = "Export to CSV")
                }
            }
            IconButton(onClick = { vm.openForm() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back to form")
            }
        }
        Text(
            "${records.size} saved observation(s) · tap one to open it in the form",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(4.dp))

        if (records.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Text(
                    "No observations saved yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
            val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
            val primaryColor = MaterialTheme.colorScheme.primary
            val outlineColor = MaterialTheme.colorScheme.outline
            val cardBorder = remember(isGlassDark, isSoftDark, primaryColor, outlineColor) {
                BorderStroke(
                    1.dp,
                    when {
                        isGlassDark -> primaryColor.copy(alpha = 0.25f)
                        isSoftDark -> SoftDarkBorder
                        else -> outlineColor.copy(alpha = 0.5f)
                    }
                )
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { it.id }) { rec ->
                    val summary = remember(rec) {
                        buildString {
                            append("MSLP ")
                            append(rec.mslp.ifBlank { "—" })
                            append(" hPa · Wind ")
                            append(rec.windSpeedKt.ifBlank { "–" })
                            append(" kt @ ")
                            append(rec.windDirectionCode.ifBlank { "–" })
                            append(" · Temp ")
                            append(rec.dryBulbC.ifBlank { "–" })
                            append(" °C")
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.openRecord(rec) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        rec.dateUtc,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.2).sp
                                        )
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            "${rec.synopticHourUtc} UTC",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            ),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                summary,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = (-0.1).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Building blocks: Apple HIG Proportional Tabular & Inset Grouped System
// ---------------------------------------------------------------------------
/** Shared input typography: clean proportional system font with optical weights and tight tracking. */
private val CellTextStyle = TextStyle(
    fontSize = 15.sp,
    fontWeight = FontWeight.SemiBold,
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum",
    letterSpacing = (-0.2).sp
)

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val metrics = LocalCompactMetrics.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isGlassDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                isSoftDark -> SoftDarkBorder
                else -> AppleSnowBorder.copy(alpha = 0.8f)
            }
        ),
        tonalElevation = if (isGlassDark) 1.dp else 0.dp,
        shadowElevation = when {
            isGlassDark -> 0.dp
            isSoftDark -> 6.dp
            else -> 3.dp
        }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = metrics.cardPaddingH, vertical = metrics.cardPaddingV),
            verticalArrangement = Arrangement.spacedBy(metrics.rowGap)
        ) {
            Text(
                (if (isGlassDark) "●  " else "") + title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun cellFieldColors(isAutoComputed: Boolean = false): androidx.compose.material3.TextFieldColors {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = when {
            isGlassDark -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            isSoftDark -> if (isAutoComputed) SoftDarkBorder else SoftDarkInputBorder
            else -> if (isAutoComputed) AppleSnowBorder.copy(alpha = 0.85f) else AppleSnowBorder
        },
        focusedContainerColor = when {
            isGlassDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            isSoftDark -> Color(0xFF1F2B40)
            else -> Color(0xFFF0F6FF)
        },
        unfocusedContainerColor = when {
            isGlassDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
            isSoftDark -> if (isAutoComputed) SoftDarkAutoSurface else SoftDarkSurfaceVariant
            else -> if (isAutoComputed) AppleSnowAutoSurface else AppleSnowSurfaceVariant
        },
        errorBorderColor = MaterialTheme.colorScheme.error,
        errorContainerColor = MaterialTheme.colorScheme.error.copy(alpha = if (isSoftDark) 0.16f else 0.08f),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Compact outlined cell sized by LocalCompactMetrics so all 5 cards fit on screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactOutlinedCell(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    isError: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    colors: TextFieldColors = LocalCellFieldColors.current ?: cellFieldColors(),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester? = null
) {
    val metrics = LocalCompactMetrics.current
    val interactionSource = remember { MutableInteractionSource() }
    val fontSize = if (metrics.fieldHeight < 42.dp) 13.sp else 14.sp
    val labelSize = if (metrics.fieldHeight < 42.dp) 10.sp else 11.sp
    val shape = RoundedCornerShape(12.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        readOnly = readOnly,
        singleLine = true,
        textStyle = CellTextStyle.copy(fontSize = fontSize, color = textColor),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .height(metrics.fieldHeight)
            .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier),
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value,
                visualTransformation = VisualTransformation.None,
                innerTextField = innerTextField,
                label = { Text(label, maxLines = 1, fontSize = labelSize) },
                singleLine = true,
                enabled = true,
                isError = isError,
                interactionSource = interactionSource,
                colors = colors,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                container = {
                    OutlinedTextFieldDefaults.ContainerBox(
                        enabled = true,
                        isError = isError,
                        interactionSource = interactionSource,
                        colors = colors,
                        shape = shape
                    )
                }
            )
        }
    )
}

/** Free-text field (used for cloud types, e.g. Cu, Sc, St, and wind speed). */
@Composable
private fun TextFieldCell(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    CompactOutlinedCell(
        value = state.value,
        onValueChange = { state.value = it },
        label = label,
        readOnly = isLocked,
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        focusRequester = focusLink?.first,
        modifier = modifier
    )
}

internal fun isValidUnsignedIntegerInput(raw: String): Boolean =
    raw.all { it.isDigit() }

internal fun isValidSignedIntegerInput(raw: String): Boolean =
    REGEX_INT_SIGNED.matches(raw)

internal fun decimalInputRegex(maxDecimals: Int): Regex = when {
    maxDecimals <= 0 -> REGEX_INT_SIGNED
    maxDecimals == 1 -> REGEX_DECIMAL_1
    maxDecimals == 2 -> REGEX_DECIMAL_2
    else -> Regex("^-?\\d*(\\.\\d{0,$maxDecimals})?$")
}

internal fun isValidDecimalInput(raw: String, maxDecimals: Int = 1): Boolean =
    raw.isEmpty() || decimalInputRegex(maxDecimals).matches(raw)

/** Numeric decimal field, defaulting to 1 decimal place (allows a leading minus for temps). */
@Composable
private fun DecimalField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    isError: Boolean = false,
    maxDecimals: Int = 1,
    isAutoComputed: Boolean = false
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    val decimalRegex = remember(maxDecimals) { decimalInputRegex(maxDecimals) }
    CompactOutlinedCell(
        value = state.value,
        onValueChange = { raw ->
            if (raw.isEmpty() || decimalRegex.matches(raw)) state.value = raw
        },
        label = label,
        readOnly = isLocked,
        isError = isError,
        colors = if (isAutoComputed) cellFieldColors(isAutoComputed = true) else (LocalCellFieldColors.current ?: cellFieldColors()),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        focusRequester = focusLink?.first,
        modifier = modifier
    )
}

/** Visibility: meteorological codes, two digits, 90–99 only. */
@Composable
private fun VisibilityField(
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    CompactOutlinedCell(
        value = state.value,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(2)
            state.value = when {
                digits.isEmpty() -> ""
                digits.length == 1 -> if (digits == "9") digits else state.value
                else -> if (digits.toInt() in 90..99) digits else state.value
            }
        },
        label = "Visibility",
        readOnly = isLocked,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        focusRequester = focusLink?.first,
        modifier = modifier
    )
}

/** Read-only field that opens a picker dialog when tapped anywhere on it. */
@Composable
private fun PickerField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    onClick: () -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    Box(modifier) {
        CompactOutlinedCell(
            value = state.value,
            onValueChange = {},
            label = label,
            readOnly = true,
            keyboardOptions = KeyboardOptions(
                imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusLink?.second?.invoke() },
                onDone = { fm.clearFocus() }
            ),
            focusRequester = focusLink?.first
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable {
                    if (!isLocked) {
                        fm.clearFocus()
                        onClick()
                    }
                }
        )
    }
}

private data class MatrixPickerTarget(
    val title: String,
    val options: List<String>,
    val selected: String,
    val columns: Int,
    val isOkta: Boolean,
    val onSelect: (String) -> Unit,
    val onEditOptions: () -> Unit,
    val onDismiss: () -> Unit
)

@Composable
private fun OptionMatrixSheet(
    title: String,
    options: List<String>,
    selected: String,
    columns: Int,
    isOkta: Boolean,
    thumbDock: OktaThumbDock,
    isGlassDark: Boolean,
    onSelectDock: (OktaThumbDock) -> Unit,
    onSelect: (String) -> Unit,
    onEditOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val (gridRows, hasSlash) = remember(options, columns, isOkta) {
        if (isOkta) {
            splitOktaMatrixOptions(options)
        } else {
            options.chunked(columns.coerceAtLeast(1)) to false
        }
    }

    val targetBias = when (thumbDock) {
        OktaThumbDock.LEFT -> -1f
        OktaThumbDock.CENTER -> 0f
        OktaThumbDock.RIGHT -> 1f
    }
    val animatedBias by animateFloatAsState(
        targetValue = targetBias,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "oktaDockBias"
    )
    val animatedWidthFraction by animateFloatAsState(
        targetValue = if (thumbDock == OktaThumbDock.CENTER) 1f else 0.78f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 400f),
        label = "oktaDockWidth"
    )

    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)
    val sheetBg = if (isGlassDark) Color(0xFF0C131D) else MaterialTheme.colorScheme.surface
    val tileBg = when {
        isGlassDark -> Color(0xFF15202E)
        isSoftDark -> SoftDarkSurfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    }
    val tileBorder = when {
        isGlassDark -> Color(0xFF24354B)
        isSoftDark -> SoftDarkInputBorder
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Dimmed backdrop scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(24.dp),
            color = sheetBg,
            border = BorderStroke(1.dp, if (isSoftDark) SoftDarkBorder else accent.copy(alpha = 0.45f)),
            shadowElevation = 18.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .background(
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            RoundedCornerShape(99.dp)
                        )
                )
                Spacer(Modifier.height(10.dp))

                // Header + Edit button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            "Remembers your preferred thumb side",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .clickable { onEditOptions() },
                        color = accent.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit okta options",
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                "Edit",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Ambidextrous L / Center / R Thumb Reach Selector
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isGlassDark) Color(0xFF090E16) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, tileBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "THUMB REACH",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            OktaThumbDock.values().forEach { mode ->
                                val isSel = mode == thumbDock
                                Surface(
                                    modifier = Modifier.clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectDock(mode)
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isSel) accent.copy(alpha = 0.2f) else tileBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) accent else tileBorder
                                    )
                                ) {
                                    Text(
                                        mode.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Thumb-docked Matrix Container
                Box(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .align(BiasAlignment(animatedBias, 0f))
                            .fillMaxWidth(animatedWidthFraction),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            gridRows.forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { opt ->
                                        val isSel = opt == selected
                                        val sub = if (isOkta) oktaSkyMeaning(opt) else ""
                                        val tileInteraction = remember { MutableInteractionSource() }
                                        val pressed by tileInteraction.collectIsPressedAsState()
                                        val tileScale by animateFloatAsState(
                                            targetValue = if (pressed) 0.93f else 1f,
                                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
                                            label = "matrixTileScale"
                                        )
                                        val tileHeight = when {
                                            isOkta && thumbDock == OktaThumbDock.CENTER -> 58.dp
                                            isOkta -> 52.dp
                                            thumbDock == OktaThumbDock.CENTER -> 50.dp
                                            else -> 46.dp
                                        }
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(tileHeight)
                                                .graphicsLayer {
                                                    scaleX = tileScale
                                                    scaleY = tileScale
                                                }
                                                .clickable(
                                                    interactionSource = tileInteraction,
                                                    indication = null
                                                ) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onSelect(opt)
                                                },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (isSel) accent.copy(alpha = 0.2f) else tileBg,
                                            border = BorderStroke(
                                                if (isSel) 1.5.dp else 1.dp,
                                                if (isSel) accent else tileBorder
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = if (!isOkta && isSel) "$opt ✓" else opt,
                                                    style = if (isOkta) {
                                                        MaterialTheme.typography.titleLarge.copy(
                                                            fontSize = if (opt.length <= 2) 20.sp else 13.sp,
                                                            fontWeight = FontWeight.ExtraBold
                                                        )
                                                    } else {
                                                        MaterialTheme.typography.labelLarge.copy(
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    },
                                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = if (isOkta) 1 else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                                if (sub.isNotEmpty()) {
                                                    Text(
                                                        text = if (isSel) "$sub ✓" else sub,
                                                        style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                                                        color = if (isSel) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    repeat((columns - rowItems.size).coerceAtLeast(0)) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        // Bottom Row: '/' Obscured (2 cols) + Close (1 col)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (hasSlash) {
                                val isSlashSel = selected == "/"
                                Surface(
                                    modifier = Modifier
                                        .weight(2f)
                                        .height(48.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelect("/")
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSlashSel) accent.copy(alpha = 0.2f) else amber.copy(alpha = 0.1f),
                                    border = BorderStroke(
                                        if (isSlashSel) 1.5.dp else 1.dp,
                                        if (isSlashSel) accent else amber.copy(alpha = 0.45f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "/",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                            color = if (isSlashSel) accent else amber
                                        )
                                        Spacer(Modifier.width(7.dp))
                                        Text(
                                            if (isSlashSel) "Obscured ✓" else "Sky Obscured",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSlashSel) accent else amber
                                        )
                                    }
                                }
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable { onDismiss() },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isGlassDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = BorderStroke(1.dp, tileBorder)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        "Close",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Top bar lock pill & synoptic hour capsule
// ---------------------------------------------------------------------------
@Composable
private fun ScreenLockPillButton(
    isLocked: Boolean,
    isGlassDark: Boolean,
    onLock: () -> Unit,
    onUnlock: () -> Unit,
    onShortTapWhileLocked: () -> Unit
) {
    val currentOnLock by rememberUpdatedState(onLock)
    val currentOnUnlock by rememberUpdatedState(onUnlock)
    val currentOnShortTapWhileLocked by rememberUpdatedState(onShortTapWhileLocked)
    val haptic = LocalHapticFeedback.current
    val holdProgress = remember { Animatable(0f) }
    var isHoldingToUnlock by remember { mutableStateOf(false) }
    var isPressed by remember { mutableStateOf(false) }

    LaunchedEffect(isLocked) {
        isHoldingToUnlock = false
        isPressed = false
        holdProgress.snapTo(0f)
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 420f),
        label = "lockPillScale"
    )

    val remainingSeconds = unlockRemainingSeconds(holdProgress.value)
    val labelText = when {
        !isLocked -> "LOCK"
        isHoldingToUnlock -> "HOLD ${remainingSeconds}s"
        else -> "LOCKED"
    }

    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    val accent = MaterialTheme.colorScheme.primary
    val bgColor = when {
        isLocked -> accent.copy(alpha = 0.22f)
        isGlassDark -> Color.White.copy(alpha = 0.08f)
        isSoftDark -> SoftDarkSurfaceVariant
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    val borderColor = when {
        isLocked -> accent
        isGlassDark -> Color.White.copy(alpha = 0.18f)
        isSoftDark -> SoftDarkInputBorder
        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    }
    val contentTint = if (isLocked) accent else MaterialTheme.colorScheme.onSurface

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .height(32.dp)
            .widthIn(min = 82.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = if (isLocked) {
                    "Screen locked. Press and hold for 2 seconds to unlock."
                } else {
                    "Lock screen"
                }
                onClick(label = if (isLocked) "Unlock screen" else "Lock screen") {
                    if (!isLocked) currentOnLock() else currentOnShortTapWhileLocked()
                    true
                }
                onLongClick(label = "Unlock screen") {
                    if (isLocked) {
                        currentOnUnlock()
                        true
                    } else {
                        false
                    }
                }
            }
            .pointerInput(isLocked) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        isPressed = true
                        if (!isLocked) {
                            val up = waitForUpOrCancellation()
                            isPressed = false
                            if (up != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                currentOnLock()
                            }
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            isHoldingToUnlock = true
                            var unlocked = false
                            val holdJob = launch {
                                holdProgress.snapTo(0f)
                                holdProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(
                                        durationMillis = UNLOCK_HOLD_DURATION_MS.toInt(),
                                        easing = LinearEasing
                                    )
                                )
                                unlocked = true
                                isHoldingToUnlock = false
                                isPressed = false
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                holdProgress.snapTo(0f)
                                currentOnUnlock()
                            }
                            waitForUpOrCancellation()
                            isPressed = false
                            if (!unlocked) {
                                holdJob.cancel()
                                isHoldingToUnlock = false
                                currentOnShortTapWhileLocked()
                                launch {
                                    holdProgress.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMedium)
                                    )
                                }
                            }
                        }
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (isLocked && holdProgress.value > 0f) {
                Box(
                    modifier = Modifier.matchParentSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(holdProgress.value)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    )
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isLocked) Icons.Filled.Lock else IconLockOpen,
                    contentDescription = null,
                    tint = if (isHoldingToUnlock) Color.White else contentTint,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = labelText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = if (isHoldingToUnlock) Color.White else contentTint,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SynopticHourCapsule(
    hourText: String,
    isAuto: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLocked = LocalIsScreenLocked.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !isLocked) 0.94f else 1.0f,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f),
        label = "capsule_press_scale"
    )
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)

    Surface(
        shape = RoundedCornerShape(50),
        color = if (isAuto) {
            when {
                isGlassDark -> GlassHudCyan.copy(alpha = 0.12f)
                isSoftDark -> SoftDarkPrimary.copy(alpha = 0.18f)
                else -> MaterialTheme.colorScheme.primaryContainer
            }
        } else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            1.dp,
            if (isAuto) {
                when {
                    isGlassDark -> GlassHudCyan.copy(alpha = 0.45f)
                    isSoftDark -> SoftDarkPrimary.copy(alpha = 0.50f)
                    else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                }
            } else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isLocked,
                onClick = onClick
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                hourText,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = if (isAuto) {
                    when {
                        isGlassDark -> GlassHudCyan
                        isSoftDark -> SoftDarkTextPrimary
                        else -> MaterialTheme.colorScheme.onPrimaryContainer
                    }
                } else MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isAuto) {
                    when {
                        isGlassDark -> GlassHudCyan
                        isSoftDark -> SoftDarkPrimary
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    }
                } else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
            ) {
                Text(
                    if (isAuto) "AUTO" else "MANUAL",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    ),
                    color = if (isAuto) {
                        when {
                            isGlassDark -> Color.Black
                            isSoftDark -> SoftDarkOnPrimary
                            else -> MaterialTheme.colorScheme.primary
                        }
                    } else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HourPickerDialog(
    autoHour: String,
    selectedHour: String,
    isAuto: Boolean,
    selectedDate: String,
    isAutoDate: Boolean,
    onPickHour: (String?) -> Unit,
    onPickDate: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = ddMMyyyyToUtcMillis(selectedDate)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onPickDate(todayUtc(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Observation time & date (UTC)") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Historical Date Selector Card with Inset Grouped style
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    "Date (UTC)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    formatDisplayDate(selectedDate),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { showDatePicker = true }
                            ) {
                                Text("Change Date")
                            }
                        }
                        if (!isAutoDate) {
                            TextButton(
                                onClick = { onPickDate(null) },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Reset to Today", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Text(
                    "Synoptic Hour",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                TextButton(onClick = { onPickHour(null) }, modifier = Modifier.fillMaxWidth()) {
                    Text((if (isAuto) "● " else "") + "Auto — follow device clock (now: $autoHour UTC)")
                }
                SYNOPTIC_HOURS.forEach { h ->
                    TextButton(onClick = { onPickHour(h) }, modifier = Modifier.fillMaxWidth()) {
                        Text((if (!isAuto && h == selectedHour) "● " else "") + "$h UTC")
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

fun formatDisplayDate(dateUtc: String): String {
    if (dateUtc.length != 8) return dateUtc
    val day = dateUtc.substring(0, 2)
    val month = dateUtc.substring(2, 4)
    val year = dateUtc.substring(4, 8)
    return "$day/$month/$year"
}

@Composable
private fun ValidationLimitsDialog(
    limits: ValidationLimits,
    onSave: (ValidationLimits) -> Unit,
    onDismiss: () -> Unit
) {
    val enabledState = remember { mutableStateOf(limits.enabled) }
    val dbMinState = remember { mutableStateOf(limits.dbMin.toString()) }
    val dbMaxState = remember { mutableStateOf(limits.dbMax.toString()) }
    val wbMinState = remember { mutableStateOf(limits.wbMin.toString()) }
    val wbMaxState = remember { mutableStateOf(limits.wbMax.toString()) }
    val slpMinState = remember { mutableStateOf(limits.slpMin.toString()) }
    val slpMaxState = remember { mutableStateOf(limits.slpMax.toString()) }
    val rainMaxState = remember { mutableStateOf(limits.rainMax.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = { Text("Validation limits") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Enable Limit Warnings",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(
                        checked = enabledState.value,
                        onCheckedChange = { enabledState.value = it }
                    )
                }

                Text(
                    "Subtle red borders will outline fields when values exceed these limits or violate meteorological sanity checks (e.g. Wet Bulb > Dry Bulb, Max < Dry Bulb, Max ≤ Min).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (enabledState.value) {
                    Divider()
                    Text("Dry Bulb Range (°C)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dbMinState.value,
                            onValueChange = { dbMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = dbMaxState.value,
                            onValueChange = { dbMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Text("Wet Bulb Range (°C)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wbMinState.value,
                            onValueChange = { wbMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = wbMaxState.value,
                            onValueChange = { wbMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    Text("Surface Pressure Range (hPa)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = slpMinState.value,
                            onValueChange = { slpMinState.value = it },
                            label = { Text("Min") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        OutlinedTextField(
                            value = slpMaxState.value,
                            onValueChange = { slpMaxState.value = it },
                            label = { Text("Max") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                    }

                    OutlinedTextField(
                        value = rainMaxState.value,
                        onValueChange = { rainMaxState.value = it },
                        label = { Text("Max Rain (mm)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )

                    TextButton(
                        onClick = {
                            val def = ValidationLimits.DEFAULT
                            enabledState.value = def.enabled
                            dbMinState.value = def.dbMin.toString()
                            dbMaxState.value = def.dbMax.toString()
                            wbMinState.value = def.wbMin.toString()
                            wbMaxState.value = def.wbMax.toString()
                            slpMinState.value = def.slpMin.toString()
                            slpMaxState.value = def.slpMax.toString()
                            rainMaxState.value = def.rainMax.toString()
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset to Defaults", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val def = ValidationLimits.DEFAULT
                    val newLimits = normalizeValidationLimits(
                        enabled = enabledState.value,
                        dbA = dbMinState.value.toDoubleOrNull() ?: def.dbMin,
                        dbB = dbMaxState.value.toDoubleOrNull() ?: def.dbMax,
                        wbA = wbMinState.value.toDoubleOrNull() ?: def.wbMin,
                        wbB = wbMaxState.value.toDoubleOrNull() ?: def.wbMax,
                        slpA = slpMinState.value.toDoubleOrNull() ?: def.slpMin,
                        slpB = slpMaxState.value.toDoubleOrNull() ?: def.slpMax,
                        rainMax = rainMaxState.value.toDoubleOrNull() ?: def.rainMax
                    )
                    onSave(newLimits)
                }
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SideNotepadPanel(
    vm: ObservationViewModel,
    onClose: () -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Semi-transparent scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.65f))
                .clickable { onClose() }
        )

        // Slide-out Drawer Panel on Right
        val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
        val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
        val accent = MaterialTheme.colorScheme.primary
        Surface(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.92f)
                .align(Alignment.CenterEnd),
            color = if (isGlassDark) Color(0xFF0A0F17) else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (isSoftDark) SoftDarkBorder else accent.copy(alpha = 0.35f)),
            shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
            shadowElevation = 16.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            IconEditNote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                "MINI NOTEPAD",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            )
                            Text(
                                "${vm.selectedHour} UTC • ${vm.selectedDate}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = accent
                            )
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close notepad")
                    }
                }

                Divider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                // ---------------- SECTION A: DYNAMIC CUSTOM INPUT BOXES ----------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "CUSTOM INPUT BOXES",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.clickable(enabled = !isLocked) { vm.showAddCustomFieldDialog.value = true },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Add Box",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Station template info pill
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = accent.copy(alpha = 0.05f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        "Station template definitions persist across all synoptic hours. Values are saved per observation.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(10.dp))

                if (vm.customFieldTemplates.value.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            "No custom input boxes added yet. Tap '+ Add Box' above to create custom parameters like Soil Temp, Anemometer Run, or Observer ID.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    vm.customFieldTemplates.value.forEach { template ->
                        CustomBoxItem(
                            template = template,
                            value = vm.customFieldValues[template.id] ?: "",
                            onValueChange = { newVal ->
                                val filtered = when (template.type) {
                                    CustomFieldType.DECIMAL -> if (newVal.isEmpty() || REGEX_DECIMAL_ANY.matches(newVal)) newVal else vm.customFieldValues[template.id] ?: ""
                                    CustomFieldType.INTEGER -> if (isValidSignedIntegerInput(newVal)) newVal else vm.customFieldValues[template.id] ?: ""
                                    CustomFieldType.TEXT -> newVal
                                }
                                vm.customFieldValues[template.id] = filtered
                            },
                            onDelete = { vm.removeCustomFieldTemplate(template.id) }
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Divider(
                    modifier = Modifier.padding(vertical = 14.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                )

                // ---------------- SECTION B: STATION REMARKS & PHENOMENA ----------------
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "STATION REMARKS & PHENOMENA",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        modifier = Modifier.clickable(enabled = !isLocked) {
                            vm.editingOptionCategory.value = EditableOptionCategory.NOTE_TAGS
                            vm.showOptionsEditorDialog.value = true
                        },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit tags",
                                tint = accent,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                "Edit Tags",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = accent
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))

                // Quick Meteorological tags (user-editable via OptionsEditorDialog)
                val quickTags = vm.quickTagOptions.value
                quickTags.chunked(3).forEachIndexed { rowIdx, rowTags ->
                    if (rowIdx > 0) Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowTags.forEach { tag ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable(enabled = !isLocked) { vm.appendRemark(tag) },
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    tag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        repeat(3 - rowTags.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        modifier = Modifier.clickable(enabled = !isLocked) { vm.appendUtcStamp() },
                        color = accent.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "+ UTC Stamp",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accent
                            )
                        }
                    }

                    if (vm.remarks.value.isNotBlank()) {
                        Text(
                            "Clear text",
                            style = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.error),
                            modifier = Modifier.clickable(enabled = !isLocked) { vm.remarks.value = "" }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = vm.remarks.value,
                    onValueChange = { vm.remarks.value = it },
                    readOnly = isLocked,
                    minLines = 4,
                    maxLines = 8,
                    placeholder = {
                        Text(
                            "Record local station remarks, squalls, optical phenomena, or observer notes here...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(14.dp))

                Text(
                    "Auto-saves to ${vm.selectedHour} UTC observation sheet",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun CustomBoxItem(
    template: CustomFieldTemplate,
    value: String,
    onValueChange: (String) -> Unit,
    onDelete: () -> Unit
) {
    val isLocked = LocalIsScreenLocked.current
    val accent = MaterialTheme.colorScheme.primary
    val green = themeGreen(MaterialTheme.colorScheme)
    val amber = themeAmber(MaterialTheme.colorScheme)
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = when {
            isGlassDark -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
            isSoftDark -> SoftDarkSurfaceVariant
            else -> AppleSnowSurfaceVariant
        },
        border = BorderStroke(
            1.dp,
            when {
                isGlassDark -> accent.copy(alpha = 0.25f)
                isSoftDark -> SoftDarkInputBorder
                else -> AppleSnowBorder
            }
        ),
        shadowElevation = if (isGlassDark) 0.dp else 2.dp,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    template.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = accent
                )
                Spacer(Modifier.width(6.dp))

                // Type badge
                val (badgeBg, badgeText) = when (template.type) {
                    CustomFieldType.DECIMAL -> accent.copy(alpha = 0.15f) to accent
                    CustomFieldType.INTEGER -> green.copy(alpha = 0.15f) to green
                    CustomFieldType.TEXT -> amber.copy(alpha = 0.15f) to amber
                }
                Surface(
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeText.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        template.type.name,
                        style = TextStyle(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold),
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }

                if (template.unit.isNotBlank()) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            template.unit,
                            style = TextStyle(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }

                Spacer(Modifier.weight(1f))

                IconButton(
                    onClick = onDelete,
                    enabled = !isLocked,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove field",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                readOnly = isLocked,
                singleLine = template.type != CustomFieldType.TEXT,
                placeholder = {
                    Text(
                        if (template.unit.isNotBlank()) "Enter ${template.label} (${template.unit})" else "Enter ${template.label}...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = when (template.type) {
                        CustomFieldType.DECIMAL -> KeyboardType.Decimal
                        CustomFieldType.INTEGER -> KeyboardType.Number
                        CustomFieldType.TEXT -> KeyboardType.Text
                    }
                ),
                shape = RoundedCornerShape(8.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AddCustomFieldDialog(
    onAdd: (label: String, type: CustomFieldType, unit: String) -> Unit,
    onDismiss: () -> Unit
) {
    val labelState = remember { mutableStateOf("") }
    val typeState = remember { mutableStateOf(CustomFieldType.DECIMAL) }
    val unitState = remember { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Add Custom Input Box", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Field Name
                Text(
                    "FIELD LABEL",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = labelState.value,
                    onValueChange = { labelState.value = it },
                    placeholder = { Text("e.g. Soil Temp 5cm, Run of Wind") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Input Type selector
                Text(
                    "INPUT TYPE",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        CustomFieldType.DECIMAL to "Decimal (12.3)",
                        CustomFieldType.INTEGER to "Integer (123)",
                        CustomFieldType.TEXT to "Text (ABC)"
                    ).forEach { (t, display) ->
                        val isSel = typeState.value == t
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { typeState.value = t },
                            color = if (isSel) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            border = BorderStroke(
                                1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    t.name,
                                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    display.substringAfter("(").substringBefore(")"),
                                    style = TextStyle(fontSize = 9.sp),
                                    color = if (isSel) accent.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Unit (optional)
                Text(
                    "UNIT (OPTIONAL)",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = unitState.value,
                    onValueChange = { unitState.value = it },
                    placeholder = { Text("e.g. °C, km, mm, hPa, %") },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick unit suggestions
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("°C", "km", "mm", "hPa", "kt", "%").forEach { u ->
                        Surface(
                            modifier = Modifier.clickable { unitState.value = u },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                u,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (labelState.value.isNotBlank()) {
                        onAdd(labelState.value, typeState.value, unitState.value)
                    }
                },
                enabled = labelState.value.isNotBlank()
            ) {
                Text("Add Box", fontWeight = FontWeight.Bold, color = accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun CursorFlowDialog(
    overrides: Map<FKey, String>,
    onSetTarget: (from: FKey, target: String?) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var pickingFor by remember { mutableStateOf<FKey?>(null) }
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Cursor Flow (Next Box)", fontWeight = FontWeight.Bold)
                    Text(
                        "Tap any box to pick where cursor goes next",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (overrides.isNotEmpty()) {
                    TextButton(onClick = onResetAll) {
                        Text("Reset", color = amber, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                FOCUS_CHAIN.forEachIndexed { idx, key ->
                    val defaultNext = FOCUS_CHAIN.getOrNull(idx + 1)
                    val overrideVal = overrides[key]
                    val targetLabel = when (overrideVal) {
                        null -> "Default (${defaultNext?.label ?: "Done"})"
                        CURSOR_TARGET_DONE -> "Done (Close KB)"
                        else -> try {
                            FKey.valueOf(overrideVal).label
                        } catch (_: IllegalArgumentException) {
                            "Default"
                        }
                    }
                    val isCustom = overrideVal != null

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pickingFor = key },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCustom) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isCustom) accent.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    key.label,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    "After ${key.label} → $targetLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        overrideVal == CURSOR_TARGET_DONE -> amber
                                        isCustom -> accent
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Icon(
                                Icons.Filled.KeyboardArrowRight,
                                contentDescription = "Choose target",
                                tint = if (isCustom) accent else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )

    pickingFor?.let { sourceKey ->
        val defaultIdx = FOCUS_CHAIN.indexOf(sourceKey)
        val defaultNext = FOCUS_CHAIN.getOrNull(defaultIdx + 1)
        val currentOverride = overrides[sourceKey]

        AlertDialog(
            onDismissRequest = { pickingFor = null },
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    "After \"${sourceKey.label}\" move to:",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isDefaultSelected = currentOverride == null
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetTarget(sourceKey, null)
                                pickingFor = null
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDefaultSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isDefaultSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Text(
                            (if (isDefaultSelected) "● " else "") + "Use Default (${defaultNext?.label ?: "Done"})",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDefaultSelected) accent else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    val isDoneSelected = currentOverride == CURSOR_TARGET_DONE
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSetTarget(sourceKey, CURSOR_TARGET_DONE)
                                pickingFor = null
                            },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDoneSelected) amber.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        border = BorderStroke(
                            1.dp,
                            if (isDoneSelected) amber else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                    ) {
                        Text(
                            (if (isDoneSelected) "● " else "") + "Done (Close Keyboard)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDoneSelected) amber else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    Divider(modifier = Modifier.padding(vertical = 4.dp))

                    FOCUS_CHAIN.filter { it != sourceKey }.forEach { candidate ->
                        val isSelected = currentOverride == candidate.name
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSetTarget(sourceKey, candidate.name)
                                    pickingFor = null
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                            )
                        ) {
                            Text(
                                (if (isSelected) "● " else "") + candidate.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pickingFor = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun OptionsEditorDialog(
    selectedCategory: EditableOptionCategory,
    onSelectCategory: (EditableOptionCategory) -> Unit,
    items: List<String>,
    onAdd: (String) -> Unit,
    onRename: (index: Int, newText: String) -> Unit,
    onMove: (index: Int, delta: Int) -> Unit,
    onRemove: (index: Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    var newOptionText by remember(selectedCategory) { mutableStateOf("") }
    var editingIndex by remember(selectedCategory) { mutableStateOf<Int?>(null) }
    var editingText by remember(selectedCategory) { mutableStateOf("") }
    val accent = MaterialTheme.colorScheme.primary
    val amber = themeAmber(MaterialTheme.colorScheme)
    val green = themeGreen(MaterialTheme.colorScheme)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Edit Picker Options", fontWeight = FontWeight.Bold)
                    Text(
                        "Add, rename, reorder or remove options",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = {
                    editingIndex = null
                    onReset()
                }) {
                    Text("Reset", color = amber, fontWeight = FontWeight.Bold)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Category switcher chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EditableOptionCategory.values().forEach { cat ->
                        val isSel = cat == selectedCategory
                        Surface(
                            modifier = Modifier.clickable { onSelectCategory(cat) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSel) accent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                            border = BorderStroke(
                                1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            )
                        ) {
                            Text(
                                cat.title,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                // Add new option row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newOptionText,
                        onValueChange = { newOptionText = it },
                        placeholder = { Text("Add option...", style = MaterialTheme.typography.bodySmall) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        modifier = Modifier.clickable(enabled = newOptionText.isNotBlank()) {
                            onAdd(newOptionText)
                            newOptionText = ""
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (newOptionText.isNotBlank()) accent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Text(
                            "+ Add",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (newOptionText.isNotBlank()) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }

                // Reorder / rename / delete list
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items.forEachIndexed { idx, opt ->
                        val isEditingThis = editingIndex == idx
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (isEditingThis) accent.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
                            border = BorderStroke(
                                1.dp,
                                if (isEditingThis) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        ) {
                            if (isEditingThis) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editingText,
                                        onValueChange = { editingText = it },
                                        singleLine = true,
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (editingText.isNotBlank()) {
                                                onRename(idx, editingText)
                                                editingIndex = null
                                            }
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = "Save rename", tint = green)
                                    }
                                    IconButton(
                                        onClick = { editingIndex = null },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Filled.Close, contentDescription = "Cancel rename")
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        opt,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { onMove(idx, -1) },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.KeyboardArrowUp,
                                            contentDescription = "Move up",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onMove(idx, +1) },
                                        enabled = idx < items.lastIndex,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.KeyboardArrowDown,
                                            contentDescription = "Move down",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingIndex = idx
                                            editingText = opt
                                        },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Rename",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemove(idx) },
                                        enabled = selectedCategory == EditableOptionCategory.NOTE_TAGS || items.size > 1,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Delete",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )
}

@Composable
private fun SettingsDialog(
    vm: ObservationViewModel,
    onDismiss: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val currentMode = vm.themeMode.value

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column {
                Text("Settings", fontWeight = FontWeight.Bold)
                Text(
                    "Appearance, limits, cursor flow & updates",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "APPEARANCE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AppThemeMode.values().forEach { mode ->
                        val isSel = currentMode == mode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { vm.setThemeMode(mode) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSel) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                if (isSel) 1.5.dp else 1.dp,
                                if (isSel) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    mode.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSel) accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Google Glass HUD",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                        Switch(
                            checked = currentMode == AppThemeMode.GLASS_HUD,
                            onCheckedChange = { vm.setGlassHudEnabled(it) }
                        )
                    }
                }

                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    "OBSERVATION & INPUT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                SettingsActionRow(
                    icon = Icons.Filled.Settings,
                    title = "Validation limits",
                    subtitle = if (vm.validationLimits.value.enabled) "Active" else "Off",
                    onClick = { vm.showLimitsDialog.value = true }
                )

                SettingsActionRow(
                    icon = Icons.Filled.ArrowForward,
                    title = "Cursor flow (next box)",
                    subtitle = if (vm.cursorNextOverrides.value.isEmpty()) "Default sequence" else "${vm.cursorNextOverrides.value.size} custom",
                    onClick = { vm.showCursorFlowDialog.value = true }
                )

                SettingsActionRow(
                    icon = Icons.Filled.Edit,
                    title = "Edit picker options",
                    subtitle = "Wind dir, ground, okta & note tags",
                    onClick = { vm.showOptionsEditorDialog.value = true }
                )

                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

                Text(
                    "UPDATES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    ),
                    color = accent
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !vm.isCheckingUpdate.value) {
                            vm.checkForUpdates(isManual = true)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (vm.isCheckingUpdate.value) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                Icons.Filled.Refresh,
                                contentDescription = "Check for updates",
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Check for updates",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Text(
                                "Current: v${vm.currentAppVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            vm.updateStatusMessage.value?.let { msg ->
                                Text(
                                    msg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", fontWeight = FontWeight.Bold, color = accent)
            }
        }
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ---------------------------------------------------------------------------
// UI-only constants (data constants + pure helpers live in ObservationViewModel.kt)
// ---------------------------------------------------------------------------