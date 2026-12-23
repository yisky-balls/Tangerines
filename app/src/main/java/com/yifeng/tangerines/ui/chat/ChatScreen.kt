package com.yifeng.tangerines.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.yifeng.tangerines.data.local.ChatRole
import com.yifeng.tangerines.data.local.FoodSource
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.local.PersonalNoteEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.domain.MacroCalculator
import com.yifeng.tangerines.domain.model.ChatEntryUi
import com.yifeng.tangerines.domain.model.DailyTotals
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.domain.model.ProposedFoodItem
import com.yifeng.tangerines.domain.model.QueuedInputStatus
import com.yifeng.tangerines.domain.model.QueuedUserInput
import com.yifeng.tangerines.essential.EssentialDeviceSupport
import com.yifeng.tangerines.essential.EssentialKeyBus
import com.yifeng.tangerines.essential.EssentialRecordingState
import com.yifeng.tangerines.essential.EssentialVoiceRecorderService
import com.yifeng.tangerines.ui.theme.DotAccent
import com.yifeng.tangerines.ui.theme.DotAccentContainer
import com.yifeng.tangerines.ui.theme.DotActionButton
import com.yifeng.tangerines.ui.theme.DotBorderSubtle
import com.yifeng.tangerines.ui.theme.DotButtonStyle
import com.yifeng.tangerines.ui.theme.DotCanvas
import com.yifeng.tangerines.ui.theme.DotDisplayFont
import com.yifeng.tangerines.ui.theme.DotDivider
import com.yifeng.tangerines.ui.theme.DotFilledTextField
import com.yifeng.tangerines.ui.theme.DotMacroBadge
import com.yifeng.tangerines.ui.theme.DotMetricValue
import com.yifeng.tangerines.ui.theme.DotOutline
import com.yifeng.tangerines.ui.theme.DotPeriwinkle
import com.yifeng.tangerines.ui.theme.DotRatioMetricValue
import com.yifeng.tangerines.ui.theme.DotSegmentTab
import com.yifeng.tangerines.ui.theme.DotSelectablePill
import com.yifeng.tangerines.ui.theme.DotSheetHeader
import com.yifeng.tangerines.ui.theme.DotSurfaceElevated
import com.yifeng.tangerines.ui.theme.DotSurfaceInteractive
import com.yifeng.tangerines.ui.theme.DotSurfaceRaised
import com.yifeng.tangerines.ui.theme.DotTextPrimary
import com.yifeng.tangerines.ui.theme.DotTextSecondary
import com.yifeng.tangerines.ui.theme.FatAccent
import com.yifeng.tangerines.ui.theme.LiquidGlassTone
import com.yifeng.tangerines.ui.theme.SourceDbGreen
import com.yifeng.tangerines.ui.theme.SourceDbGreenBg
import com.yifeng.tangerines.ui.theme.SourceEstAmber
import com.yifeng.tangerines.ui.theme.SourceEstAmberBg
import com.yifeng.tangerines.ui.theme.TangerinesDimens
import com.yifeng.tangerines.ui.theme.TangerinesTheme
import com.yifeng.tangerines.ui.theme.liquidGlass
import com.yifeng.tangerines.ui.theme.liquidGlassActivePill
import com.yifeng.tangerines.util.ImageLabelHelper
import com.yifeng.tangerines.util.VoiceDictationController
import com.yifeng.tangerines.util.VoiceNoteAudioPlayer
import com.yifeng.tangerines.util.VoiceNoteHelper
import com.yifeng.tangerines.util.VoicePlaybackState
import com.yifeng.tangerines.widget.TangerinesWidgetUpdater
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

enum class QuickLaunchTrigger {
    VOICE,
    CAMERA
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    quickLaunchTrigger: QuickLaunchTrigger?,
    onQuickLaunchConsumed: () -> Unit,
    hasExternalBottomBar: Boolean = true
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var inputText by rememberSaveable { mutableStateOf("") }
    var pendingPhotoPath by rememberSaveable { mutableStateOf<String?>(null) }
    var viewMode by rememberSaveable { mutableStateOf(ChatViewMode.CHAT) }
    var barsExpanded by rememberSaveable { mutableStateOf(false) }
    var showPhotoSourceDialog by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var editingNote by remember { mutableStateOf<PersonalNoteEntity?>(null) }
    var installedWidgetCount by remember { mutableIntStateOf(TangerinesWidgetUpdater.getInstalledWidgetCount(context)) }
    val playbackState by VoiceNoteAudioPlayer.state.collectAsState()
    val essentialRecordingState by EssentialKeyBus.recordingState.collectAsState()

    // Voice dictation controller (non bloccato dalla coda: puoi dettare il pasto successivo subito!)
    val voiceController = remember(context) {
        VoiceDictationController(context) { transcript ->
            if (transcript.isNotBlank()) {
                viewModel.sendMessage(transcript, pendingPhotoPath)
                pendingPhotoPath = null
            }
        }
    }
    val voiceState by voiceController.state.collectAsState()

    DisposableEffect(voiceController) {
        onDispose { voiceController.release() }
    }

