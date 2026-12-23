package com.yifeng.tangerines.ui.settings

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SettingsAccessibility
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.EssentialKeyMode
import com.yifeng.tangerines.data.prefs.LiquidGlassStyle
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.data.remote.AppsScriptTemplate
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.essential.EssentialDeviceSupport
import com.yifeng.tangerines.essential.EssentialKeyAccessibilityService
import com.yifeng.tangerines.essential.EssentialKeyBus
import com.yifeng.tangerines.essential.EssentialShizukuBridge
import com.yifeng.tangerines.essential.ShizukuStatus
import com.yifeng.tangerines.ui.theme.DotAccent
import com.yifeng.tangerines.ui.theme.DotActionButton
import com.yifeng.tangerines.ui.theme.DotBorderSubtle
import com.yifeng.tangerines.ui.theme.DotButtonStyle
import com.yifeng.tangerines.ui.theme.DotCanvas
import com.yifeng.tangerines.ui.theme.DotDisplayFont
import com.yifeng.tangerines.ui.theme.DotDivider
import com.yifeng.tangerines.ui.theme.DotFilledTextField
import com.yifeng.tangerines.ui.theme.DotHeaderActionPill
import com.yifeng.tangerines.ui.theme.DotMetricTileInput
import com.yifeng.tangerines.ui.theme.DotMetricValue
import com.yifeng.tangerines.ui.theme.DotMiniSegment
import com.yifeng.tangerines.ui.theme.DotOutline
import com.yifeng.tangerines.ui.theme.DotPeriwinkle
import com.yifeng.tangerines.ui.theme.DotScreenHeader
import com.yifeng.tangerines.ui.theme.DotSectionEyebrow
import com.yifeng.tangerines.ui.theme.DotSegmentTab
import com.yifeng.tangerines.ui.theme.DotSelectablePill
import com.yifeng.tangerines.ui.theme.DotSheetHeader
import com.yifeng.tangerines.ui.theme.DotSurfaceElevated
import com.yifeng.tangerines.ui.theme.DotSurfaceInteractive
import com.yifeng.tangerines.ui.theme.DotSurfaceRaised
import com.yifeng.tangerines.ui.theme.DotTextPrimary
import com.yifeng.tangerines.ui.theme.DotTextSecondary
import com.yifeng.tangerines.ui.theme.FatAccent
import com.yifeng.tangerines.ui.theme.SourceDbGreen
import com.yifeng.tangerines.ui.theme.SourceDbGreenBg
import com.yifeng.tangerines.ui.theme.SourceEstAmber
import com.yifeng.tangerines.ui.theme.TangerinesDimens
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasLocalEdits by rememberSaveable { mutableStateOf(false) }
    var geminiApiKey by rememberSaveable { mutableStateOf("") }
    var geminiModel by rememberSaveable { mutableStateOf(AppSettings.DEFAULT_GEMINI_MODEL) }
    var showApiKey by remember { mutableStateOf(false) }

    var sheetsUrl by rememberSaveable { mutableStateOf("") }
    var sheetsToken by rememberSaveable { mutableStateOf("") }
    var showSheetsToken by remember { mutableStateOf(false) }

    var targetKcal by rememberSaveable { mutableStateOf("") }
    var targetProtein by rememberSaveable { mutableStateOf("") }
    var targetCarbs by rememberSaveable { mutableStateOf("") }
    var targetFat by rememberSaveable { mutableStateOf("") }

    var showCodeGsSheet by remember { mutableStateOf(false) }
    var essentialKeyExpanded by rememberSaveable { mutableStateOf(false) }
    var widgetCount by remember { mutableIntStateOf(TangerinesWidgetUpdater.getInstalledWidgetCount(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val isEssentialConnected by EssentialKeyBus.isServiceConnected.collectAsState()
    val shizukuStatus by EssentialKeyBus.shizukuStatus.collectAsState()
    val shizukuDeviceInfo by EssentialKeyBus.shizukuDeviceInfo.collectAsState()
    val shizukuDetail by EssentialKeyBus.shizukuDetail.collectAsState()
    val isLearningKey by EssentialKeyBus.isLearningKey.collectAsState()
    val lastLearnedInfo by EssentialKeyBus.lastLearnedEventInfo.collectAsState()
    var isAccessibilityEnabled by remember {
        mutableStateOf(EssentialKeyAccessibilityService.isEnabledInSystemSettings(context))
    }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var isBatteryUnrestricted by remember {
        val pm = context.getSystemService(PowerManager::class.java)
        mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) "Microfono abilitato per Essential Key!" else "Permesso microfono negato."
            )
        }
    }

    DisposableEffect(lifecycleOwner) {
        EssentialShizukuBridge.init(context)
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isAccessibilityEnabled = EssentialKeyAccessibilityService.isEnabledInSystemSettings(context)
                hasMicPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                val pm = context.getSystemService(PowerManager::class.java)
                isBatteryUnrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) ?: true
                widgetCount = TangerinesWidgetUpdater.getInstalledWidgetCount(context)
                EssentialShizukuBridge.refreshAndSync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            EssentialKeyBus.cancelLearningKey()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(lastLearnedInfo) {
        lastLearnedInfo?.let { info ->
            snackbarHostState.showSnackbar(info)
            EssentialKeyBus.clearLearnedInfo()
        }
    }

    // Popola i campi SOLO dopo che DataStore ha effettivamente caricato i dati dal disco
    LaunchedEffect(uiState.isLoaded, uiState.settings) {
        if (uiState.isLoaded && !hasLocalEdits) {
            val s = uiState.settings
            geminiApiKey = s.geminiApiKey
            geminiModel = s.geminiModel
            sheetsUrl = s.sheetsEndpointUrl
            sheetsToken = s.sheetsSecretToken
            targetKcal = s.targetKcal?.toString().orEmpty()
            targetProtein = s.targetProtein?.toString().orEmpty()
            targetCarbs = s.targetCarbs?.toString().orEmpty()
            targetFat = s.targetFat?.toString().orEmpty()
        }
    }

    val performSave = {
        viewModel.saveAll(
            geminiApiKey = geminiApiKey,
            geminiModel = geminiModel,
            sheetsEndpointUrl = sheetsUrl,
            sheetsSecretToken = sheetsToken,
            targetKcal = targetKcal.toIntOrNull(),
            targetProtein = targetProtein.toIntOrNull(),
            targetCarbs = targetCarbs.toIntOrNull(),
            targetFat = targetFat.toIntOrNull()
        ) {
            hasLocalEdits = false
            scope.launch {
                snackbarHostState.showSnackbar("Impostazioni salvate!")
            }
        }
    }

    Scaffold(
        containerColor = DotCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = TangerinesDimens.FloatingNavBottomClearance)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            DotScreenHeader(
                title = "SETTINGS",
                subtitle = "Obiettivi, widget, AI e sincronizzazione",
                trailing = {
                    DotHeaderActionPill(
                        label = "Salva",
                        icon = Icons.Rounded.Check,
                        iconTint = DotTextPrimary,
                        highlighted = hasLocalEdits,
                        showAccentDot = hasLocalEdits,
                        enabled = uiState.isLoaded,
                        onClick = performSave
                    )
                }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Telemetry status strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val geminiOk = geminiApiKey.isNotBlank()
                    val sheetsOk = sheetsUrl.isNotBlank() && uiState.settings.lastSyncError == null
                    val sheetsStatus = when {
                        sheetsUrl.isBlank() -> "Locale"
                        uiState.settings.lastSyncError != null -> "Errore"
                        uiState.pendingSyncCount > 0 -> "${uiState.pendingSyncCount} in coda"
                        else -> "Sync OK"
                    }
                    val sheetsDot = when {
                        sheetsUrl.isBlank() -> DotTextSecondary
                        uiState.settings.lastSyncError != null -> DotAccent
                        uiState.pendingSyncCount > 0 -> SourceEstAmber
                        else -> SourceDbGreen
                    }

                    SettingsStatusChip(
                        label = "Gemini",
                        status = if (geminiOk) "Attivo" else "Offline",
                        dotColor = if (geminiOk) SourceDbGreen else DotTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                    SettingsStatusChip(
                        label = "Sheets",
                        status = sheetsStatus,
                        dotColor = sheetsDot,
                        modifier = Modifier.weight(1f)
                    )
                    SettingsStatusChip(
                        label = "Widget",
                        status = if (widgetCount > 0) "$widgetCount attivi" else "Nessuno",
                        dotColor = if (widgetCount > 0) DotPeriwinkle else DotTextSecondary,
                        modifier = Modifier.weight(1f)
                    )
                }

                // 0. Aspetto · Stile Liquid Glass (live switch immediato su barra e controlli flottanti)
                SettingsSectionCard(
                    title = "Aspetto · Liquid Glass",
                    trailing = {
                        Text(
                            text = uiState.settings.liquidGlassStyle.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = DotPeriwinkle
                        )
                    }
                ) {
                    Text(
                        text = uiState.settings.liquidGlassStyle.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = DotTextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(DotSurfaceElevated)
                            .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        LiquidGlassStyle.entries.forEach { style ->
                            DotSegmentTab(
                                label = style.shortLabel,
                                selected = uiState.settings.liquidGlassStyle == style,
                                onClick = { viewModel.setLiquidGlassStyle(style) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 1. Obiettivi Giornalieri con tile Doto 2x2 e selettore Bulk/Cut
                SettingsSectionCard(
                    title = "Obiettivi Giornalieri",
                    trailing = {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(DotSurfaceElevated)
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            WeightGoalMode.entries.forEach { mode ->
                                DotMiniSegment(
                                    label = mode.label,
                                    selected = uiState.settings.weightGoalMode == mode,
                                    dotColor = if (mode == WeightGoalMode.BULK) SourceDbGreen else DotAccent,
                                    onClick = { viewModel.setWeightGoalMode(mode) }
                                )
                            }
                        }
                    }
                ) {
                    Text(
                        text = "Lascia vuoti i campi per mostrare solo i totali live senza barre di progresso.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DotTextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DotMetricTileInput(
                            label = "Target kcal",
                            value = targetKcal,
                            onValueChange = { targetKcal = it.filter(Char::isDigit); hasLocalEdits = true },
                            unit = "kcal",
                            dotColor = DotAccent,
                            placeholder = "2500",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        DotMetricTileInput(
                            label = "Proteine",
                            value = targetProtein,
                            onValueChange = { targetProtein = it.filter(Char::isDigit); hasLocalEdits = true },
                            unit = "g",
                            dotColor = DotPeriwinkle,
                            placeholder = "150",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DotMetricTileInput(
                            label = "Carboidrati",
                            value = targetCarbs,
                            onValueChange = { targetCarbs = it.filter(Char::isDigit); hasLocalEdits = true },
                            unit = "g",
                            dotColor = DotTextPrimary,
                            placeholder = "300",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                        DotMetricTileInput(
                            label = "Grassi",
                            value = targetFat,
                            onValueChange = { targetFat = it.filter(Char::isDigit); hasLocalEdits = true },
                            unit = "g",
                            dotColor = FatAccent,
                            placeholder = "65",
                            keyboardType = KeyboardType.Number,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 2. Sezione Widget Home
                SettingsSectionCard(
                    title = "Widget Home",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (widgetCount > 0) SourceDbGreenBg else DotSurfaceElevated
                        ) {
                            Text(
                                text = if (widgetCount > 0) "$widgetCount ATTIVI" else "NON ATTIVO",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (widgetCount > 0) SourceDbGreen else DotTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                ) {
                    val selectedCounterFood = uiState.quickCounterCandidates.firstOrNull {
                        it.id == uiState.settings.quickCounterFoodId
                    } ?: uiState.quickCounterCandidates.firstOrNull {
                        it.name.equals("Mandarino", ignoreCase = true)
                    } ?: uiState.quickCounterCandidates.firstOrNull()

                    Widget4x1PreviewCard(
                        targetKcal = targetKcal.toIntOrNull(),
                        counterFoodName = selectedCounterFood?.name?.split(" ")?.first() ?: "Mandarino",
                        unitGrams = selectedCounterFood?.unitWeightGrams?.toInt() ?: 47
                    )

                    if (uiState.quickCounterCandidates.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        DotSectionEyebrow("TASTO +1 RAPIDO (4×1)")
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.quickCounterCandidates.take(10).forEach { food ->
                                val gramsSuffix = food.unitWeightGrams?.toInt()?.let { " (${it}g)" }.orEmpty()
                                DotSelectablePill(
                                    label = "${food.name}$gramsSuffix",
                                    selected = selectedCounterFood?.id == food.id,
                                    onClick = {
                                        viewModel.selectQuickCounterFood(food.id)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Tasto +1 impostato su ${food.name}!")
                                        }
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DotActionButton(
                            label = "Aggiungi 2×1",
                            icon = Icons.Rounded.Widgets,
                            style = DotButtonStyle.TONAL,
                            onClick = {
                                val ok = TangerinesWidgetUpdater.requestPinWidget(context)
                                scope.launch {
                                    if (ok) {
                                        snackbarHostState.showSnackbar("Conferma il widget 2×1 sulla tua Home.")
                                        widgetCount = TangerinesWidgetUpdater.getInstalledWidgetCount(context)
                                    } else {
                                        snackbarHostState.showSnackbar("Aggiungilo dal menu Widget della Home.")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DotActionButton(
                            label = "Aggiungi 4×1",
                            icon = Icons.Rounded.Widgets,
                            style = DotButtonStyle.TONAL,
                            onClick = {
                                val ok = TangerinesWidgetUpdater.requestPinWideWidget(context)
                                scope.launch {
                                    if (ok) {
                                        snackbarHostState.showSnackbar("Conferma il widget 4×1 sulla tua Home.")
                                        widgetCount = TangerinesWidgetUpdater.getInstalledWidgetCount(context)
                                    } else {
                                        snackbarHostState.showSnackbar("Aggiungilo dal menu Widget della Home.")
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 3. Sezione Gemini API
                SettingsSectionCard(
                    title = "Gemini API",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (uiState.settings.geminiWebSearchEnabled) SourceDbGreen else DotTextSecondary
                                    )
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = if (uiState.settings.geminiWebSearchEnabled) "Web Search ON" else "Solo locale",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.settings.geminiWebSearchEnabled) SourceDbGreen else DotTextSecondary
                            )
                        }
                    }
                ) {
                    DotFilledTextField(
                        label = "API KEY",
                        value = geminiApiKey,
                        onValueChange = { geminiApiKey = it; hasLocalEdits = true },
                        placeholder = "AIza...",
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = DotTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Mostra/Nascondi chiave",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    DotFilledTextField(
                        label = "MODELLO GEMINI",
                        value = geminiModel,
                        onValueChange = { geminiModel = it; hasLocalEdits = true },
                        placeholder = AppSettings.DEFAULT_GEMINI_MODEL
                    )

                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AppSettings.MODEL_PRESETS.forEach { preset ->
                            DotSelectablePill(
                                label = preset,
                                selected = geminiModel == preset,
                                onClick = { geminiModel = preset; hasLocalEdits = true }
                            )
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DotSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Accesso Internet (Google Search)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = DotTextPrimary
                                )
                                Text(
                                    text = "Verifica in tempo reale macro di prodotti di marca, ristoranti e domande aggiornate.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DotTextSecondary
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(DotSurfaceRaised)
                                    .padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                DotMiniSegment(
                                    label = "ON",
                                    selected = uiState.settings.geminiWebSearchEnabled,
                                    dotColor = SourceDbGreen,
                                    onClick = { viewModel.setGeminiWebSearchEnabled(true) }
                                )
                                DotMiniSegment(
                                    label = "OFF",
                                    selected = !uiState.settings.geminiWebSearchEnabled,
                                    dotColor = DotTextSecondary,
                                    onClick = { viewModel.setGeminiWebSearchEnabled(false) }
                                )
                            }
                        }
                    }
                }

                // 4. Sezione Sync Google Sheets
                SettingsSectionCard(
                    title = "Sync Google Sheets",
                    trailing = {
                        val lastSync = uiState.settings.lastSyncAt?.let {
                            DateUtils.formatTime(it)
                        } ?: "Mai"
                        val dotColor = when {
                            uiState.settings.lastSyncError != null -> DotAccent
                            uiState.pendingSyncCount > 0 -> SourceEstAmber
                            sheetsUrl.isNotBlank() -> SourceDbGreen
                            else -> DotTextSecondary
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "$lastSync · ${uiState.pendingSyncCount} in coda",
                                style = MaterialTheme.typography.labelSmall,
                                color = DotTextSecondary
                            )
                        }
                    }
                ) {
                    DotFilledTextField(
                        label = "WEB APP URL",
                        value = sheetsUrl,
                        onValueChange = { sheetsUrl = it; hasLocalEdits = true },
                        placeholder = "https://script.google.com/macros/s/.../exec"
                    )
                    Spacer(Modifier.height(8.dp))
                    DotFilledTextField(
                        label = "SECRET TOKEN (OPZIONALE)",
                        value = sheetsToken,
                        onValueChange = { sheetsToken = it; hasLocalEdits = true },
                        visualTransformation = if (showSheetsToken) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Key,
                                contentDescription = null,
                                tint = DotTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        },
                        trailingIcon = {
                            IconButton(onClick = { showSheetsToken = !showSheetsToken }) {
                                Icon(
                                    if (showSheetsToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = "Mostra/Nascondi token",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DotActionButton(
                            label = "Testa",
                            icon = Icons.Rounded.Check,
                            style = DotButtonStyle.TONAL,
                            enabled = sheetsUrl.isNotBlank(),
                            loading = uiState.isTestingConnection,
                            onClick = { viewModel.testSheetsConnection(sheetsUrl, sheetsToken) },
                            modifier = Modifier.weight(1f)
                        )
                        DotActionButton(
                            label = "Code.gs",
                            icon = Icons.Rounded.Code,
                            style = DotButtonStyle.TONAL,
                            onClick = { showCodeGsSheet = true },
                            modifier = Modifier.weight(1f)
                        )
                        DotActionButton(
                            label = "Sync",
                            icon = Icons.Rounded.Sync,
                            style = DotButtonStyle.TONAL,
                            onClick = {
                                viewModel.triggerSyncNow()
                                scope.launch {
                                    snackbarHostState.showSnackbar("Sync WorkManager accodato.")
                                }
                            },
                            modifier = Modifier.weight(0.9f)
                        )
                    }

                    uiState.testConnectionMessage?.let { msg ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.startsWith("OK:")) SourceDbGreen else DotAccent
                        )
                    }

                    uiState.settings.lastSyncError?.let { err ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Ultimo errore: $err",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotAccent
                        )
                    }
                }

                // 5. Essential Key · Nothing Phone (in basso, compatto con dropdown dettagli)
                val isNothingDevice = remember { EssentialDeviceSupport.isNothingDevice() }
                val deviceLabel = remember { EssentialDeviceSupport.deviceDisplayName() }
                val serviceActive = isNothingDevice && (isEssentialConnected || isAccessibilityEnabled)
                val shizukuConnected = isNothingDevice &&
                    shizukuStatus == ShizukuStatus.CONNECTED &&
                    uiState.settings.essentialKeyShizukuEnabled
                val anyListenerActive = serviceActive || shizukuConnected
                val isFeatureFullyActive = isNothingDevice &&
                    uiState.settings.essentialKeyEnabled &&
                    anyListenerActive &&
                    hasMicPermission

                val statusBadgeText = when {
                    !isNothingDevice -> "NON SUPPORTATO"
                    isFeatureFullyActive && shizukuConnected -> "ATTIVO · OFF-SCREEN"
                    isFeatureFullyActive -> "ATTIVO"
                    !uiState.settings.essentialKeyEnabled -> "DISATTIVATO"
                    !anyListenerActive -> "DA ATTIVARE"
                    else -> "MANCA MIC"
                }
                val statusBadgeColor = when {
                    !isNothingDevice -> DotTextSecondary
                    isFeatureFullyActive -> SourceDbGreen
                    !uiState.settings.essentialKeyEnabled -> DotTextSecondary
                    else -> SourceEstAmber
                }
                val shizukuStatusLabel = when {
                    !uiState.settings.essentialKeyShizukuEnabled -> "Spento"
                    shizukuStatus == ShizukuStatus.CONNECTED -> shizukuDeviceInfo ?: "Attivo"
                    shizukuStatus == ShizukuStatus.CONNECTING -> "Connessione..."
                    shizukuStatus == ShizukuStatus.PERMISSION_REQUIRED -> "Da autorizzare"
                    shizukuStatus == ShizukuStatus.NOT_INSTALLED -> "Shizuku non installato"
                    shizukuStatus == ShizukuStatus.ERROR -> "Errore listener"
                    else -> "Shizuku fermo"
                }
                val shizukuStatusColor = when {
                    !uiState.settings.essentialKeyShizukuEnabled -> DotTextSecondary
                    shizukuStatus == ShizukuStatus.CONNECTED -> SourceDbGreen
                    shizukuStatus == ShizukuStatus.CONNECTING -> DotPeriwinkle
                    shizukuStatus == ShizukuStatus.ERROR -> DotAccent
                    else -> SourceEstAmber
                }

                SettingsSectionCard(
                    title = "Essential Key · Nothing",
                    trailing = {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = statusBadgeColor.copy(alpha = 0.16f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(statusBadgeColor)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = statusBadgeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusBadgeColor
                                )
                            }
                        }
                    }
                ) {
                    if (!isNothingDevice) {
                        Text(
                            text = "Rilevato $deviceLabel: attivo esclusivamente su dispositivi della famiglia Nothing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextSecondary
                        )
                    } else {
                        // Solo i toggle importanti visibili subito (Essential Key + Schermo spento Shizuku)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DotSurfaceElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isFeatureFullyActive) SourceDbGreen.copy(alpha = 0.3f) else DotDivider,
                                    RoundedCornerShape(14.dp)
                                )
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Essential Key",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = DotTextPrimary
                                        )
                                        val quickFoodName = uiState.quickCounterCandidates
                                            .firstOrNull { it.id == uiState.settings.quickCounterFoodId }?.name
                                            ?: uiState.quickCounterCandidates.firstOrNull()?.name
                                            ?: "Quick"
                                        Text(
                                            text = if (uiState.settings.essentialKeySinglePressQuickAdd) {
                                                "1 tap: +1 $quickFoodName · Long: Vocale"
                                            } else {
                                                "$deviceLabel · ${uiState.settings.essentialKeyMode.label}"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = DotTextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(DotSurfaceRaised)
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        DotMiniSegment(
                                            label = "ON",
                                            selected = uiState.settings.essentialKeyEnabled,
                                            dotColor = SourceDbGreen,
                                            onClick = { viewModel.setEssentialKeyEnabled(true) }
                                        )
                                        DotMiniSegment(
                                            label = "OFF",
                                            selected = !uiState.settings.essentialKeyEnabled,
                                            dotColor = DotTextSecondary,
                                            onClick = { viewModel.setEssentialKeyEnabled(false) }
                                        )
                                    }
                                }

                                if (uiState.settings.essentialKeyEnabled) {
                                    Spacer(Modifier.height(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(DotDivider)
                                    )
                                    Spacer(Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(shizukuStatusColor)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = "Schermo spento · Shizuku",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = DotTextPrimary
                                                )
                                            }
                                            Text(
                                                text = shizukuStatusLabel,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DotTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(DotSurfaceRaised)
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            DotMiniSegment(
                                                label = "ON",
                                                selected = uiState.settings.essentialKeyShizukuEnabled,
                                                dotColor = SourceDbGreen,
                                                onClick = { viewModel.setEssentialKeyShizukuEnabled(true) }
                                            )
                                            DotMiniSegment(
                                                label = "OFF",
                                                selected = !uiState.settings.essentialKeyShizukuEnabled,
                                                dotColor = DotTextSecondary,
                                                onClick = { viewModel.setEssentialKeyShizukuEnabled(false) }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Dropdown per configurazione avanzata, permessi e comandi ADB
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(DotSurfaceElevated)
                                .border(1.dp, DotDivider, RoundedCornerShape(12.dp))
                                .clickable { essentialKeyExpanded = !essentialKeyExpanded }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (essentialKeyExpanded) "Nascondi configurazione" else "Configurazione avanzata & stato",
                                style = MaterialTheme.typography.labelMedium,
                                color = DotTextSecondary
                            )
                            Icon(
                                imageVector = if (essentialKeyExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (essentialKeyExpanded) "Chiudi" else "Espandi",
                                tint = DotTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = essentialKeyExpanded) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SettingsStatusChip(
                                        label = "Servizio",
                                        status = if (serviceActive) "Attivo" else "Da attivare",
                                        dotColor = if (serviceActive) SourceDbGreen else SourceEstAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SettingsStatusChip(
                                        label = "Microfono",
                                        status = if (hasMicPermission) "OK" else "Mancante",
                                        dotColor = if (hasMicPermission) SourceDbGreen else DotAccent,
                                        modifier = Modifier.weight(1f)
                                    )
                                    SettingsStatusChip(
                                        label = "ScanCode",
                                        status = "${uiState.settings.essentialKeyScanCode}",
                                        dotColor = DotPeriwinkle,
                                        modifier = Modifier.weight(0.9f)
                                    )
                                }

                                Spacer(Modifier.height(10.dp))

                                // Toggle Single Press -> Quick +1 (anche a schermo spento)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DotSurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Pressione singola · Quick +1",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DotTextPrimary
                                            )
                                            Text(
                                                text = "Registra +1 dell'alimento rapido del widget (anche a schermo spento).",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = DotTextSecondary
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(DotSurfaceRaised)
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            DotMiniSegment(
                                                label = "ON",
                                                selected = uiState.settings.essentialKeySinglePressQuickAdd,
                                                dotColor = SourceDbGreen,
                                                onClick = { viewModel.setEssentialKeySinglePressQuickAdd(true) }
                                            )
                                            DotMiniSegment(
                                                label = "OFF",
                                                selected = !uiState.settings.essentialKeySinglePressQuickAdd,
                                                dotColor = DotTextSecondary,
                                                onClick = { viewModel.setEssentialKeySinglePressQuickAdd(false) }
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(DotSurfaceElevated)
                                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                                        .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    EssentialKeyMode.entries.forEach { mode ->
                                        DotSegmentTab(
                                            label = mode.label,
                                            selected = uiState.settings.essentialKeyMode == mode,
                                            onClick = { viewModel.setEssentialKeyMode(mode) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DotActionButton(
                                        label = if (serviceActive) "Accessibilità" else "Attiva servizio",
                                        icon = Icons.Rounded.SettingsAccessibility,
                                        style = if (serviceActive) DotButtonStyle.TONAL else DotButtonStyle.PRIMARY,
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                )
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    DotActionButton(
                                        label = if (isLearningKey) "Premi il tasto..." else "Impara tasto",
                                        icon = Icons.Rounded.TouchApp,
                                        style = if (isLearningKey) DotButtonStyle.PRIMARY else DotButtonStyle.TONAL,
                                        enabled = anyListenerActive,
                                        onClick = {
                                            if (isLearningKey) {
                                                EssentialKeyBus.cancelLearningKey()
                                            } else {
                                                EssentialKeyBus.startLearningKey()
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Premi ora l'Essential Key del telefono per salvarlo.")
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (uiState.settings.essentialKeyShizukuEnabled) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = shizukuDetail ?: shizukuStatusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = shizukuStatusColor,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        when (shizukuStatus) {
                                            ShizukuStatus.PERMISSION_REQUIRED -> {
                                                DotActionButton(
                                                    label = "Autorizza Shizuku",
                                                    icon = Icons.Rounded.Key,
                                                    style = DotButtonStyle.PRIMARY,
                                                    onClick = {
                                                        val requested = EssentialShizukuBridge.requestPermission()
                                                        if (!requested) {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("Apri Shizuku e verifica che il servizio sia avviato.")
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            ShizukuStatus.STOPPED, ShizukuStatus.NOT_INSTALLED -> {
                                                DotActionButton(
                                                    label = "Apri Shizuku",
                                                    icon = Icons.Rounded.Sync,
                                                    style = DotButtonStyle.TONAL,
                                                    onClick = {
                                                        if (!EssentialShizukuBridge.openShizukuApp(context)) {
                                                            scope.launch {
                                                                snackbarHostState.showSnackbar("Installa l'app Shizuku (RikkaApps) per usare il tasto a schermo spento.")
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                            ShizukuStatus.ERROR, ShizukuStatus.CONNECTED, ShizukuStatus.CONNECTING -> {
                                                DotActionButton(
                                                    label = "Riconnetti",
                                                    icon = Icons.Rounded.Sync,
                                                    style = DotButtonStyle.TONAL,
                                                    onClick = {
                                                        EssentialShizukuBridge.reconnect()
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Riconnessione listener Shizuku...")
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!hasMicPermission || !isBatteryUnrestricted) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!hasMicPermission) {
                                            DotActionButton(
                                                label = "Consenti Mic",
                                                icon = Icons.Rounded.Mic,
                                                style = DotButtonStyle.PRIMARY,
                                                onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (!isBatteryUnrestricted) {
                                            DotActionButton(
                                                label = "Batteria libera",
                                                icon = Icons.Rounded.Check,
                                                style = DotButtonStyle.TONAL,
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                                data = Uri.fromParts("package", context.packageName, null)
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                        )
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                val adbDisableCmd = """
                                    adb shell pm disable-user --user 0 com.nothing.ntessentialspace
                                    adb shell pm disable-user --user 0 com.nothing.ntessentialrecorder
                                    adb shell settings put secure nt_block_essential_key 1
                                """.trimIndent()
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = DotSurfaceElevated,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                                ) {
                                    Column(modifier = Modifier.padding(11.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "ADB (disabilita Essential Space)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = DotTextPrimary
                                            )
                                            IconButton(
                                                onClick = {
                                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    cm.setPrimaryClip(ClipData.newPlainText("Essential Key ADB", adbDisableCmd))
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("Comandi ADB copiati!")
                                                    }
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copia comandi ADB",
                                                    tint = DotPeriwinkle,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = adbDisableCmd,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                            color = DotTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(
                    Modifier
                        .navigationBarsPadding()
                        .height(TangerinesDimens.FloatingNavBottomClearance + 16.dp)
                )
            }
        }
    }

    if (showCodeGsSheet) {
        CodeGsBottomSheet(
            onDismiss = { showCodeGsSheet = false },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Code.gs", AppsScriptTemplate.CODE_GS))
                showCodeGsSheet = false
                scope.launch {
                    snackbarHostState.showSnackbar("Code.gs copiato negli appunti!")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CodeGsBottomSheet(
    onDismiss: () -> Unit,
    onCopy: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = DotSurfaceRaised,
        contentColor = DotTextPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            DotSheetHeader(
                title = "APPS SCRIPT",
                subtitle = "Copia in Estensioni → Apps Script (Code.gs)",
                onClose = onDismiss
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "1. Nel tuo Google Sheet apri Estensioni → Apps Script.\n" +
                    "2. Incolla questo codice in Code.gs e distribuisci come App Web (Esegui come: Me, Accesso: Chiunque).\n" +
                    "3. Copia l'URL /exec nelle Impostazioni.",
                style = MaterialTheme.typography.bodySmall,
                color = DotTextSecondary
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = DotSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .border(1.dp, DotOutline, RoundedCornerShape(16.dp))
            ) {
                Box(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                ) {
                    Text(
                        text = AppsScriptTemplate.CODE_GS,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = DotTextPrimary
                        )
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DotActionButton(
                    label = "Chiudi",
                    style = DotButtonStyle.TONAL,
                    onClick = onDismiss,
                    modifier = Modifier.weight(0.9f)
                )
                DotActionButton(
                    label = "Copia codice",
                    icon = Icons.Rounded.ContentCopy,
                    style = DotButtonStyle.PRIMARY,
                    onClick = onCopy,
                    modifier = Modifier.weight(1.4f)
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsStatusChip(
    label: String,
    status: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DotSurfaceRaised,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = status,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = DotTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = DotSurfaceRaised,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(TangerinesDimens.CardInnerPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary
                )
                trailing?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun Widget4x1PreviewCard(
    targetKcal: Int?,
    counterFoodName: String,
    unitGrams: Int
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .border(1.dp, DotOutline, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = DotSurfaceElevated,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                DotMetricValue(
                    value = "1.420",
                    unit = "kcal",
                    valueSize = 20.sp,
                    gap = 4.dp
                )
                if (targetKcal != null && targetKcal > 0) {
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (1420f / targetKcal.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape),
                        color = DotPeriwinkle,
                        trackColor = DotOutline,
                        gapSize = 0.dp,
                        drawStopIndicator = {}
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "P 112 · C 140 · G 45",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(DotAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.Mic,
                    contentDescription = null,
                    tint = DotTextPrimary,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(Modifier.width(9.dp))
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(DotDivider)
            )
            Spacer(Modifier.width(9.dp))
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(DotSurfaceInteractive)
                    .border(1.dp, DotBorderSubtle, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "+1",
                        fontFamily = DotDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = DotTextPrimary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "×3",
                        fontFamily = DotDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = DotPeriwinkle
                    )
                }
                Text(
                    text = "$counterFoodName · ${unitGrams}g",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = DotTextSecondary
                )
            }
        }
    }
}
