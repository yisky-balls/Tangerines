package com.yifeng.tangerines.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Remove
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yifeng.tangerines.data.prefs.WeightGoalMode
import com.yifeng.tangerines.domain.ConsistencyDayDot
import com.yifeng.tangerines.domain.DayEvaluation
import com.yifeng.tangerines.domain.EvaluationTone
import com.yifeng.tangerines.domain.PaceStatus
import com.yifeng.tangerines.domain.ProgressInsightsSummary
import com.yifeng.tangerines.domain.TopFoodStat
import com.yifeng.tangerines.domain.WeightChartPoint
import com.yifeng.tangerines.domain.WeightSummary
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.ui.theme.DotAccent
import com.yifeng.tangerines.ui.theme.DotActionButton
import com.yifeng.tangerines.ui.theme.DotBorderSubtle
import com.yifeng.tangerines.ui.theme.DotButtonStyle
import com.yifeng.tangerines.ui.theme.DotCanvas
import com.yifeng.tangerines.ui.theme.DotDisplayFont
import com.yifeng.tangerines.ui.theme.DotDivider
import com.yifeng.tangerines.ui.theme.DotFilledTextField
import com.yifeng.tangerines.ui.theme.DotHeaderActionPill
import com.yifeng.tangerines.ui.theme.DotMacroDistributionBar
import com.yifeng.tangerines.ui.theme.DotMetricValue
import com.yifeng.tangerines.ui.theme.DotMiniSegment
import com.yifeng.tangerines.ui.theme.DotOutline
import com.yifeng.tangerines.ui.theme.DotPeriwinkle
import com.yifeng.tangerines.ui.theme.DotRatioMetricValue
import com.yifeng.tangerines.ui.theme.DotScreenHeader
import com.yifeng.tangerines.ui.theme.DotSegmentTab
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
import com.yifeng.tangerines.ui.theme.liquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private enum class TopFoodMetric(val label: String) {
    KCAL("Kcal"),
    PROTEIN("Prot"),
    GRAMS("Grammi")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    viewModel: StatsViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var weightSheetDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    var showFullWeightHistorySheet by remember { mutableStateOf(false) }

    val isBulk = uiState.settings.weightGoalMode == WeightGoalMode.BULK
    val statsBackdrop = rememberLayerBackdrop {
        drawRect(DotCanvas)
        drawContent()
    }
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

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
                title = "PROGRESSI",
                subtitle = "Ritmo, TDEE, costanza e trend",
                trailing = {
                    DotHeaderActionPill(
                        label = "Peso",
                        icon = Icons.Rounded.Add,
                        iconTint = DotAccent,
                        onClick = { weightSheetDateIso = DateUtils.todayIso() }
                    )
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .layerBackdrop(statsBackdrop),
                    contentPadding = PaddingValues(
                        start = TangerinesDimens.ScreenHorizontalPadding,
                        end = TangerinesDimens.ScreenHorizontalPadding,
                        top = 58.dp,
                        bottom = TangerinesDimens.FloatingNavBottomClearance + navBarBottom + 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(TangerinesDimens.SectionSpacing)
                ) {
                    // 1. Pie Chart Macro + Valutazione della giornata selezionata (Bulk/Cut-aware)
                    item(key = "day_pie_eval") {
                        DayMacroPieAndEvaluationCard(
                            selectedDayIso = uiState.selectedDayIso,
                            evaluation = uiState.dayEvaluation,
                            onPreviousDay = { viewModel.shiftAnalysisDay(-1) },
                            onNextDay = { viewModel.shiftAnalysisDay(1) }
                        )
                    }

                    // 2. NUOVA Card Ritmo & TDEE adattivo
                    item(key = "pace_tdee") {
                        PaceAndTdeeCard(
                            insights = uiState.progressInsights,
                            rangeLabel = uiState.selectedRange.label,
                            isBulk = isBulk
                        )
                    }

                    // 3. Grafico Peso interattivo (con switch Bulk/Cut e tasto compatto + Peso)
                    item(key = "weight_chart") {
                        WeightChartCard(
                            summary = uiState.weightSummary,
                            points = uiState.filteredWeightPoints,
                            goalMode = uiState.settings.weightGoalMode,
                            onGoalModeChange = viewModel::setWeightGoalMode,
                            onOpenWeightEditor = { dateIso -> weightSheetDateIso = dateIso }
                        )
                    }

                    // 4. Grafico Calorie interattivo + bilancio target + macro split
                    item(key = "calorie_chart") {
                        CalorieChartCard(
                            stats = uiState.calorieStats,
                            targetKcal = uiState.settings.targetKcal,
                            avgDailyTargetDelta = uiState.progressInsights.avgDailyTargetDeltaKcal,
                            isBulk = isBulk,
                            selectedDayIso = uiState.selectedDayIso,
                            onSelectDay = viewModel::selectAnalysisDay
                        )
                    }

                    // 5. NUOVA Card Costanza & Streak (Calendario dot-matrix 28gg tappabile)
                    item(key = "consistency_28") {
                        ConsistencyCalendarCard(
                            insights = uiState.progressInsights,
                            selectedDayIso = uiState.selectedDayIso,
                            onSelectDay = viewModel::selectAnalysisDay
                        )
                    }

                    // 6. NUOVA Card Top Alimenti del periodo
                    if (uiState.progressInsights.topFoodsByKcal.isNotEmpty()) {
                        item(key = "top_foods") {
                            TopFoodsPeriodCard(
                                insights = uiState.progressInsights,
                                rangeLabel = uiState.selectedRange.label
                            )
                        }
                    }

                    // 7. Storico pesate COMPATTO (ultime 3 pesate + bottone Vedi tutte in Bottom Sheet)
                    if (uiState.weightSummary.points.isNotEmpty()) {
                        item(key = "compact_weight_history") {
                            CompactWeightHistoryCard(
                                pointsDesc = uiState.weightSummary.points.asReversed(),
                                isBulk = isBulk,
                                onEditPoint = { pt -> weightSheetDateIso = pt.dateIso },
                                onOpenFullHistory = { showFullWeightHistorySheet = true }
                            )
                        }
                    }
                }

                // Segmented range pill sticky in Apple Dark Liquid Glass
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(
                            horizontal = TangerinesDimens.ScreenHorizontalPadding,
                            vertical = 4.dp
                        )
                        .liquidGlass(
                            shape = CircleShape,
                            backdrop = statsBackdrop
                        )
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StatsRange.entries.forEach { range ->
                        DotSegmentTab(
                            label = range.label,
                            selected = uiState.selectedRange == range,
                            useGlassActiveStyle = true,
                            activeShape = CircleShape,
                            onClick = { viewModel.selectRange(range) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    // Bottom Sheet compatto per registrare o modificare il peso di qualsiasi giorno
    weightSheetDateIso?.let { activeDate ->
        WeightEntryBottomSheet(
            dateIso = activeDate,
            allPoints = uiState.weightSummary.points,
            latestKg = uiState.weightSummary.latestKg,
            onChangeDate = { nextIso -> weightSheetDateIso = nextIso },
            onDismiss = { weightSheetDateIso = null },
            onSave = { kg, note ->
                viewModel.saveWeight(activeDate, kg, note)
                weightSheetDateIso = null
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "Peso salvato (${String.format(Locale.ITALIAN, "%.2f kg", kg)})"
                    )
                }
            },
            onDelete = {
                viewModel.deleteWeight(activeDate)
                weightSheetDateIso = null
                scope.launch {
                    snackbarHostState.showSnackbar("Pesata eliminata.")
                }
            }
        )
    }

    // Bottom Sheet completo per consultare tutto lo storico pesate quando serve
    if (showFullWeightHistorySheet) {
        WeightHistoryBottomSheet(
            pointsDesc = uiState.weightSummary.points.asReversed(),
            isBulk = isBulk,
            onDismiss = { showFullWeightHistorySheet = false },
            onSelectPoint = { pt ->
                showFullWeightHistorySheet = false
                weightSheetDateIso = pt.dateIso
            }
        )
    }
}

@Composable
private fun PaceAndTdeeCard(
    insights: ProgressInsightsSummary,
    rangeLabel: String,
    isBulk: Boolean
) {
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }
    val paceColor = when (insights.paceStatus) {
        PaceStatus.OPTIMAL -> SourceDbGreen
        PaceStatus.FAST -> SourceEstAmber
        PaceStatus.SLOW_OR_FLAT -> DotPeriwinkle
        PaceStatus.WRONG_DIRECTION -> DotAccent
        PaceStatus.INSUFFICIENT_DATA -> DotTextSecondary
    }

    StatsPanel(
        title = "Ritmo & TDEE · $rangeLabel",
        headerTrailing = {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = paceColor.copy(alpha = 0.16f)
            ) {
                Text(
                    text = if (isBulk) "BULK" else "CUT",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = paceColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DotKpiTile(
                value = insights.weeklyWeightRateKg?.let {
                    if (abs(it) < 0.005) "0.00" else String.format(Locale.US, "%+.2f", it)
                } ?: "—",
                unit = "kg/s",
                label = "Ritmo sett.",
                valueColor = paceColor,
                modifier = Modifier.weight(1f)
            )
            DotKpiTile(
                value = insights.estimatedTdeeKcal?.let { numberFmt.format(it) } ?: "—",
                unit = "kcal",
                label = "TDEE stimato",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            DotKpiTile(
                value = insights.avgProteinPerKg?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                unit = "g/kg",
                label = "Proteine",
                valueColor = DotPeriwinkle,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = DotDivider)
        Spacer(Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(paceColor)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = insights.paceLabel,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (insights.minWeightKg != null && insights.maxWeightKg != null) {
                Text(
                    text = "Min ${String.format(Locale.US, "%.1f", insights.minWeightKg)} · Max ${String.format(Locale.US, "%.1f", insights.maxWeightKg)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        val detailNote = buildString {
            insights.avg7DeltaKg?.let { d7 ->
                val s = if (abs(d7) < 0.005) "0.00" else String.format(Locale.US, "%+.2f", d7)
                append("Media 7gg Δ: $s kg")
            }
            if (insights.estimatedTdeeKcal != null) {
                if (isNotEmpty()) append(" · ")
                append("TDEE calcolato su intake e trend 7gg reali")
            } else {
                if (isNotEmpty()) append(" · ")
                append("Servono ≥ 6gg di pesate + calorie per stimare il TDEE")
            }
        }
        Text(
            text = detailNote,
            style = MaterialTheme.typography.labelSmall,
            color = DotTextSecondary
        )
    }
}

@Composable
private fun ConsistencyCalendarCard(
    insights: ProgressInsightsSummary,
    selectedDayIso: String,
    onSelectDay: (String) -> Unit
) {
    StatsPanel(
        title = "Costanza · 28gg",
        headerTrailing = {
            Text(
                text = "Tocca un giorno",
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DotKpiTile(
                value = "${insights.currentStreakDays}",
                unit = "gg",
                label = "Streak attivo",
                valueColor = if (insights.currentStreakDays >= 3) SourceDbGreen else DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            DotRatioKpiTile(
                value = "${insights.daysOnTargetInPeriod}",
                target = "${insights.periodDaysCount}",
                label = "Giorni centrati",
                valueColor = DotPeriwinkle,
                modifier = Modifier.weight(1f)
            )
            DotRatioKpiTile(
                value = "${insights.daysTrackedLast28}",
                target = "28",
                label = "Tracciati",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Intestazioni giorno settimana calcolate dinamicamente sulle 7 colonne reali
        val rows = insights.consistencyGrid28.chunked(7)
        if (rows.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rows.first().forEach { dot ->
                    Text(
                        text = weekdayInitial(dot.dateIso),
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = DotTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        // Griglia dot-matrix 4 righe × 7 colonne
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    week.forEach { dot ->
                        ConsistencyDotCell(
                            dot = dot,
                            isSelected = dot.dateIso == selectedDayIso,
                            onClick = { onSelectDay(dot.dateIso) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LegendDot(color = SourceDbGreen, text = "Ottima")
            LegendDot(color = DotPeriwinkle, text = "Buona")
            LegendDot(color = SourceEstAmber, text = "Discreta")
            LegendDot(color = DotAccent, text = "Allerta")
        }
    }
}

@Composable
private fun ConsistencyDotCell(
    dot: ConsistencyDayDot,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor = when (dot.tone) {
        EvaluationTone.EXCELLENT -> SourceDbGreen
        EvaluationTone.GOOD -> DotPeriwinkle
        EvaluationTone.FAIR -> SourceEstAmber
        EvaluationTone.ALERT -> DotAccent
        EvaluationTone.EMPTY -> DotSurfaceInteractive
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isSelected) DotSurfaceInteractive else Color.Transparent)
            .then(
                if (isSelected) Modifier.border(1.dp, DotTextPrimary.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "${dot.dayOfMonth}",
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.5.sp,
            color = if (dot.tone == EvaluationTone.EMPTY) DotTextSecondary.copy(alpha = 0.55f) else DotTextSecondary
        )
    }
}

@Composable
private fun TopFoodsPeriodCard(
    insights: ProgressInsightsSummary,
    rangeLabel: String
) {
    var metric by rememberSaveable { mutableStateOf(TopFoodMetric.KCAL) }
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }

    val list = when (metric) {
        TopFoodMetric.KCAL -> insights.topFoodsByKcal
        TopFoodMetric.PROTEIN -> insights.topFoodsByProtein
        TopFoodMetric.GRAMS -> insights.topFoodsByGrams
    }

    StatsPanel(
        title = "Top Alimenti · $rangeLabel",
        headerTrailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(DotSurfaceElevated)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TopFoodMetric.entries.forEach { m ->
                    val sel = m == metric
                    Text(
                        text = m.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        color = if (sel) DotTextPrimary else DotTextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (sel) DotSurfaceInteractive else Color.Transparent)
                            .clickable { metric = m }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            list.forEach { food ->
                TopFoodRow(
                    food = food,
                    metric = metric,
                    numberFmt = numberFmt
                )
            }
        }
    }
}

@Composable
private fun TopFoodRow(
    food: TopFoodStat,
    metric: TopFoodMetric,
    numberFmt: NumberFormat
) {
    val barColor = when (metric) {
        TopFoodMetric.KCAL -> DotAccent
        TopFoodMetric.PROTEIN -> DotPeriwinkle
        TopFoodMetric.GRAMS -> SourceDbGreen
    }
    val valueText = when (metric) {
        TopFoodMetric.KCAL -> "${numberFmt.format(food.totalKcal.roundToInt())} kcal"
        TopFoodMetric.PROTEIN -> "${food.totalProtein.roundToInt()}g P"
        TopFoodMetric.GRAMS -> if (food.totalGrams >= 1000.0) {
            String.format(Locale.ITALIAN, "%.1f kg", food.totalGrams / 1000.0)
        } else {
            "${food.totalGrams.roundToInt()}g"
        }
    }
    val pct = (food.sharePct * 100f).roundToInt()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = food.foodName,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "×${food.occurrences}",
                    style = MaterialTheme.typography.labelSmall,
                    color = DotTextSecondary
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "$valueText · $pct%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = DotTextPrimary
            )
        }
        Spacer(Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { food.sharePct.coerceIn(0.03f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
            color = barColor,
            trackColor = DotSurfaceInteractive,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun CompactWeightHistoryCard(
    pointsDesc: List<WeightChartPoint>,
    isBulk: Boolean,
    onEditPoint: (WeightChartPoint) -> Unit,
    onOpenFullHistory: () -> Unit
) {
    val preview = pointsDesc.take(3)
    StatsPanel(
        title = "Ultime pesate",
        headerTrailing = {
            if (pointsDesc.size > 3) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DotSurfaceInteractive,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onOpenFullHistory)
                ) {
                    Text(
                        text = "Vedi tutte (${pointsDesc.size})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DotPeriwinkle,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    ) {
        preview.forEachIndexed { idx, point ->
            WeightHistoryInlineRow(
                point = point,
                isBulk = isBulk,
                onClick = { onEditPoint(point) }
            )
            if (idx < preview.lastIndex) {
                HorizontalDivider(color = DotDivider, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun WeightHistoryInlineRow(
    point: WeightChartPoint,
    isBulk: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = DateUtils.formatDateLabel(point.dateIso) + " · " + shortDate(point.dateIso),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = DotTextPrimary
            )
            Text(
                text = "Media 7gg: ${String.format(Locale.ITALIAN, "%.2f kg", point.sevenDayAvgKg)}",
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
        }
        point.deltaPrevKg?.let { d ->
            val txt = if (abs(d) < 0.005) "0.00" else String.format(Locale.US, "%+.2f", d)
            Text(
                text = txt,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = weightDeltaColor(d, isBulk),
                modifier = Modifier.padding(end = 12.dp)
            )
        }
        DotMetricValue(
            value = String.format(Locale.US, "%.2f", point.weightKg),
            unit = "kg",
            valueSize = 18.sp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightHistoryBottomSheet(
    pointsDesc: List<WeightChartPoint>,
    isBulk: Boolean,
    onDismiss: () -> Unit,
    onSelectPoint: (WeightChartPoint) -> Unit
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
                .padding(horizontal = 18.dp)
        ) {
            DotSheetHeader(
                title = "STORICO PESATE · ${pointsDesc.size}",
                subtitle = "Tocca una pesata per modificarla o eliminarla",
                onClose = onDismiss
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 20.dp)
            ) {
                items(pointsDesc, key = { "sheet-w-${it.dateIso}" }) { pt ->
                    WeightHistoryInlineRow(
                        point = pt,
                        isBulk = isBulk,
                        onClick = { onSelectPoint(pt) }
                    )
                    HorizontalDivider(color = DotDivider)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightEntryBottomSheet(
    dateIso: String,
    allPoints: List<WeightChartPoint>,
    latestKg: Double?,
    onChangeDate: (String) -> Unit,
    onDismiss: () -> Unit,
    onSave: (Double, String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val existing = remember(dateIso, allPoints) { allPoints.firstOrNull { it.dateIso == dateIso } }
    val isToday = DateUtils.isToday(dateIso)

    var kgText by remember(dateIso, existing?.weightKg) {
        val initial = existing?.weightKg ?: latestKg
        mutableStateOf(initial?.let { String.format(Locale.US, "%.2f", it) }.orEmpty())
    }
    var noteText by remember(dateIso, existing?.note) {
        mutableStateOf(existing?.note.orEmpty())
    }
    val parsedKg = kgText.replace(',', '.').toDoubleOrNull()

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
                .padding(horizontal = 18.dp, vertical = 4.dp)
        ) {
            DotSheetHeader(
                title = if (existing != null) "MODIFICA PESO" else "REGISTRA PESO",
                subtitle = "${DateUtils.formatDateLabel(dateIso)} · ${shortDate(dateIso)}",
                onClose = onDismiss,
                trailingExtra = {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(11.dp))
                            .background(DotSurfaceElevated)
                            .padding(horizontal = 2.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onChangeDate(DateUtils.shiftDate(dateIso, -1)) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Giorno prima",
                                tint = DotTextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = {
                                val next = DateUtils.shiftDate(dateIso, 1)
                                if (next <= DateUtils.todayIso()) onChangeDate(next)
                            },
                            enabled = !isToday,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Giorno dopo",
                                tint = if (!isToday) DotTextPrimary else DotOutline,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(DotSurfaceInteractive)
                        .border(1.dp, DotOutline, RoundedCornerShape(16.dp))
                        .clickable {
                            val base = parsedKg ?: latestKg ?: 65.0
                            kgText = String.format(Locale.US, "%.2f", (base - 0.1).coerceIn(20.0, 300.0))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "-0.1 kg", tint = DotTextPrimary, modifier = Modifier.size(22.dp))
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .border(1.dp, DotOutline, RoundedCornerShape(18.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        BasicTextField(
                            value = kgText,
                            onValueChange = { kgText = it },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            cursorBrush = SolidColor(DotAccent),
                            textStyle = TextStyle(
                                fontFamily = DotDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                color = DotTextPrimary,
                                textAlign = TextAlign.Center
                            ),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (kgText.isEmpty()) {
                                        Text(
                                            text = "64.00",
                                            fontFamily = DotDisplayFont,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 26.sp,
                                            color = DotTextSecondary.copy(alpha = 0.45f)
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "kg",
                            style = MaterialTheme.typography.labelMedium,
                            color = DotTextSecondary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(DotSurfaceInteractive)
                        .border(1.dp, DotOutline, RoundedCornerShape(16.dp))
                        .clickable {
                            val base = parsedKg ?: latestKg ?: 65.0
                            kgText = String.format(Locale.US, "%.2f", (base + 0.1).coerceIn(20.0, 300.0))
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "+0.1 kg", tint = DotTextPrimary, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            DotFilledTextField(
                label = "NOTA (OPZIONALE)",
                value = noteText,
                onValueChange = { noteText = it },
                placeholder = "es. Mattina, a digiuno"
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing != null) {
                    DotActionButton(
                        label = "Elimina",
                        icon = Icons.Rounded.DeleteOutline,
                        style = DotButtonStyle.DESTRUCTIVE,
                        onClick = onDelete,
                        modifier = Modifier.weight(0.95f)
                    )
                }
                DotActionButton(
                    label = "Salva peso",
                    icon = Icons.Rounded.Check,
                    style = DotButtonStyle.PRIMARY,
                    enabled = parsedKg != null && parsedKg in 20.0..300.0,
                    onClick = { parsedKg?.let { onSave(it, noteText) } },
                    modifier = Modifier.weight(1.45f)
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Suggerimento: puoi anche scrivere \"64,4 peso\" o dettarlo dal widget.",
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DayMacroPieAndEvaluationCard(
    selectedDayIso: String,
    evaluation: DayEvaluation,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit
) {
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }
    val isToday = DateUtils.isToday(selectedDayIso)
    val toneColor = when (evaluation.tone) {
        EvaluationTone.EXCELLENT -> SourceDbGreen
        EvaluationTone.GOOD -> DotPeriwinkle
        EvaluationTone.FAIR -> SourceEstAmber
        EvaluationTone.ALERT -> DotAccent
        EvaluationTone.EMPTY -> DotTextSecondary
    }

    StatsPanel(
        title = "Analisi Giornata",
        headerTrailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(DotSurfaceElevated)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPreviousDay, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Giorno prima",
                        tint = DotTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(toneColor)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "${DateUtils.formatDateLabel(selectedDayIso)} · ${shortDate(selectedDayIso)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = DotTextPrimary
                )
                IconButton(onClick = onNextDay, enabled = !isToday, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Giorno dopo",
                        tint = if (!isToday) DotTextPrimary else DotOutline,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    ) {

        if (evaluation.tone == EvaluationTone.EMPTY) {
            EmptyChartPlaceholder("Nessun pasto registrato in questa giornata. Tocca una barra Calorie o un pallino in Costanza.")
        } else {
            val dist = evaluation.distribution

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(134.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 18.dp.toPx()
                        val inset = strokeWidth / 2f + 2.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = DotSurfaceInteractive,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        val slices = listOf(
                            dist.proteinPct to DotPeriwinkle,
                            dist.carbsPct to DotTextPrimary,
                            dist.fatPct to FatAccent
                        ).filter { it.first > 0.005f }

                        val gapDeg = if (slices.size > 1) 4f else 0f
                        var startAngle = -90f
                        slices.forEach { (pct, color) ->
                            val sweep = (pct * 360f - gapDeg).coerceAtLeast(2f)
                            drawArc(
                                color = color,
                                startAngle = startAngle + gapDeg / 2f,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            startAngle += pct * 360f
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = numberFmt.format(evaluation.totalKcal.roundToInt()),
                            fontFamily = DotDisplayFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = DotTextPrimary
                        )
                        Text(
                            text = "kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary
                        )
                    }
                }

                Spacer(Modifier.width(16.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MacroPieLegendRow(
                        label = "Proteine",
                        grams = dist.proteinGrams,
                        pct = (dist.proteinPct * 100f).roundToInt(),
                        kcal = dist.proteinKcal.roundToInt(),
                        color = DotPeriwinkle
                    )
                    MacroPieLegendRow(
                        label = "Carboidrati",
                        grams = dist.carbsGrams,
                        pct = (dist.carbsPct * 100f).roundToInt(),
                        kcal = dist.carbsKcal.roundToInt(),
                        color = DotTextPrimary
                    )
                    MacroPieLegendRow(
                        label = "Grassi",
                        grams = dist.fatGrams,
                        pct = (dist.fatPct * 100f).roundToInt(),
                        kcal = dist.fatKcal.roundToInt(),
                        color = FatAccent
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = DotDivider)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = toneColor.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = evaluation.grade,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = toneColor,
                                letterSpacing = 0.6.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${evaluation.itemCount} voci",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = evaluation.headline,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DotTextPrimary
                    )
                }

                DotRatioMetricValue(
                    value = "${evaluation.score}",
                    target = "100",
                    valueSize = 26.sp,
                    targetSize = 15.sp,
                    valueColor = toneColor,
                    targetColor = DotTextSecondary,
                    gap = 3.dp
                )
            }

            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                evaluation.insights.forEach { insight ->
                    val dotColor = when (insight.tone) {
                        EvaluationTone.EXCELLENT -> SourceDbGreen
                        EvaluationTone.GOOD -> DotPeriwinkle
                        EvaluationTone.FAIR -> SourceEstAmber
                        EvaluationTone.ALERT -> DotAccent
                        EvaluationTone.EMPTY -> DotTextSecondary
                    }
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = insight.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MacroPieLegendRow(
    label: String,
    grams: Double,
    pct: Int,
    kcal: Int,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = DotTextPrimary,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$kcal kcal",
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${grams.roundToInt()}g",
                fontFamily = DotDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = DotTextPrimary
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelSmall,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun WeightChartCard(
    summary: WeightSummary,
    points: List<WeightChartPoint>,
    goalMode: WeightGoalMode,
    onGoalModeChange: (WeightGoalMode) -> Unit,
    onOpenWeightEditor: (String) -> Unit
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val selectedPoint = selectedIndex?.let { points.getOrNull(it) }
    val isBulk = goalMode == WeightGoalMode.BULK

    StatsPanel(
        title = "Peso",
        headerTrailing = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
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
                            selected = mode == goalMode,
                            dotColor = if (mode == WeightGoalMode.BULK) SourceDbGreen else DotAccent,
                            onClick = { onGoalModeChange(mode) }
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(DotSurfaceInteractive)
                        .border(1.dp, DotOutline, RoundedCornerShape(9.dp))
                        .clickable { onOpenWeightEditor(selectedPoint?.dateIso ?: DateUtils.todayIso()) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Aggiungi o modifica peso",
                        tint = DotTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DotKpiTile(
                value = summary.latestKg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                unit = "kg",
                label = "Attuale",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            DotKpiTile(
                value = summary.sevenDayAvgKg?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                unit = "kg",
                label = "Media 7gg",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            val delta = if (points.size >= 2) points.last().weightKg - points.first().weightKg else summary.deltaFromStartKg
            val deltaText = delta?.let {
                if (abs(it) < 0.005) "0.00" else String.format(Locale.US, "%+.2f", it)
            } ?: "—"
            DotKpiTile(
                value = deltaText,
                unit = "kg",
                label = "Variazione",
                valueColor = weightDeltaColor(delta, isBulk),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        if (points.size < 2) {
            EmptyChartPlaceholder("Registra almeno 2 pesate nel periodo per vedere il grafico.")
        } else {
            if (selectedPoint != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .clickable { onOpenWeightEditor(selectedPoint.dateIso) }
                ) {
                    Text(
                        text = "${shortDate(selectedPoint.dateIso)} · ${String.format(Locale.ITALIAN, "%.2f", selectedPoint.weightKg)} kg (media ${String.format(Locale.ITALIAN, "%.2f", selectedPoint.sevenDayAvgKg)}) · Tocca per modificare",
                        color = DotTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            val minValRaw = points.minOf { minOf(it.weightKg, it.sevenDayAvgKg) }
            val maxValRaw = points.maxOf { maxOf(it.weightKg, it.sevenDayAvgKg) }
            val spread = (maxValRaw - minValRaw).coerceAtLeast(1.0)
            val yMin = floor((minValRaw - spread * 0.15) * 2.0) / 2.0
            val yMax = ceil((maxValRaw + spread * 0.15) * 2.0) / 2.0
            val yRange = (yMax - yMin).coerceAtLeast(1.0)
            val yMid = (yMin + yMax) / 2.0

            val epochDays = remember(points) {
                points.map { LocalDate.parse(it.dateIso, DateTimeFormatter.ISO_LOCAL_DATE).toEpochDay() }
            }
            val minDay = epochDays.first()
            val maxDay = epochDays.last()
            val daySpan = (maxDay - minDay).coerceAtLeast(1L)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(TangerinesDimens.ChartYAxisWidth)
                        .height(176.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(String.format(Locale.US, "%.1f", yMax), color = DotTextSecondary, fontSize = 10.5.sp)
                    Text(String.format(Locale.US, "%.1f", yMid), color = DotTextSecondary, fontSize = 10.5.sp)
                    Text(String.format(Locale.US, "%.1f", yMin), color = DotTextSecondary, fontSize = 10.5.sp)
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(176.dp)
                        .pointerInput(points) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val idx = nearestEpochIndex(epochDays, minDay, daySpan, offset.x, size.width.toFloat())
                                    selectedIndex = if (selectedIndex == idx) null else idx
                                    tryAwaitRelease()
                                }
                            )
                        }
                        .pointerInput(points) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    selectedIndex = nearestEpochIndex(epochDays, minDay, daySpan, change.position.x, size.width.toFloat())
                                }
                            )
                        }
                ) {
                    val padTop = 10.dp.toPx()
                    val padBottom = 10.dp.toPx()
                    val padH = 8.dp.toPx()
                    val chartW = (size.width - padH * 2f).coerceAtLeast(1f)
                    val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)

                    fun xForDay(day: Long): Float =
                        padH + ((day - minDay).toFloat() / daySpan.toFloat()) * chartW

                    fun yForWeight(w: Double): Float {
                        val ratio = ((w - yMin) / yRange).toFloat().coerceIn(0f, 1f)
                        return padTop + chartH * (1f - ratio)
                    }

                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = padTop + chartH * frac
                        drawLine(
                            color = DotOutline.copy(alpha = 0.7f),
                            start = Offset(padH, y),
                            end = Offset(size.width - padH, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        Offset(xForDay(epochDays[idx]), yForWeight(pt.weightKg))
                    }

                    val fillPath = Path().apply {
                        moveTo(coords.first().x, padTop + chartH)
                        coords.forEach { lineTo(it.x, it.y) }
                        lineTo(coords.last().x, padTop + chartH)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(DotAccent.copy(alpha = 0.28f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + chartH
                        )
                    )

                    val linePath = Path().apply {
                        coords.forEachIndexed { i, pt ->
                            if (i == 0) moveTo(pt.x, pt.y) else lineTo(pt.x, pt.y)
                        }
                    }
                    drawPath(
                        path = linePath,
                        color = DotAccent,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val avgPath = Path().apply {
                        points.forEachIndexed { i, pt ->
                            val x = xForDay(epochDays[i])
                            val y = yForWeight(pt.sevenDayAvgKg)
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                    }
                    drawPath(
                        path = avgPath,
                        color = DotTextPrimary.copy(alpha = 0.68f),
                        style = Stroke(
                            width = 1.6.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        )
                    )

                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == selectedIndex
                        if (isSelected) {
                            drawLine(
                                color = DotTextSecondary.copy(alpha = 0.45f),
                                start = Offset(pt.x, padTop),
                                end = Offset(pt.x, padTop + chartH),
                                strokeWidth = 1.dp.toPx()
                            )
                            drawCircle(color = DotAccent.copy(alpha = 0.3f), radius = 9.dp.toPx(), center = pt)
                            drawCircle(color = DotTextPrimary, radius = 4.5.dp.toPx(), center = pt)
                        } else if (coords.size <= 35 || idx == coords.lastIndex) {
                            drawCircle(
                                color = DotAccent,
                                radius = if (idx == coords.lastIndex) 4.dp.toPx() else 2.5.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TangerinesDimens.ChartYAxisWidth),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(shortDate(points.first().dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
                if (points.size >= 3) {
                    Text(shortDate(points[points.size / 2].dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
                }
                Text(shortDate(points.last().dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                LegendDot(color = DotAccent, text = "Pesate")
                LegendDot(color = DotTextPrimary.copy(alpha = 0.68f), text = "Media 7gg · tocca per ispezionare")
            }
        }
    }
}

@Composable
private fun CalorieChartCard(
    stats: CaloriePeriodStats,
    targetKcal: Int?,
    avgDailyTargetDelta: Int?,
    isBulk: Boolean,
    selectedDayIso: String,
    onSelectDay: (String) -> Unit
) {
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.ITALIAN) }
    val selectedIndex = remember(stats.points, selectedDayIso) {
        stats.points.indexOfFirst { it.dateIso == selectedDayIso }.takeIf { it >= 0 }
    }
    val selectedPoint = selectedIndex?.let { stats.points.getOrNull(it) }

    StatsPanel(
        title = "Calorie",
        headerTrailing = {
            avgDailyTargetDelta?.let { delta ->
                val sign = if (delta >= 0) "+$delta" else "$delta"
                val color = when {
                    isBulk && delta in -100..300 -> SourceDbGreen
                    isBulk && delta < -100 -> DotAccent
                    !isBulk && delta <= 80 -> SourceDbGreen
                    else -> SourceEstAmber
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = color.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$sign kcal/g",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = color,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DotKpiTile(
                value = if (stats.daysCount > 0) numberFmt.format(stats.avgKcal.roundToInt()) else "—",
                unit = "kcal",
                label = "Media/giorno",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
            DotKpiTile(
                value = if (stats.daysCount > 0) "${stats.avgProtein.roundToInt()}" else "—",
                unit = "g",
                label = "Media Prot",
                valueColor = DotPeriwinkle,
                modifier = Modifier.weight(1f)
            )
            DotKpiTile(
                value = stats.daysCount.toString(),
                unit = "gg",
                label = "Tracciati",
                valueColor = DotTextPrimary,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(14.dp))

        if (stats.points.isEmpty()) {
            EmptyChartPlaceholder("Nessun pasto registrato in questo periodo.")
        } else {
            val points = stats.points
            if (selectedPoint != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        text = "${shortDate(selectedPoint.dateIso)} · ${numberFmt.format(selectedPoint.kcal.roundToInt())} kcal · P ${selectedPoint.protein.roundToInt()}g · C ${selectedPoint.carbs.roundToInt()}g · G ${selectedPoint.fat.roundToInt()}g",
                        color = DotTextPrimary,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            val maxBar = maxOf(
                points.maxOf { it.kcal },
                targetKcal?.toDouble() ?: 0.0,
                500.0
            )
            val yMax = ((ceil(maxBar / 250.0)) * 250.0).coerceAtLeast(500.0)
            val yMid = yMax / 2.0

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .width(TangerinesDimens.ChartYAxisWidth)
                        .height(168.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(numberFmt.format(yMax.roundToInt()), color = DotTextSecondary, fontSize = 10.sp, maxLines = 1)
                    Text(numberFmt.format(yMid.roundToInt()), color = DotTextSecondary, fontSize = 10.sp, maxLines = 1)
                    Text("0", color = DotTextSecondary, fontSize = 10.sp, maxLines = 1)
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(168.dp)
                        .pointerInput(points) {
                            detectTapGestures(
                                onPress = { offset ->
                                    val idx = ((offset.x / size.width.toFloat()) * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    onSelectDay(points[idx].dateIso)
                                    tryAwaitRelease()
                                }
                            )
                        }
                        .pointerInput(points) {
                            detectHorizontalDragGestures(
                                onHorizontalDrag = { change, _ ->
                                    val idx = ((change.position.x / size.width.toFloat()) * points.size)
                                        .toInt()
                                        .coerceIn(0, points.lastIndex)
                                    onSelectDay(points[idx].dateIso)
                                }
                            )
                        }
                ) {
                    val w = size.width
                    val h = size.height
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)

                    listOf(0f, 0.5f, 1f).forEach { frac ->
                        val y = h * frac
                        drawLine(
                            color = DotOutline.copy(alpha = 0.7f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = dash
                        )
                    }

                    val slotW = w / points.size.toFloat()
                    val barW = (slotW * 0.58f).coerceIn(6.dp.toPx(), 28.dp.toPx())

                    points.forEachIndexed { idx, day ->
                        val barH = ((day.kcal / yMax).toFloat() * h).coerceIn(3f, h)
                        val left = idx * slotW + (slotW - barW) / 2f
                        val top = h - barH
                        val isSel = idx == selectedIndex
                        val barColor = when {
                            isSel -> DotAccent
                            targetKcal != null && !isBulk && day.kcal > targetKcal * 1.12 -> DotAccent.copy(alpha = 0.85f)
                            targetKcal != null && isBulk && day.kcal < targetKcal * 0.86 -> SourceEstAmber.copy(alpha = 0.85f)
                            else -> DotPeriwinkle
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, top),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }

                    val avgY = (h - ((stats.avgKcal / yMax).toFloat() * h)).coerceIn(2f, h - 2f)
                    drawLine(
                        color = DotTextPrimary.copy(alpha = 0.65f),
                        start = Offset(0f, avgY),
                        end = Offset(w, avgY),
                        strokeWidth = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )

                    targetKcal?.takeIf { it > 0 }?.let { tgt ->
                        val tgtY = (h - ((tgt / yMax).toFloat() * h)).coerceIn(2f, h - 2f)
                        drawLine(
                            color = SourceDbGreen,
                            start = Offset(0f, tgtY),
                            end = Offset(w, tgtY),
                            strokeWidth = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = TangerinesDimens.ChartYAxisWidth),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(shortDate(points.first().dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
                if (points.size >= 3) {
                    Text(shortDate(points[points.size / 2].dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
                }
                Text(shortDate(points.last().dateIso), color = DotTextSecondary, fontSize = 10.5.sp)
            }

            val pCal = stats.avgProtein * 4.0
            val cCal = stats.avgCarbs * 4.0
            val fCal = stats.avgFat * 9.0
            val sumMacroCal = (pCal + cCal + fCal).coerceAtLeast(1.0)
            Spacer(Modifier.height(14.dp))
            DotMacroDistributionBar(
                proteinGrams = stats.avgProtein,
                carbsGrams = stats.avgCarbs,
                fatGrams = stats.avgFat,
                height = 5.dp
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("P ${stats.avgProtein.roundToInt()}g · ${((pCal / sumMacroCal) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = DotPeriwinkle)
                Text("C ${stats.avgCarbs.roundToInt()}g · ${((cCal / sumMacroCal) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = DotTextPrimary)
                Text("G ${stats.avgFat.roundToInt()}g · ${((fCal / sumMacroCal) * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall, color = FatAccent)
            }
        }
    }
}

@Composable
private fun StatsPanel(
    title: String,
    headerTrailing: (@Composable () -> Unit)? = null,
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
                headerTrailing?.invoke()
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

private fun weightDeltaColor(delta: Double?, isBulk: Boolean): Color {
    if (delta == null || abs(delta) < 0.005) return DotTextSecondary
    val positive = if (isBulk) delta > 0.0 else delta < 0.0
    return if (positive) SourceDbGreen else DotAccent
}

@Composable
private fun DotKpiTile(
    value: String,
    unit: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DotSurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        DotMetricValue(
            value = value,
            unit = unit,
            valueSize = 17.sp,
            valueColor = valueColor,
            unitColor = DotTextSecondary,
            gap = 3.dp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = DotTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DotRatioKpiTile(
    value: String,
    target: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(DotSurfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        DotRatioMetricValue(
            value = value,
            target = target,
            valueSize = 17.sp,
            targetSize = 12.sp,
            valueColor = valueColor,
            targetColor = DotTextSecondary,
            gap = 2.dp
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = DotTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun weekdayInitial(dateIso: String): String {
    val dow = runCatching {
        LocalDate.parse(dateIso, DateTimeFormatter.ISO_LOCAL_DATE).dayOfWeek
    }.getOrNull() ?: return ""
    return when (dow) {
        DayOfWeek.MONDAY -> "L"
        DayOfWeek.TUESDAY -> "M"
        DayOfWeek.WEDNESDAY -> "M"
        DayOfWeek.THURSDAY -> "G"
        DayOfWeek.FRIDAY -> "V"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "D"
    }
}

@Composable
private fun LegendDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = DotTextSecondary
        )
    }
}

@Composable
private fun EmptyChartPlaceholder(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(DotSurfaceInteractive)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = DotTextSecondary
        )
    }
}

private fun nearestEpochIndex(
    epochDays: List<Long>,
    minDay: Long,
    daySpan: Long,
    touchX: Float,
    widthPx: Float
): Int {
    if (epochDays.size <= 1 || widthPx <= 0f) return 0
    val frac = (touchX / widthPx).coerceIn(0f, 1f).toDouble()
    val targetDay = minDay + frac * daySpan
    var bestIdx = 0
    var bestDist = Double.MAX_VALUE
    epochDays.forEachIndexed { idx, d ->
        val dist = abs(d - targetDay)
        if (dist < bestDist) {
            bestDist = dist
            bestIdx = idx
        }
    }
    return bestIdx
}

private val shortDateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.ITALIAN)

private fun shortDate(dateIso: String): String {
    return runCatching {
        LocalDate.parse(dateIso, DateTimeFormatter.ISO_LOCAL_DATE).format(shortDateFmt)
    }.getOrDefault(dateIso)
}
