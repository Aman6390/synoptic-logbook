package com.synoptic.logbook

import android.app.Activity
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

val AppleSnowBackground = Color(0xFFF2F4F8)
val AppleSnowSurface = Color(0xFFFFFFFF)
val AppleSnowSurfaceVariant = Color(0xFFE8EDF4)
val AppleSnowBorder = Color(0xFFD5DCE6)
val AppleSnowTextPrimary = Color(0xFF141923)
val AppleSnowTextSecondary = Color(0xFF657084)
val AppleSystemBlue = Color(0xFF007AFF)

val SoftDarkBackground = Color(0xFF151820)
val SoftDarkSurface = Color(0xFF1D222C)
val SoftDarkSurfaceVariant = Color(0xFF252B37)
val SoftDarkBorder = Color(0xFF2C3342)
val SoftDarkInputBorder = Color(0xFF323A4A)
val SoftDarkPrimary = Color(0xFF6CA8FF)
val SoftDarkOnPrimary = Color(0xFF0C1524)
val SoftDarkPrimaryContainer = Color(0xFF24344D)
val SoftDarkOnPrimaryContainer = Color(0xFFBFD9FF)
val SoftDarkTextPrimary = Color(0xFFE6EAF2)
val SoftDarkTextSecondary = Color(0xFF909CB0)
val SoftDarkGreen = Color(0xFF5CE0A0)
val SoftDarkAmber = Color(0xFFF0B865)
val SoftDarkError = Color(0xFFF07A8E)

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
    primaryContainer = Color(0xFFE1EFFF),
    onPrimaryContainer = Color(0xFF004EA3),
    background = AppleSnowBackground,
    onBackground = AppleSnowTextPrimary,
    surface = AppleSnowSurface,
    onSurface = AppleSnowTextPrimary,
    surfaceVariant = AppleSnowSurfaceVariant,
    onSurfaceVariant = AppleSnowTextSecondary,
    outline = AppleSnowBorder,
    error = GlassHudNeonRed,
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
            cameraManager.registerTorchCallback(callback, null)
            onDispose {
                cameraManager.unregisterTorchCallback(callback)
            }
        }
    }

    // MVVM: all state + logic lives in ObservationViewModel; this composable
    // only observes it. Aliases keep the UI body readable.
    val showHourPicker = vm.showHourPicker
    val showWindPicker = vm.showWindPicker
    val showGroundPicker = vm.showGroundPicker
    val showLowOktaPicker = vm.showLowOktaPicker
    val showMedOktaPicker = vm.showMedOktaPicker
    val showHighOktaPicker = vm.showHighOktaPicker
    val showTotalOktaPicker = vm.showTotalOktaPicker

    val dryBulb = vm.dryBulb
    val wetBulb = vm.wetBulb
    val dewPoint = vm.dewPoint
    val rh = vm.rh
    val vapourPressure = vm.vapourPressure
    val windSpeed = vm.windSpeed
    val windDirection = vm.windDirection
    val totalCloud = vm.totalCloud
    val visibility = vm.visibility
    val lowCloudType = vm.lowCloudType
    val mediumCloudType = vm.mediumCloudType
    val highCloudType = vm.highCloudType
    val lowCloudAmount = vm.lowCloudAmount
    val mediumCloudAmount = vm.mediumCloudAmount
    val highCloudAmount = vm.highCloudAmount
    val slp = vm.slp
    val pastSlp = vm.pastSlp
    val mslp = vm.mslp
    val maxTemp = vm.maxTemp
    val maxTempAfterSet = vm.maxTempAfterSet
    val minTemp = vm.minTemp
    val minTempAfterSet = vm.minTempAfterSet
    val rain = vm.rain
    val ground = vm.ground
    val evaporation = vm.evaporation
    val waterTemp = vm.waterTemp

    val saveStatus = vm.saveStatus

    val records = vm.records.collectAsState().value
    val viewIndex = vm.viewIndex
    val editingId = vm.editingId

    val autoHour = vm.autoHour
    val isAuto = vm.isAuto
    val selectedHour = vm.selectedHour
    val isMainSynoptic = vm.isMainSynoptic
    val pressureChange = vm.pressureChange
    val posLabel = vm.posLabel
    val canGoOlder = vm.canGoOlder
    val canGoNewer = vm.canGoNewer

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
    fun advance(from: FKey) {
        val nextKey = resolveNextFocusTarget(from, visibleChain, cursorOverrides)
        if (nextKey == null) {
            focusManager.clearFocus()
            return
        }
        when (nextKey) {
            FKey.WIND_DIR -> { focusManager.clearFocus(); showWindPicker.value = true }
            FKey.GROUND -> { focusManager.clearFocus(); showGroundPicker.value = true }
            FKey.LOW_OKTA -> { focusManager.clearFocus(); showLowOktaPicker.value = true }
            FKey.MED_OKTA -> { focusManager.clearFocus(); showMedOktaPicker.value = true }
            FKey.HIGH_OKTA -> { focusManager.clearFocus(); showHighOktaPicker.value = true }
            FKey.TOTAL_CLOUD -> { focusManager.clearFocus(); showTotalOktaPicker.value = true }
            else -> runCatching { requesters[nextKey]?.requestFocus() }
        }
    }

    /** Focus link for a cell: requester + onNext (null onNext => ImeAction.Done). */
    fun link(key: FKey): Pair<FocusRequester?, (() -> Unit)?> =
        if (resolveNextFocusTarget(key, visibleChain, cursorOverrides) == null) requesters[key] to null
        else requesters[key] to { advance(key) }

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

    CompositionLocalProvider(LocalIsScreenLocked provides vm.isScreenLocked.value) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Top Action Bar: Left (Menu, Delete), Center (Synoptic Hour Capsule), Right (Mini Notepad, Lock Pill)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onMenuClick,
                                enabled = !vm.isScreenLocked.value
                            ) {
                                Icon(Icons.Filled.Menu, contentDescription = "Open menu")
                            }
                            IconButton(
                                onClick = { vm.showDeleteConfirm.value = true },
                                enabled = editingId.value != null && !vm.isScreenLocked.value
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete this observation")
                            }
                        }
                    }
                    SynopticHourCapsule(
                        hourText = "$selectedHour UTC",
                        isAuto = vm.isAuto && vm.isAutoDate,
                        onClick = { if (!vm.isScreenLocked.value) showHourPicker.value = true }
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
                                    enabled = !vm.isScreenLocked.value,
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
                                isLocked = vm.isScreenLocked.value,
                                isGlassDark = isGlassDark,
                                onLock = {
                                    focusManager.clearFocus()
                                    vm.showSideNotepad.value = false
                                    vm.lockScreen()
                                },
                                onUnlock = { vm.unlockScreen() },
                                onShortTapWhileLocked = { shortTapUnlockHintTrigger++ }
                            )
                        }
                    }
                }

                // Sub-Header Row: Left (Record Navigation Pill + Flashlight), Right (Auto-save status)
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
                                    enabled = canGoOlder && !vm.isScreenLocked.value,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowLeft,
                                        contentDescription = "Older entry",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = posLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { vm.goNewer() },
                                    enabled = canGoNewer && !vm.isScreenLocked.value,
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
                        val canToggleFlash = torchCameraId != null && !vm.isScreenLocked.value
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
                                        isFlashlightOn = next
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
                        text = saveStatus.value ?: "Auto-saves as you type",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Locked Banner Indicator
                if (vm.isScreenLocked.value) {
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

                // Note preview snippet chip if notes attached and not locked
                if (vm.hasAttachedNotes && !vm.isScreenLocked.value) {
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

        // ---------------- SECTION 1 ----------------
        SectionCard(title = "SURFACE OBSERVATION") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("Dry bulb", dryBulb, Modifier.weight(1f), link(FKey.DRY), isError = vm.dryBulbError)
                DecimalField("Wet bulb", wetBulb, Modifier.weight(1f), link(FKey.WET), isError = vm.wetBulbError)
                DecimalField("Dew pt", dewPoint, Modifier.weight(1f), link(FKey.DEW))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("RH %", rh, Modifier.weight(1f), link(FKey.RH))
                DecimalField("Vapour", vapourPressure, Modifier.weight(1f), link(FKey.VAPOUR), maxDecimals = 2)
                VisibilityField(visibility, Modifier.weight(1f), link(FKey.VIS))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IntegerField("Wind kt", windSpeed, Modifier.weight(1f), link(FKey.WIND_SPEED))
                PickerField(
                    "Wind dir", windDirection, Modifier.weight(1f), link(FKey.WIND_DIR)
                ) {
                    showWindPicker.value = true
                }
                PickerField("Cloud amt", totalCloud, Modifier.weight(1f), link(FKey.TOTAL_CLOUD)) {
                    showTotalOktaPicker.value = true
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextFieldCell("Low cloud", lowCloudType, Modifier.weight(1f), link(FKey.LOW_CT))
                TextFieldCell("Med cloud", mediumCloudType, Modifier.weight(1f), link(FKey.MED_CT))
                TextFieldCell("High cloud", highCloudType, Modifier.weight(1f), link(FKey.HIGH_CT))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PickerField("Low okta", lowCloudAmount, Modifier.weight(1f), link(FKey.LOW_OKTA)) {
                    showLowOktaPicker.value = true
                }
                PickerField("Med okta", mediumCloudAmount, Modifier.weight(1f), link(FKey.MED_OKTA)) {
                    showMedOktaPicker.value = true
                }
                PickerField("High okta", highCloudAmount, Modifier.weight(1f), link(FKey.HIGH_OKTA)) {
                    showHighOktaPicker.value = true
                }
            }
        }

        // ---------------- SECTION 2 ----------------
        SectionCard(title = "PRESSURE (hPa)") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("SLP", slp, Modifier.weight(1f), link(FKey.SLP), isError = vm.slpError)
                DecimalField("Past SLP", pastSlp, Modifier.weight(1f), link(FKey.PAST_SLP), isError = vm.pastSlpError)
                val diffColor = when {
                    pressureChange.startsWith("+") -> themeGreen(MaterialTheme.colorScheme)
                    pressureChange.startsWith("-") -> themeAmber(MaterialTheme.colorScheme)
                    else -> MaterialTheme.colorScheme.onSurface
                }
                OutlinedTextField(
                    value = pressureChange,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Diff", maxLines = 1) },
                    singleLine = true,
                    textStyle = CellTextStyle.copy(color = diffColor),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                )
                DecimalField("MSLP", mslp, Modifier.weight(1f), link(FKey.MSLP))
            }
        }

        // ---------------- SECTION 3 (0300 & 1200 UTC only) ----------------
        AnimatedVisibility(
            visible = isMainSynoptic,
            enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                    expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
            exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                   shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
        ) {
            SectionCard(title = "MAX / MIN TEMPS (°C)") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecimalField("Max", maxTemp, Modifier.weight(1f), link(FKey.MAX), isError = vm.maxTempError)
                    DecimalField("Max set", maxTempAfterSet, Modifier.weight(1f), link(FKey.MAX_SET), isError = vm.maxTempSetError)
                    DecimalField("Min", minTemp, Modifier.weight(1f), link(FKey.MIN), isError = vm.minTempError)
                    DecimalField("Min set", minTempAfterSet, Modifier.weight(1f), link(FKey.MIN_SET), isError = vm.minTempSetError)
                }
            }
        }

        // ---------------- SECTION 4 ----------------
        SectionCard(title = "RAIN & GROUND") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DecimalField("Rain (mm)", rain, Modifier.weight(1f), link(FKey.RAIN), isError = vm.rainError)
                PickerField("Ground", ground, Modifier.weight(1f), link(FKey.GROUND)) {
                    showGroundPicker.value = true
                }
            }
        }

        // ---------------- SECTION 5 (0300 & 1200 UTC only) ----------------
        AnimatedVisibility(
            visible = isMainSynoptic,
            enter = fadeIn(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                    expandVertically(spring(dampingRatio = 0.78f, stiffness = 350f)),
            exit = fadeOut(spring(dampingRatio = 0.78f, stiffness = 350f)) +
                   shrinkVertically(spring(dampingRatio = 0.78f, stiffness = 350f))
        ) {
            SectionCard(title = "EVAPORATION & WATER") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DecimalField("Evaporation (mm)", evaporation, Modifier.weight(1f), link(FKey.EVAP))
                    DecimalField("Water temp", waterTemp, Modifier.weight(1f), link(FKey.WATER))
                }
            }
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

    // Unified Ambidextrous Matrix Picker for all 4 Cloud Amount fields
    val activeMatrixPicker = when {
        showTotalOktaPicker.value -> MatrixPickerTarget(
            title = "Total cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = totalCloud.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                totalCloud.value = it
                showTotalOktaPicker.value = false
                advance(FKey.TOTAL_CLOUD)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showTotalOktaPicker.value = false }
        )
        showLowOktaPicker.value -> MatrixPickerTarget(
            title = "Low cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = lowCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                lowCloudAmount.value = it
                showLowOktaPicker.value = false
                advance(FKey.LOW_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showLowOktaPicker.value = false }
        )
        showMedOktaPicker.value -> MatrixPickerTarget(
            title = "Medium cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = mediumCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                mediumCloudAmount.value = it
                showMedOktaPicker.value = false
                advance(FKey.MED_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showMedOktaPicker.value = false }
        )
        showHighOktaPicker.value -> MatrixPickerTarget(
            title = "High cloud amount (oktas)",
            options = vm.oktaOptions.value,
            selected = highCloudAmount.value,
            columns = 3,
            isOkta = true,
            onSelect = {
                highCloudAmount.value = it
                showHighOktaPicker.value = false
                advance(FKey.HIGH_OKTA)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.OKTA
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showHighOktaPicker.value = false }
        )
        showWindPicker.value -> MatrixPickerTarget(
            title = "Wind direction",
            options = vm.windDirectionOptions.value,
            selected = windDirection.value,
            columns = 3,
            isOkta = false,
            onSelect = {
                windDirection.value = it
                showWindPicker.value = false
                advance(FKey.WIND_DIR)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.WIND_DIR
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showWindPicker.value = false }
        )
        showGroundPicker.value -> MatrixPickerTarget(
            title = "Ground condition",
            options = vm.groundOptions.value,
            selected = ground.value,
            columns = 2,
            isOkta = false,
            onSelect = {
                ground.value = it
                showGroundPicker.value = false
                advance(FKey.GROUND)
            },
            onEditOptions = {
                vm.editingOptionCategory.value = EditableOptionCategory.GROUND
                vm.showOptionsEditorDialog.value = true
            },
            onDismiss = { showGroundPicker.value = false }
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
}

    // ---------------- Delete confirmation ----------------
    if (vm.showDeleteConfirm.value) {
        val vi = viewIndex.value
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

    // ---------------- Dialogs ----------------
    if (showHourPicker.value) {
        HourPickerDialog(
            autoHour = autoHour,
            selectedHour = selectedHour,
            isAuto = isAuto,
            selectedDate = vm.selectedDate,
            isAutoDate = vm.isAutoDate,
            onPickHour = { picked ->
                vm.selectHour(picked)
                showHourPicker.value = false
            },
            onPickDate = { pickedDate ->
                vm.setManualDate(pickedDate)
            },
            onDismiss = { showHourPicker.value = false }
        )
    }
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
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(records, key = { it.id }) { rec ->
                    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
                    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { vm.openRecord(rec) },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            when {
                                isGlassDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                isSoftDark -> SoftDarkBorder
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                            }
                        )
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
                                },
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
    fontSize = 14.sp,
    fontWeight = FontWeight.SemiBold,
    fontFamily = FontFamily.Default,
    letterSpacing = (-0.2).sp
)