    LaunchedEffect(voiceState.error) {
        voiceState.error?.let { err ->
            snackbarHostState.showSnackbar(err)
            voiceController.clearError()
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permesso microfono necessario per la dettatura.")
            }
        }
    }

    val startVoiceDictation: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            voiceController.startListening()
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            pendingPhotoPath = file.absolutePath
        } else {
            file?.delete()
        }
        pendingCameraFile = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = ImageLabelHelper.createCameraCaptureFile(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Permesso fotocamera necessario per fotografare le etichette.")
            }
        }
    }

    val launchCameraCapture: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val (file, uri) = ImageLabelHelper.createCameraCaptureFile(context)
            pendingCameraFile = file
            takePictureLauncher.launch(uri)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val pickGalleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = ImageLabelHelper.copyUriToLocalFile(context, uri)
                if (copied != null) {
                    pendingPhotoPath = copied.absolutePath
                } else {
                    snackbarHostState.showSnackbar("Impossibile caricare l'immagine dalla galleria.")
                }
            }
        }
    }

    // Gestione immediata dei deep-link dal widget
    LaunchedEffect(quickLaunchTrigger) {
        when (quickLaunchTrigger) {
            QuickLaunchTrigger.VOICE -> {
                barsExpanded = true
                viewModel.jumpToToday()
                onQuickLaunchConsumed()
                startVoiceDictation()
            }
            QuickLaunchTrigger.CAMERA -> {
                barsExpanded = true
                viewModel.jumpToToday()
                onQuickLaunchConsumed()
                showPhotoSourceDialog = true
            }
            null -> Unit
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(uiState.entries.size, uiState.queuedItems.size, viewMode) {
        if (viewMode == ChatViewMode.CHAT) {
            val count = uiState.entries.size + uiState.queuedItems.size
            if (count > 0) {
                listState.animateScrollToItem(count - 1)
            }
        }
    }

    val chatBackdrop = rememberLayerBackdrop {
        drawRect(DotCanvas)
        drawContent()
    }
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    val lockExpanded = isKeyboardOpen ||
        inputText.isNotBlank() ||
        pendingPhotoPath != null ||
        voiceState.isListening
    val effectiveBarsExpanded = barsExpanded || lockExpanded
    val latestLockExpanded by rememberUpdatedState(lockExpanded)
    val dragThresholdPx = with(density) { 28.dp.toPx() }

    var composerOverlayHeightPx by remember { mutableIntStateOf(0) }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val measuredOverlayDp = with(density) { composerOverlayHeightPx.toDp() }
    val fallbackExpandedClearance = if (hasExternalBottomBar) {
        TangerinesDimens.FloatingNavBottomClearance + navBarBottom + 76.dp
    } else {
        84.dp
    }
    val expandedClearance = if (measuredOverlayDp > 0.dp) measuredOverlayDp + 10.dp else fallbackExpandedClearance
    val collapsedClearance = if (hasExternalBottomBar) {
        TangerinesDimens.FloatingNavBottomClearance + navBarBottom + 12.dp
    } else {
        16.dp
    }
    val feedBottomPadding by animateDpAsState(
        targetValue = if (effectiveBarsExpanded) expandedClearance else collapsedClearance,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "chat_feed_bottom_padding"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DotCanvas)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            DailySummaryTopBar(
                dateLabel = uiState.dateLabel,
                isToday = uiState.isToday,
                totals = uiState.totals,
                settings = uiState.settings,
                pendingSyncCount = uiState.pendingSyncCount,
                activeItemCount = uiState.activeLogs.size,
                notesCount = uiState.allNotes.size,
                queuedCount = uiState.queuedItems.size,
                viewMode = viewMode,
                expanded = effectiveBarsExpanded,
                onToggleExpanded = {
                    if (effectiveBarsExpanded && !lockExpanded) {
                        barsExpanded = false
                    } else {
                        barsExpanded = true
                    }
                },
                onSelectViewMode = { viewMode = it },
                onPreviousDay = viewModel::previousDay,
                onNextDay = viewModel::nextDay,
                onJumpToday = viewModel::jumpToToday,
                onTriggerSync = {
                    viewModel.triggerSyncNow()
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            if (uiState.settings.hasSheetsEndpoint) {
                                "Sync su Google Sheets avviato in background."
                            } else {
                                "Configura l'URL Apps Script in Settings per attivare il sync."
                            }
                        )
                    }
                }
            )

            AnimatedVisibility(
                visible = EssentialDeviceSupport.isNothingDevice() &&
                    (essentialRecordingState is EssentialRecordingState.Recording ||
                        essentialRecordingState is EssentialRecordingState.Processing),
                enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
            ) {
                EssentialRecordingLiveBanner(
                    state = essentialRecordingState,
                    onStop = { EssentialVoiceRecorderService.stopAndProcess(context) },
                    onCancel = { EssentialVoiceRecorderService.cancelRecording(context) }
                )
            }

            AnimatedVisibility(
                visible = effectiveBarsExpanded && installedWidgetCount == 0 && !uiState.settings.widgetBannerDismissed,
                enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)) + fadeOut(tween(140))
            ) {
                WidgetFirstPinBanner(
                    onPinClick = {
                        val requested = TangerinesWidgetUpdater.requestPinWidget(context)
                        scope.launch {
                            if (requested) {
                                snackbarHostState.showSnackbar("Conferma il widget 2×1 sulla tua Home!")
                                installedWidgetCount = TangerinesWidgetUpdater.getInstalledWidgetCount(context)
                            } else {
                                snackbarHostState.showSnackbar("Tieni premuto sulla Home e aggiungi il widget Tangerines 2×1.")
                            }
                        }
                    },
                    onDismiss = viewModel::dismissWidgetBanner
                )
            }

            // Content layer: rileva trascinamento su (collassa) e giù (espande) anche con 0 messaggi
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .pointerInput(dragThresholdPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var lastX = down.position.x
                            var lastY = down.position.y
                            var accumulatedY = 0f
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val dx = change.position.x - lastX
                                val dy = change.position.y - lastY
                                lastX = change.position.x
                                lastY = change.position.y
                                // Filtra gesti orizzontali: agisce solo quando il trascinamento è verticale
                                if (kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.15f && dy != 0f) {
                                    if ((accumulatedY > 0f && dy < 0f) || (accumulatedY < 0f && dy > 0f)) {
                                        accumulatedY = 0f
                                    }
                                    accumulatedY += dy
                                    if (accumulatedY >= dragThresholdPx) {
                                        barsExpanded = true
                                        accumulatedY = 0f
                                    } else if (accumulatedY <= -dragThresholdPx) {
                                        if (!latestLockExpanded) {
                                            barsExpanded = false
                                        }
                                        accumulatedY = 0f
                                    }
                                }
                            }
                        }
                    }
                    .layerBackdrop(chatBackdrop)
            ) {
                AnimatedContent(
                    targetState = viewMode,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = fadeIn(tween(200)) + slideInHorizontally(
                            animationSpec = tween(220),
                            initialOffsetX = { if (forward) it / 10 else -it / 10 }
                        )
                        val exit = fadeOut(tween(150)) + slideOutHorizontally(
                            animationSpec = tween(180),
                            targetOffsetX = { if (forward) -it / 12 else it / 12 }
                        )
                        enter togetherWith exit
                    },
                    label = "chat_view_mode_transition"
                ) { mode ->
                    when (mode) {
                        ChatViewMode.TODAY_OVERVIEW -> {
                            TodayFoodOverviewList(
                                dateLabel = uiState.dateLabel,
                                isToday = uiState.isToday,
                                activeLogs = uiState.activeLogs,
                                totalDayKcal = uiState.totals.kcal,
                                dayWeightKg = uiState.dayWeightKg,
                                queuedCount = uiState.queuedItems.size,
                                onItemTap = viewModel::openEditLog,
                                onSuggestionClick = { suggestion ->
                                    viewModel.sendMessage(suggestion)
                                },
                                bottomContentPadding = feedBottomPadding,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        ChatViewMode.NOTES -> {
                            PersonalNotesList(
                                notes = uiState.allNotes,
                                playbackState = playbackState,
                                onTogglePlay = VoiceNoteAudioPlayer::togglePlay,
                                onTogglePin = viewModel::toggleNotePin,
                                onEditNote = { editingNote = it },
                                onDeleteNote = viewModel::deleteNote,
                                bottomContentPadding = feedBottomPadding,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        ChatViewMode.CHAT -> {
                            if (uiState.entries.isEmpty() && uiState.queuedItems.isEmpty()) {
                                EmptyChatDayState(
                                    isToday = uiState.isToday,
                                    hasGeminiKey = uiState.settings.hasGeminiKey,
                                    onSuggestionClick = { suggestion ->
                                        viewModel.sendMessage(suggestion)
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = feedBottomPadding)
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = TangerinesDimens.ScreenHorizontalPadding,
                                        end = TangerinesDimens.ScreenHorizontalPadding,
                                        top = 10.dp,
                                        bottom = feedBottomPadding
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(uiState.entries, key = { it.message.id }) { entry ->
                                        Box(modifier = Modifier.animateItem()) {
                                            if (entry.message.role == ChatRole.USER) {
                                                UserChatBubble(
                                                    entry = entry,
                                                    playbackState = playbackState,
                                                    onTogglePlay = VoiceNoteAudioPlayer::togglePlay,
                                                    onReprocessAudio = {
                                                        viewModel.reprocessVoiceMessage(entry.message.id)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("Invio audio a Gemini...")
                                                        }
                                                    }
                                                )
                                            } else {
                                                AssistantMealCard(
                                                    entry = entry,
                                                    onItemTap = viewModel::openEditLog,
                                                    onNotePinToggle = viewModel::toggleNotePin,
                                                    onNoteEdit = { editingNote = it },
                                                    onNoteDelete = viewModel::deleteNote,
                                                    onSaveProposedFood = { proposed ->
                                                        viewModel.saveProposedFood(entry.message.id, proposed)
                                                        scope.launch {
                                                            snackbarHostState.showSnackbar("\"${proposed.name}\" salvato nel FoodDatabase!")
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    itemsIndexed(
                                        items = uiState.queuedItems,
                                        key = { _, q -> "queue-${q.id}" }
                                    ) { idx, queued ->
                                        Box(modifier = Modifier.animateItem()) {
                                            QueuedUserInputBubble(
                                                item = queued,
                                                queuePosition = idx + 1,
                                                onCancel = { viewModel.cancelQueuedItem(queued.id) }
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

        // Composer Liquid Glass flottante sopra il feed: collassa su drag UP lasciando la Main Bar attiva
        AnimatedVisibility(
            visible = effectiveBarsExpanded,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMediumLow),
                initialOffsetY = { it }
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium),
                targetOffsetY = { it }
            ) + fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { composerOverlayHeightPx = it.height }
            ) {
                ChatInputBar(
                    text = inputText,
                    onTextChange = { inputText = it },
                    pendingPhotoPath = pendingPhotoPath,
                    onClearPhoto = { pendingPhotoPath = null },
                    isListening = voiceState.isListening,
                    partialVoiceText = voiceState.partialText,
                    voiceRmsLevel = voiceState.rmsNormalized,
                    queuedItems = uiState.queuedItems,
                    onCancelQueued = viewModel::cancelQueuedItem,
                    hasExternalBottomBar = hasExternalBottomBar,
                    backdrop = chatBackdrop,
                    onMicClick = {
                        if (voiceState.isListening) voiceController.stopListening() else startVoiceDictation()
                    },
                    onCancelVoice = { voiceController.cancelListening() },
                    onCameraClick = { showPhotoSourceDialog = true },
                    onSendClick = {
                        val toSend = inputText.trim()
                        val photo = pendingPhotoPath
                        if (toSend.isNotBlank() || photo != null) {
                            inputText = ""
                            pendingPhotoPath = null
                            viewModel.sendMessage(toSend, photo)
                        }
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = feedBottomPadding)
        )
    }

    // Bottom sheet modifica rapida grammi / sostituisci alimento / elimina su tap di una riga
    uiState.editLogState?.let { editState ->
        EditMealLogSheet(
            state = editState,
            onDismiss = viewModel::dismissEditLog,
            onSave = { newGrams ->
                viewModel.saveEditedLogGrams(editState.log.id, newGrams)
            },
            onReplaceWithDbFood = { foodId, newGrams ->
                viewModel.replaceEditedLogWithDbFood(editState.log.id, foodId, newGrams)
            },
            onSaveCustom = { name, grams, kcal, protein, carbs, fat ->
                viewModel.saveEditedLogCustomDetails(
                    editState.log.id,
                    name,
                    grams,
                    kcal,
                    protein,
                    carbs,
                    fat
                )
            },
            onDelete = {
                viewModel.deleteLog(editState.log.id)
            }
        )
    }

    if (showPhotoSourceDialog) {
        PhotoSourceBottomSheet(
            onDismiss = { showPhotoSourceDialog = false },
            onCameraClick = {
                showPhotoSourceDialog = false
                launchCameraCapture()
            },
            onGalleryClick = {
                showPhotoSourceDialog = false
                pickGalleryLauncher.launch("image/*")
            }
        )
    }

    editingNote?.let { note ->
        EditPersonalNoteSheet(
            note = note,
            onDismiss = { editingNote = null },
            onSave = { title, body, category ->
                viewModel.updateNote(note.id, title, body, category)
                editingNote = null
            },
            onDelete = {
                viewModel.deleteNote(note.id)
                editingNote = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoSourceBottomSheet(
    onDismiss: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit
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
                title = "ETICHETTA NUTRIZIONALE",
                subtitle = "Estrai automaticamente kcal e macro per 100g",
                onClose = onDismiss
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PhotoSourceOptionTile(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Fotocamera",
                    subtitle = "Scatta ora",
                    accent = DotAccent,
                    onClick = onCameraClick,
                    modifier = Modifier.weight(1f)
                )
                PhotoSourceOptionTile(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = "Galleria",
                    subtitle = "Scegli foto",
                    accent = DotPeriwinkle,
                    onClick = onGalleryClick,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun PhotoSourceOptionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = DotSurfaceElevated,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, DotOutline, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = DotTextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
        }
    }
}

@Composable
fun DailySummaryTopBar(
    dateLabel: String,
    isToday: Boolean,
    totals: DailyTotals,
    settings: AppSettings,
    pendingSyncCount: Int,
    activeItemCount: Int,
    notesCount: Int = 0,
    queuedCount: Int,
    viewMode: ChatViewMode,
    expanded: Boolean = true,
    onToggleExpanded: () -> Unit = {},
    onSelectViewMode: (ChatViewMode) -> Unit,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToday: () -> Unit,
    onTriggerSync: () -> Unit
) {
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(DotCanvas)
            .statusBarsPadding()
            .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 6.dp)
    ) {
        // Riga 1: Capsula data unificata < • Oggi > + pillola compatta kcal (quando collassato) oppure Sync + chiudi
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DotSurfaceRaised,
                modifier = Modifier.border(1.dp, DotDivider, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousDay, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Giorno precedente",
                            tint = DotTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !isToday, onClick = onJumpToday)
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        if (isToday) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(DotAccent)
                            )
                            Spacer(Modifier.width(7.dp))
                        }
                        Text(
                            text = dateLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = DotTextPrimary
                        )
                    }

                    IconButton(
                        onClick = onNextDay,
                        enabled = !isToday,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Giorno successivo",
                            tint = if (!isToday) DotTextPrimary else DotOutline,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedContent(
                targetState = expanded,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "top_right_pill_transition"
            ) { isExp ->
                if (!isExp) {
                    // Stato collassato: micro-pillola calorie + chevron per espandere con 1 tap o drag giù
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = DotSurfaceRaised,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                            .clickable(onClick = onToggleExpanded)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = numberFmt.format(totals.kcalInt),
                                fontFamily = DotDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = DotTextPrimary
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "kcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = DotTextSecondary
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Espandi barre",
                                tint = DotTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                } else {
                    val syncIcon = when {
                        !settings.hasSheetsEndpoint -> Icons.Rounded.CloudOff
                        pendingSyncCount > 0 -> Icons.Rounded.CloudQueue
                        else -> Icons.Rounded.CloudDone
                    }
                    val syncTint = when {
                        !settings.hasSheetsEndpoint -> DotTextSecondary.copy(alpha = 0.7f)
                        settings.lastSyncError != null -> DotAccent
                        pendingSyncCount > 0 -> DotPeriwinkle
                        else -> SourceDbGreen
                    }
                    val syncText = when {
                        !settings.hasSheetsEndpoint -> "Locale"
                        settings.lastSyncError != null -> "Errore"
                        pendingSyncCount > 0 -> "$pendingSyncCount"
                        else -> "Sync"
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DotSurfaceRaised,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                                .clickable(onClick = onTriggerSync)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(syncIcon, contentDescription = "Stato sync Sheets", tint = syncTint, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = syncText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = syncTint
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DotSurfaceRaised,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                                .clickable(onClick = onToggleExpanded)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ExpandLess,
                                    contentDescription = "Collassa barre",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(tween(200)),
            exit = shrinkVertically(
                animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMedium)
            ) + fadeOut(tween(140))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.height(8.dp))

                // Riga 2: Pannello #1B1B1D 24dp con valori assorbiti e target ENTRAMBI in Doto + 3 barre macro
                Surface(
                    color = DotSurfaceRaised,
                    shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val kcalTarget = settings.targetKcal?.takeIf { it > 0 }
                            if (kcalTarget != null) {
                                DotRatioMetricValue(
                                    value = numberFmt.format(totals.kcalInt),
                                    target = numberFmt.format(kcalTarget),
                                    unit = "kcal",
                                    valueSize = 28.sp,
                                    targetSize = 17.sp,
                                    valueColor = DotTextPrimary,
                                    targetColor = DotTextSecondary,
                                    unitColor = DotTextSecondary,
                                    gap = 5.dp
                                )
                            } else {
                                DotMetricValue(
                                    value = numberFmt.format(totals.kcalInt),
                                    unit = "kcal",
                                    valueSize = 28.sp,
                                    valueColor = DotTextPrimary,
                                    unitColor = DotTextSecondary,
                                    gap = 5.dp
                                )
                            }

                            kcalTarget?.let { target ->
                                val diff = totals.kcalInt - target
                                val isBulk = settings.weightGoalMode == WeightGoalMode.BULK
                                val badgeColor = when {
                                    diff == 0 -> SourceDbGreen
                                    isBulk && diff in -120..300 -> SourceDbGreen
                                    isBulk && diff < -120 -> DotPeriwinkle
                                    isBulk && diff > 300 -> SourceEstAmber
                                    !isBulk && diff <= 100 -> SourceDbGreen
                                    else -> DotAccent
                                }
                                val signText = if (diff >= 0) "+${numberFmt.format(diff)}" else numberFmt.format(diff)
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = badgeColor.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = signText,
                                            fontFamily = DotDisplayFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = badgeColor,
                                            modifier = Modifier.alignByBaseline()
                                        )
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            text = "kcal",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = badgeColor,
                                            modifier = Modifier.alignByBaseline()
                                        )
                                    }
                                }
                            }
                        }

                        settings.targetKcal?.takeIf { it > 0 }?.let { target ->
                            Spacer(Modifier.height(8.dp))
                            val animatedKcalProgress by animateFloatAsState(
                                targetValue = (totals.kcal / target.toDouble()).toFloat().coerceIn(0f, 1f),
                                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                                label = "kcal_progress"
                            )
                            LinearProgressIndicator(
                                progress = { animatedKcalProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = DotPeriwinkle,
                                trackColor = DotOutline,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MacroColumnCell(
                                label = "Proteine",
                                value = totals.proteinInt,
                                target = settings.targetProtein,
                                valueColor = DotPeriwinkle,
                                modifier = Modifier.weight(1f)
                            )
                            MacroColumnCell(
                                label = "Carbo",
                                value = totals.carbsInt,
                                target = settings.targetCarbs,
                                valueColor = DotTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            MacroColumnCell(
                                label = "Grassi",
                                value = totals.fatInt,
                                target = settings.targetFat,
                                valueColor = FatAccent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Riga 3: Selettore rapido Chat | Panoramica Oggi (N) | Note (M)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DotSurfaceRaised,
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DotDivider, RoundedCornerShape(16.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val chatLabel = if (queuedCount > 0) "Chat · $queuedCount" else "Chat"
                        val overviewLabel = if (isToday) "Oggi ($activeItemCount)" else "Giorno ($activeItemCount)"
                        val notesLabel = if (notesCount > 0) "Note ($notesCount)" else "Note"

                        DotSegmentTab(
                            label = chatLabel,
                            selected = viewMode == ChatViewMode.CHAT,
                            accentDot = queuedCount > 0,
                            onClick = { onSelectViewMode(ChatViewMode.CHAT) },
                            modifier = Modifier.weight(1f)
                        )
                        DotSegmentTab(
                            label = overviewLabel,
                            selected = viewMode == ChatViewMode.TODAY_OVERVIEW,
                            accentDot = false,
                            onClick = { onSelectViewMode(ChatViewMode.TODAY_OVERVIEW) },
                            modifier = Modifier.weight(1f)
                        )
                        DotSegmentTab(
                            label = notesLabel,
                            selected = viewMode == ChatViewMode.NOTES,
                            accentDot = false,
                            onClick = { onSelectViewMode(ChatViewMode.NOTES) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroColumnCell(
    label: String,
    value: Int,
    target: Int?,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(DotSurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(valueColor)
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(3.dp))
        val validTarget = target?.takeIf { it > 0 }
        if (validTarget != null) {
            DotRatioMetricValue(
                value = "${value}g",
                target = "$validTarget",
                valueSize = 15.sp,
                targetSize = 11.5.sp,
                valueColor = valueColor,
                targetColor = DotTextSecondary,
                gap = 3.dp
            )
            Spacer(Modifier.height(4.dp))
            val animatedMacroProgress by animateFloatAsState(
                targetValue = (value.toFloat() / validTarget.toFloat()).coerceIn(0f, 1f),
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                label = "macro_progress_$label"
            )
            LinearProgressIndicator(
                progress = { animatedMacroProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .clip(CircleShape),
                color = valueColor.copy(alpha = 0.85f),
                trackColor = DotOutline,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        } else {
            DotMetricValue(
                value = "${value}g",
                unit = "",
                valueSize = 15.sp,
                valueColor = valueColor,
                unitColor = DotTextSecondary,
                gap = 2.dp
            )
        }
    }
}

private enum class MealTimeSlot(val label: String) {
    MORNING("Mattina"),
    LUNCH("Pranzo"),
    SNACK("Spuntino"),
    EVENING("Sera")
}

private fun mealSlotForTimestamp(timestampMs: Long): MealTimeSlot {
    val hour = Instant.ofEpochMilli(timestampMs).atZone(ZoneId.systemDefault()).hour
    return when {
        hour in 4..10 -> MealTimeSlot.MORNING
        hour in 11..14 -> MealTimeSlot.LUNCH
        hour in 15..18 -> MealTimeSlot.SNACK
        else -> MealTimeSlot.EVENING
    }
}

@Composable
private fun TodayFoodOverviewList(
    dateLabel: String,
    isToday: Boolean,
    activeLogs: List<MealLogEntity>,
    totalDayKcal: Double,
    dayWeightKg: Double?,
    queuedCount: Int,
    onItemTap: (MealLogEntity) -> Unit,
    onSuggestionClick: (String) -> Unit,
    bottomContentPadding: Dp = 16.dp,
    modifier: Modifier = Modifier
) {
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }

    if (activeLogs.isEmpty() && dayWeightKg == null && queuedCount == 0) {
        EmptyChatDayState(
            isToday = isToday,
            hasGeminiKey = true,
            onSuggestionClick = onSuggestionClick,
            modifier = modifier.padding(bottom = bottomContentPadding)
        )
        return
    }

    val groupedBySlot = remember(activeLogs) {
        MealTimeSlot.entries.mapNotNull { slot ->
            val itemsInSlot = activeLogs.filter { mealSlotForTimestamp(it.timestamp) == slot }
            if (itemsInSlot.isEmpty()) null else slot to itemsInSlot
        }
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = TangerinesDimens.ScreenHorizontalPadding,
            end = TangerinesDimens.ScreenHorizontalPadding,
            top = 8.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (queuedCount > 0) {
            item(key = "overview_queue_banner") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = DotPeriwinkle.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = DotPeriwinkle
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (queuedCount == 1) {
                                "1 alimento in elaborazione: apparirà qui appena pronto."
                            } else {
                                "$queuedCount alimenti in coda: appariranno qui in sequenza."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextPrimary
                        )
                    }
                }
            }
        }

        if (dayWeightKg != null) {
            item(key = "overview_weight") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = DotSurfaceRaised,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.MonitorWeight,
                                contentDescription = null,
                                tint = DotPeriwinkle,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Peso · $dateLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DotTextSecondary
                            )
                        }
                        DotMetricValue(
                            value = String.format(Locale.ITALIAN, "%.2f", dayWeightKg),
                            unit = "kg",
                            valueSize = 18.sp
                        )
                    }
                }
            }
        }

        groupedBySlot.forEach { (slot, slotItems) ->
            item(key = "slot-${slot.name}") {
                val slotKcal = slotItems.sumOf { it.kcal }.roundToInt()
                val slotProt = slotItems.sumOf { it.protein }
                Surface(
                    shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
                    color = DotSurfaceRaised,
                    tonalElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(DotAccent)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = "${slot.label} · ${slotItems.size} ${if (slotItems.size == 1) "voce" else "voci"}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotTextPrimary
                                )
                            }
                            Text(
                                text = "${numberFmt.format(slotKcal)} kcal · P ${formatOneDec(slotProt)}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = DotTextSecondary
                            )
                        }

                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = DotDivider)

                        slotItems.forEachIndexed { idx, item ->
                            OverviewMealRow(
                                item = item,
                                shareOfDay = if (totalDayKcal > 0.0) (item.kcal / totalDayKcal).toFloat().coerceIn(0f, 1f) else 0f,
                                onClick = { onItemTap(item) }
                            )
                            if (idx < slotItems.lastIndex) {
                                HorizontalDivider(color = DotDivider.copy(alpha = 0.7f))
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun OverviewMealRow(
    item: MealLogEntity,
    shareOfDay: Float,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.foodName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DotTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(6.dp))
                    val isDb = item.source == FoodSource.DATABASE
                    SourceChip(
                        label = if (isDb) "DB" else "Stima",
                        bg = if (isDb) SourceDbGreenBg else SourceEstAmberBg,
                        fg = if (isDb) SourceDbGreen else SourceEstAmber
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${DateUtils.formatTime(item.timestamp)} · ${item.grams.roundToInt()}g · P ${formatOneDec(item.protein)} · C ${formatOneDec(item.carbs)} · G ${formatOneDec(item.fat)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            DotMetricValue(
                value = "${item.kcal.roundToInt()}",
                unit = "kcal",
                valueSize = 15.sp,
                valueColor = DotTextPrimary,
                unitColor = DotTextSecondary,
                gap = 3.dp
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Rounded.Edit,
                contentDescription = "Modifica",
                tint = DotTextSecondary.copy(alpha = 0.7f),
                modifier = Modifier.size(14.dp)
            )
        }
        Spacer(Modifier.height(5.dp))
        LinearProgressIndicator(
            progress = { shareOfDay.coerceAtLeast(0.02f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .clip(CircleShape),
            color = if (item.source == FoodSource.DATABASE) DotPeriwinkle.copy(alpha = 0.85f) else SourceEstAmber.copy(alpha = 0.85f),
            trackColor = DotSurfaceInteractive,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun QueuedUserInputBubble(
    item: QueuedUserInput,
    queuePosition: Int,
    onCancel: () -> Unit
) {
    val isProcessing = item.status == QueuedInputStatus.PROCESSING
    val borderColor = if (isProcessing) DotPeriwinkle.copy(alpha = 0.7f) else DotOutline

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .border(1.dp, borderColor, RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)),
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = DotSurfaceInteractive.copy(alpha = if (isProcessing) 0.95f else 0.75f),
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                item.imagePath?.let { path ->
                    LocalThumbnailImage(
                        path = path,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(110.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DotTextPrimary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (isProcessing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(11.dp),
                            strokeWidth = 1.6.dp,
                            color = DotPeriwinkle
                        )
                        Text(
                            text = "In elaborazione…",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotPeriwinkle,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        Text(
                            text = "In coda #$queuePosition",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = DotSurfaceRaised,
                            modifier = Modifier.clickable(onClick = onCancel)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Annulla voce in coda",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "Annulla",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DotTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetFirstPinBanner(
    onPinClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = DotSurfaceRaised
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Widgets,
                contentDescription = null,
                tint = DotAccent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Aggiungi il widget 2×1 alla Home per dettare in 1 tap.",
                style = MaterialTheme.typography.bodySmall,
                color = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onPinClick, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Text("Aggiungi", fontWeight = FontWeight.Bold, color = DotPeriwinkle)
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Chiudi", tint = DotTextSecondary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmptyChatDayState(
    isToday: Boolean,
    hasGeminiKey: Boolean,
    onSuggestionClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isToday) "TANGERINES" else "NO LOGS",
            fontFamily = DotDisplayFont,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            letterSpacing = 1.4.sp,
            color = DotTextPrimary
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (hasGeminiKey) {
                "Scrivi, detta a voce o fotografa un'etichetta. Puoi inviare più alimenti di seguito senza attendere."
            } else {
                "Pronto offline con i tuoi alimenti in FoodDatabase. Aggiungi la Gemini API key in Settings per stime libere."
            },
            style = MaterialTheme.typography.bodySmall,
            color = DotTextSecondary,
            textAlign = TextAlign.Center
        )
        if (isToday) {
            Spacer(Modifier.height(18.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "200g pollo e 100g riso",
                    "2 mandarini",
                    "1 vasetto yogurt greco",
                    "peso 64,4"
                ).forEach { sample ->
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = DotSurfaceElevated,
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .border(1.dp, DotOutline, RoundedCornerShape(13.dp))
                            .clickable { onSuggestionClick(sample) }
                    ) {
                        Text(
                            text = sample,
                            style = MaterialTheme.typography.labelMedium,
                            color = DotTextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(
    entry: ChatEntryUi,
    playbackState: VoicePlaybackState,
    onTogglePlay: (String) -> Unit,
    onReprocessAudio: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        val bubbleShape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
        Surface(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .border(1.dp, DotOutline, bubbleShape),
            shape = bubbleShape,
            color = DotSurfaceInteractive,
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                entry.message.imagePath?.let { path ->
                    LocalThumbnailImage(
                        path = path,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }
                entry.message.audioPath?.let { audioPath ->
                    VoiceNotePlayerPill(
                        audioPath = audioPath,
                        savedDurationMs = entry.message.audioDurationMs,
                        playbackState = playbackState,
                        onTogglePlay = { onTogglePlay(audioPath) },
                        onReprocess = onReprocessAudio
                    )
                    Spacer(Modifier.height(7.dp))
                }
                Text(
                    text = entry.message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DotTextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = DateUtils.formatTime(entry.message.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun VoiceNotePlayerPill(
    audioPath: String,
    savedDurationMs: Long?,
    playbackState: VoicePlaybackState,
    onTogglePlay: () -> Unit,
    onReprocess: (() -> Unit)? = null
) {
    val isThisActive = playbackState.activePath == audioPath
    val isPlaying = isThisActive && playbackState.isPlaying
    val totalMs = if (isThisActive && playbackState.durationMs > 0) {
        playbackState.durationMs.toLong()
    } else {
        savedDurationMs ?: 0L
    }
    val progress = if (isThisActive && totalMs > 0L) {
        (playbackState.positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val timeText = if (isThisActive && playbackState.positionMs > 0) {
        "${VoiceNoteHelper.formatDuration(playbackState.positionMs.toLong())} / ${VoiceNoteHelper.formatDuration(totalMs)}"
    } else {
        VoiceNoteHelper.formatDuration(totalMs)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(DotSurfaceElevated)
            .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(if (isPlaying) DotAccent else DotSurfaceInteractive)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pausa" else "Riproduci nota vocale",
                tint = DotTextPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(9.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VOCALE",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.6.sp,
                    color = DotPeriwinkle,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = timeText,
                    fontFamily = DotDisplayFont,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = DotTextPrimary
                )
            }
            Spacer(Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = if (isPlaying) DotAccent else DotPeriwinkle,
                trackColor = DotOutline,
                gapSize = 0.dp,
                drawStopIndicator = {}
            )
        }
        if (onReprocess != null) {
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(DotSurfaceInteractive)
                    .clickable(onClick = onReprocess),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Rianalizza con Gemini",
                    tint = DotTextSecondary,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun EssentialRecordingLiveBanner(
    state: EssentialRecordingState,
    onStop: () -> Unit,
    onCancel: () -> Unit
) {
    var elapsedSec by remember(state) { mutableIntStateOf(0) }
    LaunchedEffect(state) {
        if (state is EssentialRecordingState.Recording) {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - state.startedAtMs) / 1_000L).toInt().coerceAtLeast(0)
                delay(250L)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (state is EssentialRecordingState.Recording) DotAccentContainer else DotSurfaceRaised,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 4.dp)
            .border(
                1.dp,
                if (state is EssentialRecordingState.Recording) DotAccent.copy(alpha = 0.6f) else DotDivider,
                RoundedCornerShape(16.dp)
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state is EssentialRecordingState.Recording) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(DotAccent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Essential Key · Registrazione",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = String.format(Locale.US, "%d:%02d", elapsedSec / 60, elapsedSec % 60),
                    fontFamily = DotDisplayFont,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = DotTextPrimary
                )
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(DotCanvas.copy(alpha = 0.45f))
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Annulla", tint = DotTextSecondary, modifier = Modifier.size(15.dp))
                }
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(DotAccent)
                        .clickable(onClick = onStop),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Salva", tint = DotTextPrimary, modifier = Modifier.size(15.dp))
                }
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = DotPeriwinkle
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Elaborazione nota vocale con Gemini...",
                    style = MaterialTheme.typography.labelMedium,
                    color = DotTextSecondary
                )
            }
        }
    }
}

@Composable
private fun AssistantMealCard(
    entry: ChatEntryUi,
    onItemTap: (MealLogEntity) -> Unit,
    onNotePinToggle: (String) -> Unit,
    onNoteEdit: (PersonalNoteEntity) -> Unit,
    onNoteDelete: (String) -> Unit,
    onSaveProposedFood: (ProposedFoodItem) -> Unit
) {
    val isError = entry.message.actionType == "ERROR"
    val isOffline = entry.message.actionType?.startsWith("OFFLINE_") == true
    val cardColor = if (isError) MaterialTheme.colorScheme.errorContainer else DotSurfaceRaised

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isError) {
                    Modifier.border(1.dp, DotAccent.copy(alpha = 0.55f), RoundedCornerShape(TangerinesDimens.CardCornerRadius))
                } else Modifier
            ),
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = cardColor,
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            val cardTimestamp = entry.items.firstOrNull()?.timestamp ?: entry.message.timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = entry.message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = DotTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOffline) {
                        SourceChip(label = "LOCAL", bg = DotSurfaceInteractive, fg = DotPeriwinkle)
                    }
                    Text(
                        text = DateUtils.formatTime(cardTimestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = DotTextSecondary
                    )
                }
            }

            if (entry.items.isNotEmpty()) {
                Spacer(Modifier.height(9.dp))
                HorizontalDivider(color = DotDivider)
                entry.items.forEachIndexed { idx, item ->
                    MealLogBreakdownRow(
                        item = item,
                        onClick = { onItemTap(item) }
                    )
                    if (idx < entry.items.lastIndex) {
                        HorizontalDivider(color = DotDivider.copy(alpha = 0.7f))
                    }
                }

                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (entry.items.size > 1) "TOTALE PASTO" else "TOTALE",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = DotTextSecondary,
                            letterSpacing = 0.6.sp
                        )
                        DotMetricValue(
                            value = "${entry.mealKcal.roundToInt()}",
                            unit = "kcal · P ${formatOneDec(entry.mealProtein)} · C ${formatOneDec(entry.mealCarbs)} · G ${formatOneDec(entry.mealFat)}",
                            valueSize = 17.sp,
                            valueColor = DotTextPrimary,
                            unitColor = DotTextSecondary,
                            gap = 5.dp
                        )
                    }
                }
            }

            if (entry.notes.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                entry.notes.forEachIndexed { idx, note ->
                    PersonalNoteInlineBox(
                        note = note,
                        onPinToggle = { onNotePinToggle(note.id) },
                        onEdit = { onNoteEdit(note) },
                        onDelete = { onNoteDelete(note.id) }
                    )
                    if (idx < entry.notes.lastIndex) {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            entry.proposedFood?.let { proposed ->
                Spacer(Modifier.height(10.dp))
                ProposedFoodBox(
                    proposed = proposed,
                    alreadySaved = entry.message.proposedFoodSaved,
                    onSaveClick = { onSaveProposedFood(proposed) }
                )
            }
        }
    }
}

@Composable
private fun MealLogBreakdownRow(
    item: MealLogEntity,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.foodName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                val isDb = item.source == FoodSource.DATABASE
                SourceChip(
                    label = if (isDb) "DB" else "Stima",
                    bg = if (isDb) SourceDbGreenBg else SourceEstAmberBg,
                    fg = if (isDb) SourceDbGreen else SourceEstAmber
                )
            }
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${DateUtils.formatTime(item.timestamp)} · ${item.grams.roundToInt()}g · ",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary
                )
                Text(
                    text = "P ${formatOneDec(item.protein)}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotPeriwinkle,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = " · C ${formatOneDec(item.carbs)}g · G ${formatOneDec(item.fat)}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        DotMetricValue(
            value = "${item.kcal.roundToInt()}",
            unit = "kcal",
            valueSize = 15.sp,
            valueColor = DotTextPrimary,
            unitColor = DotTextSecondary,
            gap = 3.dp
        )
        Spacer(Modifier.width(6.dp))
        Icon(
            Icons.Rounded.Edit,
            contentDescription = "Modifica grammi",
            tint = DotTextSecondary.copy(alpha = 0.7f),
            modifier = Modifier.size(14.dp)
        )
    }
}

@Composable
private fun SourceChip(label: String, bg: Color, fg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg
        )
    }
}

@Composable
private fun ProposedFoodBox(
    proposed: ProposedFoodItem,
    alreadySaved: Boolean,
    onSaveClick: () -> Unit
) {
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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (alreadySaved) "${proposed.name} · Salvato" else "Salva \"${proposed.name}\" in DB?",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (alreadySaved) SourceDbGreen else DotTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${proposed.kcalPer100g.roundToInt()} kcal · P ${formatOneDec(proposed.proteinPer100g)} · C ${formatOneDec(proposed.carbsPer100g)} · G ${formatOneDec(proposed.fatPer100g)} /100g",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                proposed.unitWeightGrams?.let { w ->
                    Text(
                        text = "1 ${proposed.unitLabel ?: "pezzo"} = ${w.roundToInt()}g",
                        style = MaterialTheme.typography.labelSmall,
                        color = DotPeriwinkle
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (alreadySaved) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SourceDbGreenBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Salvato",
                        tint = SourceDbGreen,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = DotSurfaceInteractive,
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .border(1.dp, DotOutline, RoundedCornerShape(11.dp))
                        .clickable(onClick = onSaveClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = SourceDbGreen,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Salva",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = DotTextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatInputBar(
    text: String,
    onTextChange: (String) -> Unit,
    pendingPhotoPath: String?,
    onClearPhoto: () -> Unit,
    isListening: Boolean,
    partialVoiceText: String,
    voiceRmsLevel: Float,
    queuedItems: List<QueuedUserInput>,
    onCancelQueued: (String) -> Unit,
    hasExternalBottomBar: Boolean,
    backdrop: Backdrop,
    onMicClick: () -> Unit,
    onCancelVoice: () -> Unit,
    onCameraClick: () -> Unit,
    onSendClick: () -> Unit
) {
    var elapsedSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(isListening) {
        elapsedSec = 0
        while (isListening) {
            delay(1_000L)
            elapsedSec += 1
        }
    }

    val insetsModifier = if (hasExternalBottomBar) {
        Modifier
            .navigationBarsPadding()
            .padding(bottom = TangerinesDimens.FloatingNavBottomClearance)
    } else {
        Modifier
            .navigationBarsPadding()
            .imePadding()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(insetsModifier)
            .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding, vertical = 6.dp)
    ) {
        // Pillola scaletta live sopra il composer quando ci sono elementi in elaborazione / coda
        if (queuedItems.isNotEmpty()) {
            val active = queuedItems.first()
            val waitingCount = (queuedItems.size - 1).coerceAtLeast(0)
            val lastCancelable = queuedItems.lastOrNull { it.status == QueuedInputStatus.QUEUED }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .liquidGlass(
                        shape = CircleShape,
                        backdrop = backdrop
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.8.dp,
                        color = DotPeriwinkle
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (waitingCount > 0) {
                            "Elaboro \"${active.text}\" · +$waitingCount in coda"
                        } else {
                            "Elaboro \"${active.text}\" · puoi già inserire il prossimo"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = DotTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (lastCancelable != null) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Annulla",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = DotAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCancelQueued(lastCancelable.id) }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        if (isListening) {
            // Recorder inline Liquid Glass cremisi (sobrio, senza bagliori plastificati)
            val timerText = String.format(Locale.US, "%d:%02d", elapsedSec / 60, elapsedSec % 60)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(26.dp),
                        backdrop = backdrop,
                        tone = LiquidGlassTone.CRIMSON
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(DotAccent)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = partialVoiceText.ifBlank { "In ascolto... parla liberamente" },
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(DotCanvas.copy(alpha = 0.45f))
                                .clickable(onClick = onCancelVoice),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Annulla dettatura",
                                tint = DotTextSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Spacer(Modifier.width(10.dp))

                        LiveVoiceWaveformBars(
                            rmsLevel = voiceRmsLevel,
                            tick = elapsedSec,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(Modifier.width(10.dp))

                        Text(
                            text = timerText,
                            fontFamily = DotDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = DotTextPrimary
                        )

                        Spacer(Modifier.width(10.dp))

                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(DotAccent)
                                .clickable(onClick = onMicClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Stop,
                                contentDescription = "Ferma e invia",
                                tint = DotTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        } else {
            // Layout Apple iOS 26 Split: bottone Fotocamera circolare separato + capsula input Liquid Glass
            val canSend = text.isNotBlank() || pendingPhotoPath != null
            val composerShape = if (pendingPhotoPath != null) RoundedCornerShape(24.dp) else CircleShape
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlass(
                            shape = CircleShape,
                            backdrop = backdrop,
                            elevatedBorder = pendingPhotoPath != null
                        )
                        .clickable(onClick = onCameraClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.CameraAlt,
                        contentDescription = "Foto etichetta",
                        tint = if (pendingPhotoPath != null) DotPeriwinkle else DotTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .liquidGlass(
                            shape = composerShape,
                            backdrop = backdrop,
                            elevatedBorder = canSend
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (pendingPhotoPath != null) 8.dp else 16.dp,
                                end = 5.dp,
                                top = if (pendingPhotoPath != null) 8.dp else 4.dp,
                                bottom = 4.dp
                            )
                    ) {
                        if (pendingPhotoPath != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 3.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(46.dp)) {
                                    LocalThumbnailImage(
                                        path = pendingPhotoPath,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(11.dp))
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(DotCanvas)
                                            .border(1.dp, DotOutline, CircleShape)
                                            .clickable(onClick = onClearPhoto),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = "Rimuovi foto",
                                            tint = DotTextPrimary,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(DotPeriwinkle)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "Etichetta allegata",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DotTextPrimary
                                        )
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "Invia così o aggiungi grammi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DotTextSecondary
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 40.dp)
                                .padding(start = if (pendingPhotoPath != null) 8.dp else 0.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BasicTextField(
                                value = text,
                                onValueChange = onTextChange,
                                maxLines = 4,
                                cursorBrush = SolidColor(DotAccent),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = DotTextPrimary),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (text.isEmpty()) {
                                            Text(
                                                text = when {
                                                    pendingPhotoPath != null -> "Aggiungi grammi (opzionale)..."
                                                    queuedItems.isNotEmpty() -> "Aggiungi il prossimo pasto..."
                                                    else -> "Scrivi un pasto o peso..."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = DotTextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )

                            if (canSend) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable(onClick = onMicClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Mic,
                                        contentDescription = "Dettatura vocale",
                                        tint = DotTextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(DotAccent)
                                        .clickable(onClick = onSendClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.ArrowUpward,
                                        contentDescription = "Invia",
                                        tint = DotTextPrimary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(DotAccent)
                                        .clickable(onClick = onMicClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.Mic,
                                        contentDescription = "Dettatura vocale",
                                        tint = DotTextPrimary,
                                        modifier = Modifier.size(19.dp)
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

@Composable
private fun LiveVoiceWaveformBars(
    rmsLevel: Float,
    tick: Int,
    modifier: Modifier = Modifier
) {
    val baseProfile = remember { listOf(0.28f, 0.52f, 0.78f, 0.42f, 0.94f, 0.65f, 1f, 0.48f, 0.72f, 0.86f, 0.36f, 0.68f, 0.92f, 0.55f, 0.38f, 0.62f, 0.3f) }
    val energy = (0.35f + rmsLevel * 0.65f).coerceIn(0.25f, 1f)
    Row(
        modifier = modifier.height(24.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        baseProfile.forEachIndexed { idx, profile ->
            val shifted = baseProfile[(idx + tick) % baseProfile.size]
            val hDp = (5f + shifted * energy * 19f).dp
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(hDp)
                    .clip(CircleShape)
                    .background(if (idx % 3 == 0) DotAccent else DotAccent.copy(alpha = 0.55f))
            )
        }
    }
}

private enum class EditLogTab(val label: String) {
    PORTION("Porzione"),
    FROM_DB("Dal DB"),
    MANUAL("Manuale")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditMealLogSheet(
    state: EditLogState,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit,
    onReplaceWithDbFood: (String, Double) -> Unit,
    onSaveCustom: (String, Double, Double, Double, Double, Double) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(state.log.id) { mutableStateOf(EditLogTab.PORTION) }
    var gramsText by remember(state.log.id) {
        mutableStateOf(
            if (state.log.grams % 1.0 == 0.0) state.log.grams.toInt().toString()
            else String.format(Locale.US, "%.1f", state.log.grams)
        )
    }
    var selectedDbFoodId by remember(state.log.id) { mutableStateOf<String?>(null) }

    var customName by remember(state.log.id) { mutableStateOf(state.log.foodName) }
    var customKcal by remember(state.log.id) { mutableStateOf(state.log.kcal.roundToInt().toString()) }
    var customProt by remember(state.log.id) { mutableStateOf(formatOneDec(state.log.protein).replace(',', '.')) }
    var customCarbs by remember(state.log.id) { mutableStateOf(formatOneDec(state.log.carbs).replace(',', '.')) }
    var customFat by remember(state.log.id) { mutableStateOf(formatOneDec(state.log.fat).replace(',', '.')) }

    val customMode = activeTab == EditLogTab.MANUAL
    val activeLinkedFood = remember(selectedDbFoodId, state) {
        if (selectedDbFoodId != null) {
            state.allFoods.firstOrNull { it.id == selectedDbFoodId }
        } else {
            state.linkedFood
        }
    }

    val parsedGrams = gramsText.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0)
    val previewLog = remember(parsedGrams, activeLinkedFood, state) {
        if (parsedGrams != null) {
            MacroCalculator.recalculateForNewGrams(state.log, activeLinkedFood, parsedGrams)
        } else {
            state.log
        }
    }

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            DotSheetHeader(
                title = activeLinkedFood?.name ?: state.log.foodName,
                subtitle = when {
                    customMode -> "Valori personalizzati manuali"
                    activeLinkedFood != null -> "Ricalcolo esatto da FoodDatabase locale"
                    else -> "Ricalcolo proporzionale da stima"
                },
                onClose = onDismiss,
                titleUsesDotFont = false
            )

            Spacer(Modifier.height(14.dp))

            // Selettore segmentato pulito Porzione | Dal DB | Manuale
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DotSurfaceElevated,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    EditLogTab.entries.forEach { tab ->
                        DotSegmentTab(
                            label = tab.label,
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (activeTab == EditLogTab.FROM_DB) {
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    state.allFoods.take(15).forEach { food ->
                        val isSelected = (selectedDbFoodId ?: state.linkedFood?.id) == food.id
                        DotSelectablePill(
                            label = food.name,
                            selected = isSelected,
                            accentDotColor = DotPeriwinkle,
                            onClick = { selectedDbFoodId = food.id }
                        )
                    }
                }
            }

            if (!customMode) {
                Spacer(Modifier.height(14.dp))

                // Live Hero Card quantità & calorie in Doto
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DotDivider, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "QUANTITÀ",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                color = DotTextSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            DotMetricValue(
                                value = (parsedGrams ?: state.log.grams).roundToInt().toString(),
                                unit = "g",
                                valueSize = 28.sp,
                                valueColor = DotTextPrimary,
                                gap = 4.dp
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "TOTALE",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp,
                                color = DotTextSecondary
                            )
                            Spacer(Modifier.height(2.dp))
                            DotMetricValue(
                                value = "${previewLog.kcal.roundToInt()}",
                                unit = "kcal",
                                valueSize = 23.sp,
                                valueColor = DotTextPrimary,
                                gap = 4.dp
                            )
                            Spacer(Modifier.height(5.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                DotMacroBadge("P", "${formatOneDec(previewLog.protein)}g", DotPeriwinkle)
                                DotMacroBadge("C", "${formatOneDec(previewLog.carbs)}g", DotTextPrimary)
                                DotMacroBadge("G", "${formatOneDec(previewLog.fat)}g", FatAccent)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Stepper tattili flat OLED in Doto
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val step = activeLinkedFood?.unitWeightGrams?.roundToInt() ?: 10
                    val bigStep = if (activeLinkedFood?.unitWeightGrams != null) step * 2 else 50
                    val deltas = listOf(-bigStep, -step, step, bigStep)
                    deltas.forEach { delta ->
                        val isPositive = delta > 0
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DotSurfaceInteractive,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, DotOutline, RoundedCornerShape(14.dp))
                                .clickable {
                                    val current = gramsText.replace(',', '.').toDoubleOrNull() ?: state.log.grams
                                    val next = (current + delta).coerceAtLeast(1.0)
                                    gramsText = next.roundToInt().toString()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isPositive) "+${delta}g" else "${delta}g",
                                    fontFamily = DotDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = if (isPositive) DotTextPrimary else Color(0xFFC4C4CA)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                DotFilledTextField(
                    label = "GRAMMI ESATTI",
                    value = gramsText,
                    onValueChange = { gramsText = it },
                    suffix = "g",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
            } else {
                Spacer(Modifier.height(12.dp))
                DotFilledTextField(
                    label = "NOME ALIMENTO",
                    value = customName,
                    onValueChange = { customName = it }
                )
                Spacer(Modifier.height(8.dp))
                DotFilledTextField(
                    label = "GRAMMI",
                    value = gramsText,
                    onValueChange = { gramsText = it },
                    suffix = "g",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DotFilledTextField(
                        label = "KCAL",
                        value = customKcal,
                        onValueChange = { customKcal = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    DotFilledTextField(
                        label = "P (G)",
                        value = customProt,
                        onValueChange = { customProt = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DotFilledTextField(
                        label = "C (G)",
                        value = customCarbs,
                        onValueChange = { customCarbs = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    DotFilledTextField(
                        label = "G (G)",
                        value = customFat,
                        onValueChange = { customFat = it },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DotActionButton(
                    label = "Elimina",
                    icon = Icons.Rounded.DeleteOutline,
                    style = DotButtonStyle.DESTRUCTIVE,
                    onClick = onDelete,
                    modifier = Modifier.weight(0.95f)
                )
                DotActionButton(
                    label = "Salva modifiche",
                    icon = Icons.Rounded.Check,
                    style = DotButtonStyle.PRIMARY,
                    enabled = parsedGrams != null && parsedGrams > 0.0,
                    onClick = {
                        val g = parsedGrams ?: return@DotActionButton
                        when {
                            customMode -> {
                                onSaveCustom(
                                    customName,
                                    g,
                                    customKcal.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                    customProt.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                    customCarbs.replace(',', '.').toDoubleOrNull() ?: 0.0,
                                    customFat.replace(',', '.').toDoubleOrNull() ?: 0.0
                                )
                            }
                            selectedDbFoodId != null -> {
                                onReplaceWithDbFood(selectedDbFoodId!!, g)
                            }
                            else -> onSave(g)
                        }
                    },
                    modifier = Modifier.weight(1.45f)
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PersonalNoteInlineBox(
    note: PersonalNoteEntity,
    onPinToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DotSurfaceElevated,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DotDivider, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    SourceChip(
                        label = note.category.uppercase(Locale.ITALIAN),
                        bg = DotPeriwinkle.copy(alpha = 0.16f),
                        fg = DotPeriwinkle
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = DotTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onPinToggle, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Fissa appunto",
                            tint = if (note.isPinned) DotAccent else DotTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Modifica appunto",
                            tint = DotTextSecondary.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Elimina appunto",
                            tint = DotTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
            if (note.body.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = DotTextPrimary.copy(alpha = 0.92f)
                )
            }
            if (note.tags.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = note.tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.joinToString("  ") { "#$it" },
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalNotesList(
    notes: List<PersonalNoteEntity>,
    playbackState: VoicePlaybackState,
    onTogglePlay: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onEditNote: (PersonalNoteEntity) -> Unit,
    onDeleteNote: (String) -> Unit,
    bottomContentPadding: Dp,
    modifier: Modifier = Modifier
) {
    var selectedCategory by rememberSaveable { mutableStateOf("Tutti") }
    val categories = remember(notes) {
        listOf("Tutti") + notes.map { it.category }.distinct().sorted()
    }
    val filtered = remember(notes, selectedCategory) {
        if (selectedCategory == "Tutti") notes else notes.filter { it.category == selectedCategory }
    }

    if (notes.isEmpty()) {
        Column(
            modifier = modifier
                .padding(horizontal = 24.dp)
                .padding(bottom = bottomContentPadding),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "NOTE & VOCALI",
                fontFamily = DotDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                letterSpacing = 1.2.sp,
                color = DotTextPrimary
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tieni premuto l'Essential Key o scrivi in Chat qualsiasi appunto, promemoria, spesa o nota di allenamento: Gemini li organizza qui con l'audio originale.",
                style = MaterialTheme.typography.bodySmall,
                color = DotTextSecondary,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = TangerinesDimens.ScreenHorizontalPadding,
            end = TangerinesDimens.ScreenHorizontalPadding,
            top = 8.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (categories.size > 2) {
            item(key = "note_categories") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        DotSelectablePill(
                            label = cat,
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat }
                        )
                    }
                }
            }
        }

        items(filtered, key = { it.id }) { note ->
            Surface(
                shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
                color = DotSurfaceRaised,
                tonalElevation = 0.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (note.isPinned) {
                            Modifier.border(1.dp, DotAccent.copy(alpha = 0.4f), RoundedCornerShape(TangerinesDimens.CardCornerRadius))
                        } else Modifier
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            SourceChip(
                                label = note.category.uppercase(Locale.ITALIAN),
                                bg = DotPeriwinkle.copy(alpha = 0.16f),
                                fg = DotPeriwinkle
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "${DateUtils.formatDateLabel(note.dateIso)} · ${DateUtils.formatTime(note.timestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = DotTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onTogglePin(note.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = "Fissa",
                                    tint = if (note.isPinned) DotAccent else DotTextSecondary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = { onEditNote(note) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Modifica",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Elimina",
                                    tint = DotTextSecondary.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = DotTextPrimary
                    )
                    if (note.body.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = note.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextPrimary.copy(alpha = 0.9f)
                        )
                    }
                    note.audioPath?.let { path ->
                        Spacer(Modifier.height(10.dp))
                        VoiceNotePlayerPill(
                            audioPath = path,
                            savedDurationMs = note.audioDurationMs,
                            playbackState = playbackState,
                            onTogglePlay = { onTogglePlay(path) }
                        )
                    }
                    if (note.tags.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = note.tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.joinToString("  ") { "#$it" },
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditPersonalNoteSheet(
    note: PersonalNoteEntity,
    onDismiss: () -> Unit,
    onSave: (title: String, body: String, category: String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(note.id) { mutableStateOf(note.title) }
    var body by remember(note.id) { mutableStateOf(note.body) }
    var category by remember(note.id) { mutableStateOf(note.category) }
    val presetCategories = listOf("Appunto", "Promemoria", "Allenamento", "Salute", "Spesa", "Pensiero")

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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            DotSheetHeader(
                title = "MODIFICA APPUNTO",
                subtitle = "${DateUtils.formatDateLabel(note.dateIso)} · ${DateUtils.formatTime(note.timestamp)}",
                onClose = onDismiss
            )
            Spacer(Modifier.height(14.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                presetCategories.forEach { cat ->
                    DotSelectablePill(
                        label = cat,
                        selected = category.equals(cat, ignoreCase = true),
                        onClick = { category = cat }
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            DotFilledTextField(
                label = "TITOLO",
                value = title,
                onValueChange = { title = it },
                placeholder = "Titolo appunto"
            )
            Spacer(Modifier.height(10.dp))
            DotFilledTextField(
                label = "CONTENUTO",
                value = body,
                onValueChange = { body = it },
                placeholder = "Scrivi qui i tuoi punti...",
                singleLine = false
            )
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DotActionButton(
                    label = "Elimina",
                    icon = Icons.Rounded.DeleteOutline,
                    style = DotButtonStyle.DESTRUCTIVE,
                    onClick = onDelete,
                    modifier = Modifier.weight(0.9f)
                )
                DotActionButton(
                    label = "Salva",
                    icon = Icons.Rounded.Check,
                    style = DotButtonStyle.PRIMARY,
                    onClick = { onSave(title, body, category) },
                    modifier = Modifier.weight(1.3f)
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private object ThumbnailMemoryCache {
    private val cache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(8)

    fun get(path: String): androidx.compose.ui.graphics.ImageBitmap? = cache.get(path)

    fun put(path: String, bitmap: androidx.compose.ui.graphics.ImageBitmap) {
        cache.put(path, bitmap)
    }
}

@Composable
private fun LocalThumbnailImage(
    path: String,
    modifier: Modifier = Modifier
) {
    val imageBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = ThumbnailMemoryCache.get(path),
        key1 = path
    ) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxSide / sample > 640) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                BitmapFactory.decodeFile(path, opts)?.asImageBitmap()?.also {
                    ThumbnailMemoryCache.put(path, it)
                }
            }.getOrNull()
        }
    }
    imageBitmap?.let { bmp ->
        Image(
            bitmap = bmp,
            contentDescription = "Foto etichetta",
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

private fun formatOneDec(value: Double): String {
    val rounded = MacroCalculator.round1(value)
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else String.format(Locale.ITALIAN, "%.1f", rounded)
}

@Preview(showBackground = true)
@Composable
private fun DailySummaryTopBarPreview() {
    TangerinesTheme {
        DailySummaryTopBar(
            dateLabel = "Oggi",
            isToday = true,
            totals = DailyTotals(kcal = 1420.0, protein = 112.0, carbs = 140.0, fat = 45.0, itemCount = 5),
            settings = AppSettings(targetKcal = 2500, targetProtein = 150, targetCarbs = 300, targetFat = 65),
            pendingSyncCount = 0,
            activeItemCount = 5,
            queuedCount = 0,
            viewMode = ChatViewMode.CHAT,
            onSelectViewMode = {},
            onPreviousDay = {},
            onNextDay = {},
            onJumpToday = {},
            onTriggerSync = {}
        )
    }
}
