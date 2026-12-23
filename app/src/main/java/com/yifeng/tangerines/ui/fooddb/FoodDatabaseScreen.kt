package com.yifeng.tangerines.ui.fooddb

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.data.local.HabitMemoryEntity
import com.yifeng.tangerines.data.remote.HabitReportUi
import com.yifeng.tangerines.data.remote.LlmHabitImprovement
import com.yifeng.tangerines.data.remote.LlmMacroInsight
import com.yifeng.tangerines.data.remote.LlmMicronutrientSignal
import com.yifeng.tangerines.data.remote.LlmSecondaryInsight
import com.yifeng.tangerines.domain.HabitPeriod
import com.yifeng.tangerines.domain.LocalHabitMetrics
import com.yifeng.tangerines.domain.MealTimingBucket
import com.yifeng.tangerines.domain.HabitTopFoodStat
import com.yifeng.tangerines.domain.TopFoodsSort
import com.yifeng.tangerines.domain.model.DateUtils
import com.yifeng.tangerines.ui.theme.DotAccent
import com.yifeng.tangerines.ui.theme.DotActionButton
import com.yifeng.tangerines.ui.theme.DotButtonStyle
import com.yifeng.tangerines.ui.theme.DotCanvas
import com.yifeng.tangerines.ui.theme.DotDisplayFont
import com.yifeng.tangerines.ui.theme.DotDivider
import com.yifeng.tangerines.ui.theme.DotFilledTextField
import com.yifeng.tangerines.ui.theme.DotHeaderActionPill
import com.yifeng.tangerines.ui.theme.DotHeaderIconPill
import com.yifeng.tangerines.ui.theme.DotMacroBadge
import com.yifeng.tangerines.ui.theme.DotMacroDistributionBar
import com.yifeng.tangerines.ui.theme.DotMetricTileInput
import com.yifeng.tangerines.ui.theme.DotMetricValue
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
import com.yifeng.tangerines.ui.theme.SourceEstAmber
import com.yifeng.tangerines.ui.theme.TangerinesDimens
import com.yifeng.tangerines.ui.theme.liquidGlass
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private enum class HabitsPageSection {
    HABITS,
    DATABASE
}

