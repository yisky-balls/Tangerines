package com.yifeng.tangerines.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.yifeng.tangerines.R
import com.yifeng.tangerines.TangerinesApplication
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.MealLogEntity
import com.yifeng.tangerines.data.prefs.AppSettings
import com.yifeng.tangerines.domain.MacroCalculator
import com.yifeng.tangerines.domain.model.DailyTotals
import com.yifeng.tangerines.domain.model.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

internal data class WidgetSnapshot(
    val totals: DailyTotals = DailyTotals(),
    val targetKcal: Int? = null,
    val lastMealLabel: String? = null,
    val topFoods: List<FoodItemEntity> = emptyList(),
    val quickCounterFood: FoodItemEntity? = null,
    val quickCounterTodayCount: Int = 0,
    val voiceStatus: WidgetVoiceStatus = WidgetVoiceStatus.Idle
)

private fun buildSnapshot(
    totals: DailyTotals,
    settings: AppSettings,
    activeLogs: List<MealLogEntity>,
    foods: List<FoodItemEntity>,
    voiceStatus: WidgetVoiceStatus
): WidgetSnapshot {
    val latest = activeLogs.lastOrNull()
    val counterFood = resolveCounterFood(settings.quickCounterFoodId, foods)
    val todayCount = if (counterFood != null) {
        val unitGrams = counterFood.unitWeightGrams?.takeIf { it > 0.0 } ?: 100.0
        val totalGrams = activeLogs
            .filter {
                it.foodItemId == counterFood.id ||
                    MacroCalculator.normalizeText(it.foodName) == MacroCalculator.normalizeText(counterFood.name)
            }
            .sumOf { it.grams }
        if (totalGrams > 0.0) (totalGrams / unitGrams).roundToInt().coerceAtLeast(1) else 0
    } else 0

    return WidgetSnapshot(
        totals = totals,
        targetKcal = settings.targetKcal,
        lastMealLabel = latest?.let { "${it.foodName} (${it.grams.roundToInt()}g)" },
        topFoods = foods.take(3),
        quickCounterFood = counterFood,
        quickCounterTodayCount = todayCount,
        voiceStatus = voiceStatus
    )
}

private fun resolveCounterFood(preferredId: String?, foods: List<FoodItemEntity>): FoodItemEntity? {
    if (!preferredId.isNullOrBlank()) {
        foods.firstOrNull { it.id == preferredId }?.let { return it }
    }
    return foods.firstOrNull { MacroCalculator.normalizeText(it.name) == "mandarino" }
        ?: foods.firstOrNull { it.unitWeightGrams != null && it.unitWeightGrams > 0.0 }
        ?: foods.firstOrNull()
}

private suspend fun loadInitialAndFlow(context: Context): Pair<WidgetSnapshot, Flow<WidgetSnapshot>> {
    val app = context.applicationContext as TangerinesApplication
    val today = DateUtils.todayIso()

    val initialTotals = DailyTotals.fromRow(app.database.mealLogDao().getTotalsForDate(today))
    val initialSettings = app.settingsRepository.getSettings()
    val initialLogs = app.database.mealLogDao().getActiveForDate(today)
    val initialFoods = app.database.foodItemDao().getAll()
    val initialSnapshot = buildSnapshot(
        totals = initialTotals,
        settings = initialSettings,
        activeLogs = initialLogs,
        foods = initialFoods,
        voiceStatus = WidgetVoiceStateStore.status.value
    )

    val snapshotFlow = combine(
        app.database.mealLogDao().observeTotalsForDate(today),
        app.settingsRepository.settingsFlow,
        app.database.mealLogDao().observeActiveForDate(today),
        app.database.foodItemDao().observeAll(),
        WidgetVoiceStateStore.status
    ) { totalsRow, settings, activeLogs, foods, voiceStatus ->
        buildSnapshot(
            totals = DailyTotals.fromRow(totalsRow),
            settings = settings,
            activeLogs = activeLogs,
            foods = foods,
            voiceStatus = voiceStatus
        )
    }
    return initialSnapshot to snapshotFlow
}

class TangerinesWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (initialSnapshot, snapshotFlow) = loadInitialAndFlow(context)
        provideContent {
            val snapshot by snapshotFlow.collectAsState(initial = initialSnapshot)
            TangerinesWidgetContent(context = context, snapshot = snapshot, forceWide = false)
        }
    }
}

class TangerinesWideWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val (initialSnapshot, snapshotFlow) = loadInitialAndFlow(context)
        provideContent {
            val snapshot by snapshotFlow.collectAsState(initial = initialSnapshot)
            TangerinesWidgetContent(context = context, snapshot = snapshot, forceWide = true)
        }
    }
}

@Composable
internal fun TangerinesWidgetContent(
    context: Context,
    snapshot: WidgetSnapshot,
    forceWide: Boolean
) {
    val size = LocalSize.current
    val isWide = forceWide
    val isTall = size.height >= 110.dp

    // Exact Hevyn't OLED monochrome palette
    val cardBg = ColorProvider(Color(0xFF1B1B1D))
    val elevatedBg = ColorProvider(Color(0xFF222225))
    val recordingBg = ColorProvider(Color(0xFF261215))
    val processingBg = ColorProvider(Color(0xFF171926))
    val doneBg = ColorProvider(Color(0xFF142419))
    val pillBg = ColorProvider(Color(0xFF262628))
    val dividerColor = ColorProvider(Color(0xFF2E2E32))
    val primaryText = ColorProvider(Color(0xFFFFFFFF))
    val secondaryText = ColorProvider(Color(0xFF8E8E93))
    val accentRed = ColorProvider(Color(0xFFE5202E))
    val periwinkle = ColorProvider(Color(0xFF7C8CF8))
    val trackColor = ColorProvider(Color(0xFF2E2E32))

    val openChatAction = actionStartActivity(
        WidgetActions.openAppIntent(context, WidgetActions.ACTION_OPEN_CHAT)
    )
    val startBackgroundVoiceAction = actionStartActivity(
        WidgetActions.startBackgroundVoiceIntent(context)
    )
    val stopVoiceAction = actionRunCallback<StopWidgetVoiceAction>()
    val quickCameraAction = actionStartActivity(
        WidgetActions.openAppIntent(context, WidgetActions.ACTION_QUICK_CAMERA)
    )
    val counterFood = snapshot.quickCounterFood
    val incrementCounterAction = if (counterFood != null) {
        actionRunCallback<IncrementQuickCounterAction>(
            actionParametersOf(WidgetActions.PARAM_FOOD_ID to counterFood.id)
        )
    } else {
        actionRunCallback<IncrementQuickCounterAction>()
    }

    val numberFormat = NumberFormat.getIntegerInstance(Locale.ITALIAN)
    val kcalFormatted = numberFormat.format(snapshot.totals.kcalInt)
    val progress = snapshot.targetKcal?.takeIf { it > 0 }?.let { target ->
        (snapshot.totals.kcal / target.toDouble()).toFloat().coerceIn(0f, 1f)
    }

    val isVoiceOverlay = snapshot.voiceStatus !is WidgetVoiceStatus.Idle
    val outerPadH = when {
        isVoiceOverlay -> 14.dp
        !isWide && !isTall -> 12.dp
        else -> 14.dp
    }
    val outerPadV = if (!isWide && !isTall && !isVoiceOverlay) 8.dp else 9.dp

    val containerModifier = when (snapshot.voiceStatus) {
        is WidgetVoiceStatus.Recording -> GlanceModifier.background(recordingBg).cornerRadius(24.dp)
        is WidgetVoiceStatus.Processing -> GlanceModifier.background(processingBg).cornerRadius(24.dp)
        is WidgetVoiceStatus.Done -> GlanceModifier.background(doneBg).cornerRadius(24.dp)
        else -> GlanceModifier.background(ImageProvider(R.drawable.widget_card_bg))
    }

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .then(containerModifier)
            .padding(horizontal = outerPadH, vertical = outerPadV)
    ) {
        // Stati live della registrazione in background (nessuna apertura dell'app)
        when (val voice = snapshot.voiceStatus) {
            is WidgetVoiceStatus.Recording -> {
                val recRendered = WidgetDotMatrixRenderer.renderTextExact(
                    context = context,
                    text = "REC",
                    textSizeSp = 18f,
                    textColor = 0xFFE5202E.toInt(),
                    maxWidthDp = (size.width.value - 80f).coerceAtLeast(60f)
                )
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Image(
                            provider = ImageProvider(recRendered.bitmap),
                            contentDescription = "Registrazione in corso",
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(recRendered.widthDp.dp)
                                .height(recRendered.heightDp.dp)
                        )
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = voice.partialText.ifBlank { "Parla ora · Stop per inviare" },
                            maxLines = 1,
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(40.dp)
                            .background(accentRed)
                            .cornerRadius(20.dp)
                            .clickable(stopVoiceAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_stop_widget),
                            contentDescription = "Ferma registrazione",
                            modifier = GlanceModifier.size(18.dp)
                        )
                    }
                }
                return@Box
            }

            is WidgetVoiceStatus.Processing -> {
                val saveRendered = WidgetDotMatrixRenderer.renderTextExact(
                    context = context,
                    text = "SAVING",
                    textSizeSp = 17f,
                    textColor = 0xFF7C8CF8.toInt(),
                    maxWidthDp = (size.width.value - 28f).coerceAtLeast(80f)
                )
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Image(
                            provider = ImageProvider(saveRendered.bitmap),
                            contentDescription = "Salvataggio",
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(saveRendered.widthDp.dp)
                                .height(saveRendered.heightDp.dp)
                        )
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = voice.transcript.ifBlank { "Calcolo macro..." },
                            maxLines = 1,
                            style = TextStyle(
                                color = secondaryText,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
                return@Box
            }

            is WidgetVoiceStatus.Done -> {
                val doneRendered = WidgetDotMatrixRenderer.renderTextExact(
                    context = context,
                    text = "LOGGED",
                    textSizeSp = 16f,
                    textColor = 0xFF4ADE80.toInt(),
                    maxWidthDp = (size.width.value - 80f).coerceAtLeast(68f)
                )
                Row(
                    modifier = GlanceModifier
                        .fillMaxSize()
                        .clickable(openChatAction),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Image(
                            provider = ImageProvider(doneRendered.bitmap),
                            contentDescription = "Registrato",
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(doneRendered.widthDp.dp)
                                .height(doneRendered.heightDp.dp)
                        )
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = "$kcalFormatted kcal · P${snapshot.totals.proteinInt} C${snapshot.totals.carbsInt} G${snapshot.totals.fatInt}",
                            maxLines = 1,
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 10.sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(40.dp)
                            .background(accentRed)
                            .cornerRadius(20.dp)
                            .clickable(startBackgroundVoiceAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_mic_widget),
                            contentDescription = "Registra pasto",
                            modifier = GlanceModifier.size(20.dp)
                        )
                    }
                }
                return@Box
            }

            is WidgetVoiceStatus.Error -> {
                Row(
                    modifier = GlanceModifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .fillMaxHeight()
                            .clickable(openChatAction),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.Start
                    ) {
                        Text(
                            text = voice.message,
                            maxLines = 1,
                            style = TextStyle(
                                color = accentRed,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(GlanceModifier.height(2.dp))
                        Text(
                            text = "$kcalFormatted kcal · tocca mic per riprovare",
                            maxLines = 1,
                            style = TextStyle(
                                color = secondaryText,
                                fontSize = 10.sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.width(8.dp))
                    Box(
                        modifier = GlanceModifier
                            .size(40.dp)
                            .background(accentRed)
                            .cornerRadius(20.dp)
                            .clickable(startBackgroundVoiceAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_mic_widget),
                            contentDescription = "Riprova registrazione",
                            modifier = GlanceModifier.size(20.dp)
                        )
                    }
                }
                return@Box
            }

            WidgetVoiceStatus.Idle -> Unit
        }

        if (!isTall) {
            // Spazio reale disponibile dentro la colonna testo (2x1 più arioso senza box-dentro-box)
            val availableTextWidthDp = if (!isWide) {
                (size.width.value - 74f).coerceAtLeast(72f)
            } else {
                (size.width.value - 160f).coerceAtLeast(94f)
            }
            val kcalHeader = WidgetDotMatrixRenderer.renderValueWithUnit(
                context = context,
                valueText = kcalFormatted,
                unitText = "kcal",
                valueSizeSp = if (!isWide) 20f else 22f,
                unitSizeSp = if (!isWide) 9.5f else 10f,
                valueColor = 0xFFFFFFFF.toInt(),
                unitColor = 0xFF8E8E93.toInt(),
                gapDp = 3.5f,
                maxWidthDp = availableTextWidthDp
            )

            // Layout 2x1 (totali ariosi a sinistra + microfono rosso a destra)
            // e 4x1 (totali + microfono + tasto hardware +1 Frutta)
            Row(
                modifier = GlanceModifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .fillMaxHeight()
                        .clickable(openChatAction),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.Start
                ) {
                    Image(
                        provider = ImageProvider(kcalHeader.bitmap),
                        contentDescription = "$kcalFormatted kcal",
                        contentScale = ContentScale.FillBounds,
                        modifier = GlanceModifier
                            .width(kcalHeader.widthDp.dp)
                            .height(kcalHeader.heightDp.dp)
                    )

                    if (progress != null) {
                        Spacer(GlanceModifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = progress,
                            modifier = GlanceModifier.fillMaxWidth().height(3.dp),
                            color = periwinkle,
                            backgroundColor = trackColor
                        )
                    }

                    Spacer(GlanceModifier.height(if (progress != null) 3.dp else 4.dp))
                    val compactMacros = !isWide && availableTextWidthDp < 96f
                    val macroLine = if (compactMacros) {
                        "P${snapshot.totals.proteinInt} · C${snapshot.totals.carbsInt} · G${snapshot.totals.fatInt}"
                    } else {
                        "P ${snapshot.totals.proteinInt} · C ${snapshot.totals.carbsInt} · G ${snapshot.totals.fatInt}"
                    }
                    val macroSizeSp = when {
                        !isWide && availableTextWidthDp < 84f -> 8.5.sp
                        !isWide -> 9.sp
                        else -> 10.sp
                    }
                    Text(
                        text = macroLine,
                        maxLines = 1,
                        style = TextStyle(
                            color = secondaryText,
                            fontSize = macroSizeSp,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }

                Spacer(GlanceModifier.width(if (!isWide) 7.dp else 8.dp))

                // Cerchio rosso Hevyn't: microfono in background
                val micSize = if (!isWide) 40.dp else 42.dp
                Box(
                    modifier = GlanceModifier
                        .size(micSize)
                        .background(accentRed)
                        .cornerRadius(if (!isWide) 20.dp else 21.dp)
                        .clickable(startBackgroundVoiceAction),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_mic_widget),
                        contentDescription = "Registra pasto",
                        modifier = GlanceModifier.size(20.dp)
                    )
                }

                // 4x1 destra: tasto hardware #262628 con bordo + counter dot-matrix +1 ×N
                if (isWide) {
                    Spacer(GlanceModifier.width(9.dp))
                    Box(
                        modifier = GlanceModifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(dividerColor)
                    ) {}
                    Spacer(GlanceModifier.width(9.dp))

                    val foodLabel = counterFood?.name?.split(" ")?.first() ?: "Frutta"
                    val todayCount = snapshot.quickCounterTodayCount
                    val countHeader = if (todayCount > 0) {
                        WidgetDotMatrixRenderer.renderRatioWithUnit(
                            context = context,
                            valueText = "+1",
                            targetText = "×$todayCount",
                            unitText = "",
                            valueSizeSp = 17f,
                            targetSizeSp = 11.5f,
                            valueColor = 0xFFFFFFFF.toInt(),
                            targetColor = 0xFF7C8CF8.toInt(),
                            gapDp = 4f
                        )
                    } else {
                        WidgetDotMatrixRenderer.renderTextExact(
                            context = context,
                            text = "+1",
                            textSizeSp = 17f,
                            textColor = 0xFFFFFFFF.toInt()
                        )
                    }

                    Column(
                        modifier = GlanceModifier
                            .fillMaxHeight()
                            .background(ImageProvider(R.drawable.widget_dark_pill_bg))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clickable(incrementCounterAction),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            provider = ImageProvider(countHeader.bitmap),
                            contentDescription = "+1 $foodLabel",
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(countHeader.widthDp.dp)
                                .height(countHeader.heightDp.dp)
                        )
                        Spacer(GlanceModifier.height(3.dp))
                        Text(
                            text = foodLabel,
                            maxLines = 1,
                            style = TextStyle(
                                color = secondaryText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        } else {
            // Layout espanso 4x2+ in stile OLED con assorbito e target ENTRAMBI in Doto
            val maxTallW = (size.width.value - 120f).coerceAtLeast(110f)
            val tallKcalHeader = snapshot.targetKcal?.takeIf { it > 0 }?.let { tgt ->
                WidgetDotMatrixRenderer.renderRatioWithUnit(
                    context = context,
                    valueText = kcalFormatted,
                    targetText = "/ ${numberFormat.format(tgt)}",
                    unitText = "kcal",
                    valueSizeSp = 24f,
                    targetSizeSp = 15f,
                    unitSizeSp = 10.5f,
                    valueColor = 0xFFFFFFFF.toInt(),
                    targetColor = 0xFF8E8E93.toInt(),
                    unitColor = 0xFF8E8E93.toInt(),
                    gapDp = 5f,
                    maxWidthDp = maxTallW
                )
            } ?: WidgetDotMatrixRenderer.renderValueWithUnit(
                context = context,
                valueText = kcalFormatted,
                unitText = "kcal",
                valueSizeSp = 24f,
                unitSizeSp = 11f,
                valueColor = 0xFFFFFFFF.toInt(),
                unitColor = 0xFF8E8E93.toInt(),
                gapDp = 5f,
                maxWidthDp = maxTallW
            )
            Column(
                modifier = GlanceModifier.fillMaxSize()
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(openChatAction),
                        horizontalAlignment = Alignment.Start
                    ) {
                        Image(
                            provider = ImageProvider(tallKcalHeader.bitmap),
                            contentDescription = "$kcalFormatted kcal",
                            contentScale = ContentScale.FillBounds,
                            modifier = GlanceModifier
                                .width(tallKcalHeader.widthDp.dp)
                                .height(tallKcalHeader.heightDp.dp)
                        )
                        if (progress != null) {
                            Spacer(GlanceModifier.height(5.dp))
                            LinearProgressIndicator(
                                progress = progress,
                                modifier = GlanceModifier.fillMaxWidth().height(4.dp),
                                color = periwinkle,
                                backgroundColor = trackColor
                            )
                        }
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            text = "P ${snapshot.totals.proteinInt}g · C ${snapshot.totals.carbsInt}g · G ${snapshot.totals.fatInt}g",
                            maxLines = 1,
                            style = TextStyle(
                                color = secondaryText,
                                fontSize = 11.sp
                            )
                        )
                    }

                    Spacer(GlanceModifier.width(8.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(38.dp)
                            .background(pillBg)
                            .cornerRadius(19.dp)
                            .clickable(quickCameraAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_camera_widget),
                            contentDescription = "Etichetta",
                            modifier = GlanceModifier.size(18.dp)
                        )
                    }

                    Spacer(GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .size(42.dp)
                            .background(accentRed)
                            .cornerRadius(21.dp)
                            .clickable(startBackgroundVoiceAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            provider = ImageProvider(R.drawable.ic_mic_widget),
                            contentDescription = "Registra pasto",
                            modifier = GlanceModifier.size(21.dp)
                        )
                    }
                }

                Spacer(GlanceModifier.height(8.dp))

                snapshot.lastMealLabel?.let { last ->
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .background(elevatedBg)
                            .cornerRadius(12.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .clickable(openChatAction)
                    ) {
                        Text(
                            text = "Ultimo: $last",
                            maxLines = 1,
                            style = TextStyle(
                                color = primaryText,
                                fontSize = 11.sp
                            )
                        )
                    }
                    Spacer(GlanceModifier.height(7.dp))
                }

                if (snapshot.topFoods.isNotEmpty()) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        snapshot.topFoods.forEachIndexed { idx, food ->
                            val chipLabel = if (food.unitWeightGrams != null) {
                                "+1 ${food.name.split(" ").first()}"
                            } else {
                                "+100g ${food.name.split(" ").first()}"
                            }
                            Box(
                                modifier = GlanceModifier
                                    .defaultWeight()
                                    .background(ImageProvider(R.drawable.widget_dark_pill_bg))
                                    .padding(horizontal = 6.dp, vertical = 7.dp)
                                    .clickable(
                                        actionRunCallback<QuickAddFoodAction>(
                                            actionParametersOf(WidgetActions.PARAM_FOOD_ID to food.id)
                                        )
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chipLabel,
                                    maxLines = 1,
                                    style = TextStyle(
                                        color = primaryText,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            }
                            if (idx < snapshot.topFoods.lastIndex) {
                                Spacer(GlanceModifier.width(6.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
