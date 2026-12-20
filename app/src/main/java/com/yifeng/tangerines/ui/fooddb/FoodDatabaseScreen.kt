package com.yifeng.tangerines.ui.fooddb

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yifeng.tangerines.data.local.FoodItemEntity
import com.yifeng.tangerines.ui.theme.DotAccent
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
import com.yifeng.tangerines.ui.theme.DotSelectablePill
import com.yifeng.tangerines.ui.theme.DotSheetHeader
import com.yifeng.tangerines.ui.theme.DotSurfaceElevated
import com.yifeng.tangerines.ui.theme.DotSurfaceInteractive
import com.yifeng.tangerines.ui.theme.DotSurfaceRaised
import com.yifeng.tangerines.ui.theme.DotTextPrimary
import com.yifeng.tangerines.ui.theme.DotTextSecondary
import com.yifeng.tangerines.ui.theme.DotActionButton
import com.yifeng.tangerines.ui.theme.FatAccent
import com.yifeng.tangerines.ui.theme.TangerinesDimens
import com.yifeng.tangerines.ui.theme.liquidGlass
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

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

    var editingFood by remember { mutableStateOf<FoodItemEntity?>(null) }
    var isCreatingNew by remember { mutableStateOf(false) }
    var filterMode by rememberSaveable { mutableStateOf(FoodFilterMode.MOST_USED) }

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
            DotScreenHeader(
                title = "ALIMENTI",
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
                    // Filtri rapidi in stile dot-indicator (scorrono dietro la barra di ricerca glass)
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

                // Barra ricerca flottante Liquid Glass con contatore in Doto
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

            // Hero live con calorie e distribuzione macro in tempo reale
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