@Composable
private fun SectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val isGlassDark = MaterialTheme.colorScheme.background == GlassPitchBlack
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            when {
                isGlassDark -> MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                isSoftDark -> SoftDarkBorder
                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                (if (isGlassDark) "●  " else "") + title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun cellFieldColors(): androidx.compose.material3.TextFieldColors {
    val isSoftDark = isSoftDarkTheme(MaterialTheme.colorScheme)
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = if (isSoftDark) SoftDarkInputBorder else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        focusedContainerColor = if (isSoftDark) SoftDarkSurfaceVariant else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        unfocusedContainerColor = if (isSoftDark) SoftDarkSurfaceVariant.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f),
        errorBorderColor = MaterialTheme.colorScheme.error,
        errorContainerColor = MaterialTheme.colorScheme.error.copy(alpha = if (isSoftDark) 0.14f else 0.08f),
        focusedLabelColor = MaterialTheme.colorScheme.primary,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Free-text field (used for cloud types, e.g. Cu, Sc, St). */
@Composable
private fun TextFieldCell(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { state.value = it },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

private val SIGNED_INTEGER_REGEX = Regex("^-?\\d*$")
private val CUSTOM_DECIMAL_REGEX = Regex("^-?\\d*(\\.\\d*)?$")

internal fun isValidUnsignedIntegerInput(raw: String): Boolean =
    raw.all { it.isDigit() }

internal fun isValidSignedIntegerInput(raw: String): Boolean =
    SIGNED_INTEGER_REGEX.matches(raw)

internal fun decimalInputRegex(maxDecimals: Int): Regex =
    if (maxDecimals <= 0) Regex("^-?\\d*$") else Regex("^-?\\d*(\\.\\d{0,$maxDecimals})?$")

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
    maxDecimals: Int = 1
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    val decimalRegex = remember(maxDecimals) { decimalInputRegex(maxDecimals) }
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            if (raw.isEmpty() || decimalRegex.matches(raw)) state.value = raw
        },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
    )
}

