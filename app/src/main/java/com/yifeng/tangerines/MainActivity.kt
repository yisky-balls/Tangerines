package com.yifeng.tangerines

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yifeng.tangerines.ui.chat.ChatScreen
import com.yifeng.tangerines.ui.chat.ChatViewModel
import com.yifeng.tangerines.ui.chat.QuickLaunchTrigger
import com.yifeng.tangerines.ui.fooddb.FoodDatabaseScreen
import com.yifeng.tangerines.ui.fooddb.FoodDatabaseViewModel
import com.yifeng.tangerines.ui.settings.SettingsScreen
import com.yifeng.tangerines.ui.settings.SettingsViewModel
import com.yifeng.tangerines.ui.stats.StatsScreen
import com.yifeng.tangerines.ui.stats.StatsViewModel
import com.yifeng.tangerines.ui.theme.DotAccent
import com.yifeng.tangerines.ui.theme.DotCanvas
import com.yifeng.tangerines.ui.theme.DotDivider
import com.yifeng.tangerines.ui.theme.DotSurface
import com.yifeng.tangerines.ui.theme.DotSurfaceInteractive
import com.yifeng.tangerines.ui.theme.DotTextPrimary
import com.yifeng.tangerines.ui.theme.DotTextSecondary
import com.yifeng.tangerines.ui.theme.TangerinesTheme
import com.yifeng.tangerines.widget.WidgetActions
import kotlinx.coroutines.flow.MutableStateFlow

private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    CHAT("Chat", Icons.AutoMirrored.Rounded.Chat),
    STATS("Progressi", Icons.AutoMirrored.Rounded.ShowChart),
    FOOD_DATABASE("Alimenti", Icons.AutoMirrored.Rounded.MenuBook),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val quickLaunchFlow = MutableStateFlow<QuickLaunchTrigger?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.BLACK)
        )
        handleIncomingIntent(intent)

        val app = application as TangerinesApplication

        setContent {
            TangerinesTheme {
                TangerinesRootApp(
                    app = app,
                    quickLaunchFlow = quickLaunchFlow
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        when (intent?.action) {
            WidgetActions.ACTION_QUICK_VOICE -> {
                quickLaunchFlow.value = QuickLaunchTrigger.VOICE
            }
            WidgetActions.ACTION_QUICK_CAMERA -> {
                quickLaunchFlow.value = QuickLaunchTrigger.CAMERA
            }
        }
    }
}

@Composable
private fun TangerinesRootApp(
    app: TangerinesApplication,
    quickLaunchFlow: MutableStateFlow<QuickLaunchTrigger?>
) {
    var destination by rememberSaveable { mutableStateOf(AppDestination.CHAT) }
    val pendingTrigger by quickLaunchFlow.collectAsState()

    if (pendingTrigger != null && destination != AppDestination.CHAT) {
        destination = AppDestination.CHAT
    }

    BackHandler(enabled = destination != AppDestination.CHAT) {
        destination = AppDestination.CHAT
    }

    // Nasconde la Bottom Bar quando la tastiera IME è aperta in Chat per massimizzare lo spazio di scrittura
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val showBottomBar = !(destination == AppDestination.CHAT && isKeyboardOpen)

    Scaffold(
        containerColor = DotCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                TangerinesBottomNavBar(
                    current = destination,
                    onSelect = { destination = it }
                )
            }
        }
    ) { rootPadding ->
        val bottomInset = rootPadding.calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomInset)
                .consumeWindowInsets(PaddingValues(bottom = bottomInset))
        ) {
            // ViewModel creati pigramente per tab (restano in cache nello Store dell'Activity):
            // evita di avviare query Room/DataStore di Stats/FoodDB/Settings al cold launch su Chat.
            when (destination) {
                AppDestination.CHAT -> {
                    val chatViewModel: ChatViewModel = viewModel(
                        factory = ChatViewModel.Factory(app.trackerRepository, app.settingsRepository)
                    )
                    ChatScreen(
                        viewModel = chatViewModel,
                        quickLaunchTrigger = pendingTrigger,
                        onQuickLaunchConsumed = { quickLaunchFlow.value = null },
                        hasExternalBottomBar = showBottomBar
                    )
                }
                AppDestination.STATS -> {
                    val statsViewModel: StatsViewModel = viewModel(
                        factory = StatsViewModel.Factory(app.trackerRepository, app.settingsRepository)
                    )
                    StatsScreen(viewModel = statsViewModel)
                }
                AppDestination.FOOD_DATABASE -> {
                    val foodDbViewModel: FoodDatabaseViewModel = viewModel(
                        factory = FoodDatabaseViewModel.Factory(app.trackerRepository)
                    )
                    FoodDatabaseScreen(viewModel = foodDbViewModel)
                }
                AppDestination.SETTINGS -> {
                    val settingsViewModel: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.Factory(app, app.settingsRepository, app.trackerRepository)
                    )
                    SettingsScreen(viewModel = settingsViewModel)
                }
            }
        }
    }
}

@Composable
private fun TangerinesBottomNavBar(
    current: AppDestination,
    onSelect: (AppDestination) -> Unit
) {
    Surface(
        color = DotSurface,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = DotDivider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppDestination.entries.forEach { dest ->
                    val selected = dest == current
                    val interactionSource = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) DotSurfaceInteractive else androidx.compose.ui.graphics.Color.Transparent
                            )
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) { onSelect(dest) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = dest.icon,
                                contentDescription = dest.label,
                                tint = if (selected) DotTextPrimary else DotTextSecondary,
                                modifier = Modifier.size(21.dp)
                            )
                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(DotAccent)
                                )
                            }
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.5.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) DotTextPrimary else DotTextSecondary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