private enum class FoodFilterMode(val label: String) {
    MOST_USED("Più usati"),
    ALL("Tutti"),
    WITH_UNIT("Con porzione"),
    HIGH_PROTEIN("Alte prot.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodDatabaseScreen(
    viewModel: FoodDatabaseViewModel
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeSection by rememberSaveable { mutableStateOf(HabitsPageSection.HABITS) }
    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var filterMode by rememberSaveable { mutableStateOf(FoodFilterMode.MOST_USED) }
    var memoryExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedNutrient by rememberSaveable { mutableStateOf<String?>(null) }

    // Controllo silenzioso all'apertura: se sono passate >24h dall'ultimo report, aggiorna automaticamente
    LaunchedEffect(Unit) {
        viewModel.refreshIfStale()
    }

    val displayedFoods = remember(uiState.foods, filterMode) {
        when (filterMode) {
            FoodFilterMode.MOST_USED -> uiState.foods.sortedWith(
                compareByDescending<FoodItemEntity> { it.usageCount }.thenBy { it.name.lowercase() }
            )
            FoodFilterMode.ALL -> uiState.foods.sortedBy { it.name.lowercase() }
            FoodFilterMode.WITH_UNIT -> uiState.foods
                .filter { it.unitWeightGrams != null && it.unitWeightGrams > 0.0 }
                .sortedByDescending { it.usageCount }
            FoodFilterMode.HIGH_PROTEIN -> uiState.foods
                .filter { it.proteinPer100g >= 15.0 }
                .sortedByDescending { it.proteinPer100g }
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (content.isNullOrBlank()) {
                    snackbarHostState.showSnackbar("File CSV vuoto o illeggibile.")
                } else {
                    viewModel.importCsv(content) { count ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (count > 0) "Importati $count alimenti nel FoodDatabase!"
                                else "Nessun alimento valido trovato nel CSV."
                            )
                        }
                    }
                }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val csv = viewModel.exportCsv()
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                        true
                    }.getOrDefault(false)
                }
                snackbarHostState.showSnackbar(
                    if (ok) "FoodDatabase esportato in CSV!" else "Errore durante l'esportazione CSV."
                )
            }
        }
    }

    val foodBackdrop = rememberLayerBackdrop {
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
            if (activeSection == HabitsPageSection.HABITS) {
                val reportSubtitle = uiState.activeReport?.let { rep ->
                    "Report 24h · ${formatRelativeAge(rep.generatedAt)} · auto 22:30"
                } ?: "Analisi abitudini ogni sera · 22:30"

                DotScreenHeader(
                    title = "ABITUDINI",
                    subtitle = reportSubtitle,
                    trailing = {
                        DotHeaderActionPill(
                            label = if (uiState.isAnalyzing) "Analisi..." else "Aggiorna",
                            icon = Icons.Rounded.Refresh,
                            iconTint = if (uiState.isAnalyzing) DotPeriwinkle else DotAccent,
                            onClick = {
                                if (!uiState.isAnalyzing) {
                                    viewModel.triggerManualAnalysis { msg ->
                                        scope.launch { snackbarHostState.showSnackbar(msg) }
                                    }
                                }
                            }
                        )
                    }
                )
            } else {
                DotScreenHeader(
                    title = "DATABASE",
                    subtitle = "${uiState.totalCount} alimenti locali · valori / 100g",
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DotHeaderIconPill(
                                icon = Icons.Rounded.FileUpload,
                                contentDescription = "Importa CSV",
                                onClick = { importCsvLauncher.launch(arrayOf("text/*", "application/csv")) }
                            )
                            DotHeaderIconPill(
                                icon = Icons.Rounded.FileDownload,
                                contentDescription = "Esporta CSV",
                                onClick = { exportCsvLauncher.launch("tangerines_food_database.csv") }
                            )
                            DotHeaderActionPill(
                                label = "Nuovo",
                                icon = Icons.Rounded.Add,
                                iconTint = DotAccent,
                                onClick = {
                                    isCreatingNew = true
                                    editingFood = null
                                }
                            )
                        }
                    }
                )
            }

            // Segmented control: Abitudini (primaria) | Database (secondaria)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = TangerinesDimens.ScreenHorizontalPadding)
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(DotSurfaceRaised)
                    .border(1.dp, DotDivider, RoundedCornerShape(15.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DotSegmentTab(
                    label = "Abitudini",
                    selected = activeSection == HabitsPageSection.HABITS,
                    onClick = { activeSection = HabitsPageSection.HABITS },
                    modifier = Modifier.weight(1f)
                )
                DotSegmentTab(
                    label = "Database (${uiState.totalCount})",
                    selected = activeSection == HabitsPageSection.DATABASE,
                    onClick = { activeSection = HabitsPageSection.DATABASE },
                    modifier = Modifier.weight(1f)
                )
            }

            if (activeSection == HabitsPageSection.HABITS) {
                HabitsIntelligenceContent(
                    uiState = uiState,
                    expandedNutrient = expandedNutrient,
                    onToggleNutrient = { key ->
                        expandedNutrient = if (expandedNutrient == key) null else key
                    },
                    memoryExpanded = memoryExpanded,
                    onToggleMemory = { memoryExpanded = !memoryExpanded },
                    onSelectReport = viewModel::selectReport,
                    onSelectPeriod = viewModel::selectPeriod,
                    onSelectSort = viewModel::selectTopFoodsSort,
                    onTriggerAnalysis = {
                        viewModel.triggerManualAnalysis { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    bottomClearance = TangerinesDimens.FloatingNavBottomClearance + navBarBottom + 16.dp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            } else {
                // Vista secondaria: Catalogo FoodDatabase locale 100g con ricerca Liquid Glass
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .layerBackdrop(foodBackdrop),
                        contentPadding = PaddingValues(
                            start = TangerinesDimens.ScreenHorizontalPadding,
                            end = TangerinesDimens.ScreenHorizontalPadding,
                            top = 66.dp,
                            bottom = TangerinesDimens.FloatingNavBottomClearance + navBarBottom + 16.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item(key = "food_filter_chips") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(bottom = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FoodFilterMode.entries.forEach { mode ->
                                    DotSelectablePill(
                                        label = mode.label,
                                        selected = filterMode == mode,
                                        onClick = { filterMode = mode }
                                    )
                                }
                            }
                        }

                        if (displayedFoods.isEmpty()) {
                            item(key = "empty_foods") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 72.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (uiState.query.isNotBlank()) {
                                            "Nessun alimento trovato per \"${uiState.query}\"."
                                        } else {
                                            "Nessun alimento in questa categoria."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = DotTextSecondary
                                    )
                                }
                            }
                        } else {
                            items(displayedFoods, key = { it.id }) { food ->
                                FoodItemCard(
                                    item = food,
                                    onClick = {
                                        isCreatingNew = false
                                        editingFood = food
                                    },
                                    onQuickAdd = {
                                        viewModel.quickLogFood(food) { msg ->
                                            scope.launch { snackbarHostState.showSnackbar(msg) }
                                        }
                                    }
                                )
                            }
                        }
                    }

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
                                backdrop = foodBackdrop,
                                elevatedBorder = uiState.query.isNotEmpty()
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Search,
                            contentDescription = null,
                            tint = DotTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        BasicTextField(
                            value = uiState.query,
                            onValueChange = viewModel::updateQuery,
                            singleLine = true,
                            cursorBrush = SolidColor(DotAccent),
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = DotTextPrimary),
                            decorationBox = { innerTextField ->
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (uiState.query.isEmpty()) {
                                        Text(
                                            text = "Cerca alimento o alias...",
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
                        Spacer(Modifier.width(8.dp))
                        if (uiState.query.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .clickable { viewModel.updateQuery("") },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Pulisci ricerca",
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DotSurfaceElevated
                            ) {
                                Text(
                                    text = "${displayedFoods.size}",
                                    fontFamily = DotDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = DotTextSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (isCreatingNew || editingFood != null) {
        FoodItemEditorSheet(
            initial = editingFood,
            onDismiss = {
                isCreatingNew = false
                editingFood = null
            },
            onSave = { entity ->
                viewModel.upsertFood(entity)
                isCreatingNew = false
                editingFood = null
            },
            onDelete = editingFood?.let { existing ->
                {
                    viewModel.deleteFood(existing.id)
                    editingFood = null
                }
            }
        )
    }
}

@Composable
private fun HabitsIntelligenceContent(
    uiState: FoodDatabaseUiState,
    expandedNutrient: String?,
    onToggleNutrient: (String) -> Unit,
    memoryExpanded: Boolean,
    onToggleMemory: () -> Unit,
    onSelectReport: (String) -> Unit,
    onSelectPeriod: (HabitPeriod) -> Unit,
    onSelectSort: (TopFoodsSort) -> Unit,
    onTriggerAnalysis: () -> Unit,
    bottomClearance: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = TangerinesDimens.ScreenHorizontalPadding,
            end = TangerinesDimens.ScreenHorizontalPadding,
            top = 2.dp,
            bottom = bottomClearance
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Storico report 24h (visibile se ce ne sono almeno 2)
        if (uiState.reports.size > 1) {
            item(key = "report_history_pills") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    uiState.reports.take(10).forEach { rep ->
                        DotSelectablePill(
                            label = DateUtils.formatDateLabel(rep.dateIso),
                            selected = uiState.activeReport?.dateIso == rep.dateIso,
                            onClick = { onSelectReport(rep.dateIso) }
                        )
                    }
                }
            }
        }

        // 2. Hero Card — Analisi Gemini 24h
        item(key = "habit_hero_card") {
            HabitAiHeroCard(
                report = uiState.activeReport,
                isAnalyzing = uiState.isAnalyzing,
                analysisError = uiState.analysisError,
                hasGeminiKey = uiState.hasGeminiKey,
                onTriggerAnalysis = onTriggerAnalysis
            )
        }

        val report = uiState.activeReport

        // 3. Approfondimento Macro
        if (report != null && report.macroInsights.isNotEmpty()) {
            item(key = "macro_deep_dive") {
                MacroDeepDiveSection(insights = report.macroInsights)
            }
        }

        // 4. Cosa migliorare (azioni concrete)
        if (report != null && report.improvements.isNotEmpty()) {
            item(key = "improvements_section") {
                ImprovementsSection(improvements = report.improvements)
            }
        }

        // 5. Vitamine, Micronutrienti & Segnali Secondari
        if (report != null && report.micronutrients.isNotEmpty()) {
            item(key = "micronutrients_section") {
                MicronutrientsSection(
                    signals = report.micronutrients,
                    expandedNutrient = expandedNutrient,
                    onToggleNutrient = onToggleNutrient
                )
            }
        }

        // 6. Info Secondarie & Pattern
        if (report != null && report.secondaryInsights.isNotEmpty()) {
            item(key = "secondary_insights") {
                SecondaryInsightsSection(insights = report.secondaryInsights)
            }
        }

        // 7. Top Alimenti (dati locali istantanei, funzionano anche offline)
        item(key = "top_foods_section") {
            TopFoodsHabitCard(
                metrics = uiState.localMetrics,
                selectedPeriod = uiState.selectedPeriod,
                selectedSort = uiState.topFoodsSort,
                onSelectPeriod = onSelectPeriod,
                onSelectSort = onSelectSort
            )
        }

        // 8. Ritmo Orario & Varietà alimentare (dati locali istantanei)
        if (uiState.localMetrics.totalLogs > 0) {
            item(key = "timing_and_variety") {
                TimingAndVarietyCard(metrics = uiState.localMetrics)
            }
        }

        // 9. Memoria AI pertinente (dropdown sola lettura, curata automaticamente da Gemini ogni 24h)
        item(key = "curated_memory_dropdown") {
            CuratedMemoryDropdownCard(
                memories = uiState.memories,
                expanded = memoryExpanded,
                onToggle = onToggleMemory
            )
        }
    }
}

@Composable
private fun HabitAiHeroCard(
    report: HabitReportUi?,
    isAnalyzing: Boolean,
    analysisError: String?,
    hasGeminiKey: Boolean,
    onTriggerAnalysis: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = DotSurfaceRaised,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DotDivider, RoundedCornerShape(TangerinesDimens.CardCornerRadius))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = DotPeriwinkle,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    DotSectionEyebrow("ANALISI GEMINI · 24H")
                }
                if (report != null) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = DotSurfaceElevated
                    ) {
                        Text(
                            text = "${report.analyzedDaysCount}g · ${report.modelUsed.ifBlank { "Gemini" }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = DotTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isAnalyzing) {
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape),
                    color = DotPeriwinkle,
                    trackColor = DotSurfaceElevated
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Gemini sta analizzando macro, vitamine, orari e memoria degli ultimi 30 giorni...",
                    style = MaterialTheme.typography.bodySmall,
                    color = DotTextSecondary
                )
            }

            if (report != null) {
                Spacer(Modifier.height(12.dp))
                val scoreColor = when {
                    report.habitScore >= 80 -> SourceDbGreen
                    report.habitScore >= 60 -> DotPeriwinkle
                    report.habitScore >= 45 -> SourceEstAmber
                    else -> DotAccent
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = DotSurfaceElevated,
                        modifier = Modifier.border(
                            1.dp,
                            scoreColor.copy(alpha = 0.35f),
                            RoundedCornerShape(16.dp)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "${report.habitScore}",
                                fontFamily = DotDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 30.sp,
                                lineHeight = 32.sp,
                                color = scoreColor
                            )
                            Text(
                                text = "/ 100",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = DotTextSecondary
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.headline,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DotTextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = report.summary,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 18.sp,
                            color = DotTextSecondary
                        )
                    }
                }
            } else if (!isAnalyzing) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Approfondimento automatico sui tuoi macro, vitamine, abitudini orarie e miglioramenti concreti.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DotTextSecondary
                )
                Spacer(Modifier.height(12.dp))
                DotActionButton(
                    label = if (hasGeminiKey) "Avvia prima analisi" else "Configura API key in Settings",
                    icon = Icons.Rounded.AutoAwesome,
                    style = DotButtonStyle.PRIMARY,
                    enabled = hasGeminiKey,
                    onClick = onTriggerAnalysis,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (!analysisError.isNullOrBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = analysisError,
                    style = MaterialTheme.typography.labelSmall,
                    color = DotAccent
                )
            }
        }
    }
}