/** Whole-number field (wind speed only). */
@Composable
private fun IntegerField(
    label: String,
    state: MutableState<String>,
    modifier: Modifier = Modifier,
    focusLink: Pair<FocusRequester?, (() -> Unit)?>? = null,
    isError: Boolean = false
) {
    val isLocked = LocalIsScreenLocked.current
    val fm = LocalFocusManager.current
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            if (isValidUnsignedIntegerInput(raw)) state.value = raw
        },
        readOnly = isLocked,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        isError = isError,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            autoCorrect = false,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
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
    OutlinedTextField(
        value = state.value,
        onValueChange = { raw ->
            val digits = raw.filter { it.isDigit() }.take(2)
            state.value = when {
                digits.isEmpty() -> ""
                digits.length == 1 -> if (digits == "9") digits else state.value
                else -> if (digits.toInt() in 90..99) digits else state.value
            }
        },
        readOnly = isLocked,
        label = { Text("Visibility", maxLines = 1) },
        singleLine = true,
        textStyle = CellTextStyle,
        shape = RoundedCornerShape(10.dp),
        colors = cellFieldColors(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Number,
            imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
        ),
        keyboardActions = KeyboardActions(
            onNext = { focusLink?.second?.invoke() },
            onDone = { fm.clearFocus() }
        ),
        modifier = modifier
            .fillMaxWidth()
            .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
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
        OutlinedTextField(
            value = state.value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, maxLines = 1) },
            singleLine = true,
            textStyle = CellTextStyle,
            shape = RoundedCornerShape(10.dp),
            colors = cellFieldColors(),
            keyboardOptions = KeyboardOptions(
                imeAction = if (focusLink?.second != null) ImeAction.Next else ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusLink?.second?.invoke() },
                onDone = { fm.clearFocus() }
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(focusLink?.first?.let { Modifier.focusRequester(it) } ?: Modifier)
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
                                    CustomFieldType.DECIMAL -> if (newVal.isEmpty() || CUSTOM_DECIMAL_REGEX.matches(newVal)) newVal else vm.customFieldValues[template.id] ?: ""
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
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