@Composable
private fun MacroDeepDiveSection(insights: List<LlmMacroInsight>) {
    HabitSectionCard(title = "APPROFONDIMENTO MACRO") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            insights.forEach { item ->
                val color = statusColor(item.status)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = item.area,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotTextPrimary
                                )
                            }
                            StatusPill(label = statusLabel(item.status), color = color)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 17.sp,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImprovementsSection(improvements: List<LlmHabitImprovement>) {
    HabitSectionCard(title = "COSA MIGLIORARE") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            improvements.forEach { imp ->
                val pColor = when (imp.priority.uppercase()) {
                    "HIGH" -> DotAccent
                    "MEDIUM" -> SourceEstAmber
                    else -> DotPeriwinkle
                }
                val pLabel = when (imp.priority.uppercase()) {
                    "HIGH" -> "PRIORITÀ"
                    "MEDIUM" -> "UTILE"
                    else -> "EXTRA"
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = imp.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = DotTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(label = pLabel, color = pColor)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = imp.action,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 17.sp,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MicronutrientsSection(
    signals: List<LlmMicronutrientSignal>,
    expandedNutrient: String?,
    onToggleNutrient: (String) -> Unit
) {
    HabitSectionCard(
        title = "VITAMINE & MICRONUTRIENTI",
        trailing = {
            Text(
                text = "Tocca per dettagli",
                style = MaterialTheme.typography.labelSmall,
                color = DotTextSecondary
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            signals.forEach { sig ->
                val color = statusColor(sig.status)
                val isExpanded = expandedNutrient == sig.nutrient
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(
                            1.dp,
                            if (isExpanded) color.copy(alpha = 0.4f) else DotDivider,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onToggleNutrient(sig.nutrient) }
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
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = sig.nutrient,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotTextPrimary
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(label = statusLabel(sig.status), color = color)
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = null,
                                    tint = DotTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        AnimatedVisibility(visible = isExpanded) {
                            Column(modifier = Modifier.padding(top = 8.dp)) {
                                Text(
                                    text = sig.reason,
                                    style = MaterialTheme.typography.bodySmall,
                                    lineHeight = 17.sp,
                                    color = DotTextSecondary
                                )
                                if (sig.foodSuggestion.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Fonti consigliate: ${sig.foodSuggestion}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = DotPeriwinkle
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "Stima qualitativa dedotta dagli alimenti registrati (non sostituisce esami ematici).",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = DotTextSecondary
            )
        }
    }
}

@Composable
private fun SecondaryInsightsSection(insights: List<LlmSecondaryInsight>) {
    HabitSectionCard(title = "INFO SECONDARIE & PATTERN") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            insights.forEach { info ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DotSurfaceElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, DotDivider, RoundedCornerShape(14.dp))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = info.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = DotTextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            StatusPill(label = info.tag.ifBlank { "Pattern" }, color = DotPeriwinkle)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = info.detail,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 17.sp,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopFoodsHabitCard(
    metrics: LocalHabitMetrics,
    selectedPeriod: HabitPeriod,
    selectedSort: TopFoodsSort,
    onSelectPeriod: (HabitPeriod) -> Unit,
    onSelectSort: (TopFoodsSort) -> Unit
) {
    HabitSectionCard(
        title = "TOP ALIMENTI",
        trailing = {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DotSurfaceElevated)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                HabitPeriod.entries.forEach { period ->
                    val active = period == selectedPeriod
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) DotSurfaceInteractive else Color.Transparent)
                            .clickable { onSelectPeriod(period) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = if (active) DotTextPrimary else DotTextSecondary
                        )
                    }
                }
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TopFoodsSort.entries.forEach { sort ->
                DotSelectablePill(
                    label = sort.label,
                    selected = sort == selectedSort,
                    onClick = { onSelectSort(sort) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        val topList = metrics.topFoods.take(8)
        if (topList.isEmpty()) {
            Text(
                text = "Nessun pasto registrato in questo periodo.",
                style = MaterialTheme.typography.bodySmall,
                color = DotTextSecondary
            )
        } else {
            val maxMetric = topList.maxOf { statMetricValue(it, selectedSort) }.coerceAtLeast(1.0)
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                topList.forEachIndexed { idx, stat ->
                    val ratio = (statMetricValue(stat, selectedSort) / maxMetric).toFloat().coerceIn(0.06f, 1f)
                    val barColor = when (selectedSort) {
                        TopFoodsSort.FREQUENCY -> DotPeriwinkle
                        TopFoodsSort.KCAL -> DotAccent
                        TopFoodsSort.PROTEIN -> SourceDbGreen
                        TopFoodsSort.GRAMS -> FatAccent
                    }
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
                                    text = "${idx + 1}",
                                    fontFamily = DotDisplayFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = if (idx == 0) DotAccent else DotTextSecondary,
                                    modifier = Modifier.width(18.dp)
                                )
                                Text(
                                    text = stat.foodName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when (selectedSort) {
                                    TopFoodsSort.FREQUENCY -> "${stat.occurrences}× · ${stat.distinctDays}g"
                                    TopFoodsSort.KCAL -> "${stat.totalKcal.roundToInt()} kcal (${stat.kcalSharePercent.roundToInt()}%)"
                                    TopFoodsSort.PROTEIN -> "${fmt(stat.totalProtein)}g P"
                                    TopFoodsSort.GRAMS -> "${stat.totalGrams.roundToInt()}g"
                                },
                                fontFamily = DotDisplayFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = DotTextPrimary
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(DotSurfaceElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio)
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(barColor)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Media ~${stat.avgGramsPerLog.roundToInt()}g/volta · ${stat.totalKcal.roundToInt()} kcal · P ${fmt(stat.totalProtein)}g",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            color = DotTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimingAndVarietyCard(metrics: LocalHabitMetrics) {
    HabitSectionCard(title = "RITMO ORARIO & VARIETÀ") {
        // 3 metriche chiave in Doto
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HabitMiniMetricTile(
                label = "Varietà",
                value = "${metrics.uniqueFoodsCount}",
                unit = "cibi",
                accent = SourceDbGreen,
                modifier = Modifier.weight(1f)
            )
            HabitMiniMetricTile(
                label = "Voci / giorno",
                value = String.format(Locale.US, "%.1f", metrics.avgMealsPerDay),
                unit = "media",
                accent = DotPeriwinkle,
                modifier = Modifier.weight(1f)
            )
            HabitMiniMetricTile(
                label = "Top 3 kcal",
                value = "${metrics.top3KcalConcentrationPct}%",
                unit = "quota",
                accent = FatAccent,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            metrics.timingBuckets.forEach { bucket: MealTimingBucket ->
                val pct = bucket.kcalSharePercent.roundToInt().coerceIn(0, 100)
                val barFraction = (pct / 100f).coerceIn(0.02f, 1f)
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${bucket.label} (${bucket.rangeLabel})",
                            style = MaterialTheme.typography.labelMedium,
                            color = DotTextPrimary
                        )
                        Text(
                            text = "$pct% kcal · ${bucket.logsCount} voci",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(DotSurfaceElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (pct == 0) 0f else barFraction)
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(if (pct >= 40) DotAccent else DotPeriwinkle)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CuratedMemoryDropdownCard(
    memories: List<HabitMemoryEntity>,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = DotSurfaceRaised,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DotDivider, RoundedCornerShape(TangerinesDimens.CardCornerRadius))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggle)
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = DotPeriwinkle,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Memoria AI pertinente",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = DotTextPrimary
                        )
                        Text(
                            text = "${memories.size}/30 pattern appresi automaticamente",
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextSecondary
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Chiudi" else "Espandi",
                    tint = DotTextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    if (memories.isEmpty()) {
                        Text(
                            text = "La memoria si popolerà automaticamente alla prima analisi 24h con i tuoi pattern nutrizionali più rilevanti.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DotTextSecondary
                        )
                    } else {
                        memories.forEach { mem ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = DotSurfaceElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, DotDivider, RoundedCornerShape(12.dp))
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mem.category.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = DotPeriwinkle
                                        )
                                        Text(
                                            text = if (mem.confidence == "HIGH") "CONFERMATO" else "OSSERVATO",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.5.sp,
                                            color = DotTextSecondary
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = mem.fact,
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 17.sp,
                                        color = DotTextPrimary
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
private fun HabitSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = DotSurfaceRaised,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, DotDivider, RoundedCornerShape(TangerinesDimens.CardCornerRadius))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DotSectionEyebrow(title)
                trailing?.invoke()
            }
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun HabitMiniMetricTile(
    label: String,
    value: String,
    unit: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = DotSurfaceElevated,
        modifier = modifier.border(1.dp, DotDivider, RoundedCornerShape(14.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = DotTextSecondary,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontFamily = DotDisplayFont,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = DotTextPrimary
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = DotTextSecondary
            )
        }
    }
}

@Composable
private fun StatusPill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.16f)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        )
    }
}

private fun statusColor(status: String): Color = when (status.uppercase()) {
    "GOOD" -> SourceDbGreen
    "LOW" -> DotAccent
    else -> SourceEstAmber
}

private fun statusLabel(status: String): String = when (status.uppercase()) {
    "GOOD" -> "OTTIMO"
    "LOW" -> "CARENTE"
    else -> "ATTENZIONE"
}

private fun statMetricValue(stat: HabitTopFoodStat, sort: TopFoodsSort): Double = when (sort) {
    TopFoodsSort.FREQUENCY -> stat.occurrences.toDouble()
    TopFoodsSort.KCAL -> stat.totalKcal
    TopFoodsSort.PROTEIN -> stat.totalProtein
    TopFoodsSort.GRAMS -> stat.totalGrams
}

private fun formatRelativeAge(timestampMs: Long): String {
    val diffMin = ((System.currentTimeMillis() - timestampMs) / 60_000L).coerceAtLeast(0L)
    return when {
        diffMin < 2L -> "ora"
        diffMin < 60L -> "${diffMin}m fa"
        diffMin < 24L * 60L -> "${diffMin / 60L}h fa"
        else -> "${diffMin / (24L * 60L)}g fa"
    }
}

@Composable
private fun FoodItemCard(
    item: FoodItemEntity,
    onClick: () -> Unit,
    onQuickAdd: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(TangerinesDimens.CardCornerRadius),
        color = DotSurfaceRaised,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(TangerinesDimens.CardCornerRadius))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = DotTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        item.unitWeightGrams?.takeIf { it > 0.0 }?.let { w ->
                            Spacer(Modifier.width(7.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DotSurfaceElevated
                            ) {
                                Text(
                                    text = "1 ${item.unitLabel ?: "pz"} = ${w.roundToInt()}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotPeriwinkle,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (item.aliases.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.aliases,
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DotSurfaceInteractive)
                        .border(1.dp, DotOutline, RoundedCornerShape(14.dp))
                        .clickable(onClick = onQuickAdd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = "Registra oggi",
                        tint = DotTextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DotMetricValue(
                    value = "${item.kcalPer100g.roundToInt()}",
                    unit = "kcal",
                    valueSize = 20.sp,
                    valueColor = DotTextPrimary,
                    unitColor = DotTextSecondary,
                    gap = 4.dp
                )

                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    DotMacroBadge("P", "${fmt(item.proteinPer100g)}g", DotPeriwinkle)
                    DotMacroBadge("C", "${fmt(item.carbsPer100g)}g", DotTextPrimary)
                    DotMacroBadge("G", "${fmt(item.fatPer100g)}g", FatAccent)
                }
            }

            Spacer(Modifier.height(8.dp))

            DotMacroDistributionBar(
                proteinGrams = item.proteinPer100g,
                carbsGrams = item.carbsPer100g,
                fatGrams = item.fatPer100g,
                height = 3.dp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FoodItemEditorSheet(
    initial: FoodItemEntity?,
    onDismiss: () -> Unit,
    onSave: (FoodItemEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var aliases by remember(initial?.id) { mutableStateOf(initial?.aliases.orEmpty()) }
    var kcal by remember(initial?.id) { mutableStateOf(initial?.kcalPer100g?.let(::fmt).orEmpty()) }
    var protein by remember(initial?.id) { mutableStateOf(initial?.proteinPer100g?.let(::fmt).orEmpty()) }
    var carbs by remember(initial?.id) { mutableStateOf(initial?.carbsPer100g?.let(::fmt).orEmpty()) }
    var fat by remember(initial?.id) { mutableStateOf(initial?.fatPer100g?.let(::fmt).orEmpty()) }
    var unitWeight by remember(initial?.id) { mutableStateOf(initial?.unitWeightGrams?.let(::fmt).orEmpty()) }
    var unitLabel by remember(initial?.id) { mutableStateOf(initial?.unitLabel.orEmpty()) }

    val parsedKcal = kcal.replace(',', '.').toDoubleOrNull()
    val parsedP = protein.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedC = carbs.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedF = fat.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val parsedUnitWeight = unitWeight.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
    val canSave = name.isNotBlank() && parsedKcal != null && parsedKcal >= 0.0

    val pCal = parsedP * 4.0
    val cCal = parsedC * 4.0
    val fCal = parsedF * 9.0
    val macroSum = (pCal + cCal + fCal).coerceAtLeast(1.0)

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
                title = if (initial == null) "NUOVO ALIMENTO" else "MODIFICA ALIMENTO",
                subtitle = "Valori di riferimento per 100g",
                onClose = onDismiss
            )

            Spacer(Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = DotSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, DotDivider, RoundedCornerShape(20.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        DotMetricValue(
                            value = parsedKcal?.roundToInt()?.toString() ?: "0",
                            unit = "kcal / 100g",
                            valueSize = 26.sp,
                            valueColor = DotTextPrimary,
                            unitColor = DotTextSecondary,
                            gap = 5.dp
                        )
                        parsedUnitWeight?.let { w ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = DotSurfaceInteractive
                            ) {
                                Text(
                                    text = "1 ${unitLabel.trim().ifBlank { "pezzo" }} · ${w.roundToInt()}g",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DotPeriwinkle,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    DotMacroDistributionBar(
                        proteinGrams = parsedP,
                        carbsGrams = parsedC,
                        fatGrams = parsedF,
                        height = 4.dp
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "P ${fmt(parsedP)}g · ${((pCal / macroSum) * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotPeriwinkle
                        )
                        Text(
                            "C ${fmt(parsedC)}g · ${((cCal / macroSum) * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = DotTextPrimary
                        )
                        Text(
                            "G ${fmt(parsedF)}g · ${((fCal / macroSum) * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = FatAccent
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            DotFilledTextField(
                label = "NOME ALIMENTO *",
                value = name,
                onValueChange = { name = it },
                placeholder = "es. Petto di pollo"
            )
            Spacer(Modifier.height(10.dp))
            DotFilledTextField(
                label = "ALIAS (SEPARATI DA VIRGOLA)",
                value = aliases,
                onValueChange = { aliases = it },
                placeholder = "es. pollo, fesa, petto"
            )

            Spacer(Modifier.height(14.dp))
            DotSectionEyebrow("VALORI NUTRIZIONALI · 100G")
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DotMetricTileInput(
                    label = "Calorie *",
                    value = kcal,
                    onValueChange = { kcal = it },
                    unit = "kcal",
                    dotColor = DotAccent,
                    placeholder = "0",
                    modifier = Modifier.weight(1f)
                )
                DotMetricTileInput(
                    label = "Proteine",
                    value = protein,
                    onValueChange = { protein = it },
                    unit = "g",
                    dotColor = DotPeriwinkle,
                    placeholder = "0",
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DotMetricTileInput(
                    label = "Carboidrati",
                    value = carbs,
                    onValueChange = { carbs = it },
                    unit = "g",
                    dotColor = DotTextPrimary,
                    placeholder = "0",
                    modifier = Modifier.weight(1f)
                )
                DotMetricTileInput(
                    label = "Grassi",
                    value = fat,
                    onValueChange = { fat = it },
                    unit = "g",
                    dotColor = FatAccent,
                    placeholder = "0",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(14.dp))
            DotSectionEyebrow("PORZIONE RAPIDA (OPZIONALE)")
            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DotFilledTextField(
                    label = "PESO PEZZO",
                    value = unitWeight,
                    onValueChange = { unitWeight = it },
                    placeholder = "es. 80",
                    suffix = "g",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.95f)
                )
                DotFilledTextField(
                    label = "NOME UNITÀ",
                    value = unitLabel,
                    onValueChange = { unitLabel = it },
                    placeholder = "mandarino",
                    modifier = Modifier.weight(1.25f)
                )
            }

            Spacer(Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (onDelete != null) {
                    DotActionButton(
                        label = "Elimina",
                        icon = Icons.Rounded.DeleteOutline,
                        style = DotButtonStyle.DESTRUCTIVE,
                        onClick = onDelete,
                        modifier = Modifier.weight(0.9f)
                    )
                }
                DotActionButton(
                    label = if (initial == null) "Aggiungi" else "Salva alimento",
                    icon = Icons.Rounded.Check,
                    style = DotButtonStyle.PRIMARY,
                    enabled = canSave,
                    onClick = {
                        val entity = FoodItemEntity(
                            id = initial?.id ?: UUID.randomUUID().toString(),
                            name = name.trim(),
                            aliases = aliases.trim(),
                            kcalPer100g = parsedKcal ?: 0.0,
                            proteinPer100g = parsedP,
                            carbsPer100g = parsedC,
                            fatPer100g = parsedF,
                            unitWeightGrams = parsedUnitWeight,
                            unitLabel = unitLabel.trim().takeIf { it.isNotBlank() },
                            usageCount = initial?.usageCount ?: 0,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        )
                        onSave(entity)
                    },
                    modifier = Modifier.weight(1.4f)
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun fmt(value: Double): String {
    return if (value % 1.0 == 0.0) value.toInt().toString() else String.format(Locale.US, "%.1f", value)
}
