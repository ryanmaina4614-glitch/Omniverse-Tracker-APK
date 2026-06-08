package com.example.ui.tracker

import android.app.Application
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.zIndex
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.Category
import com.example.data.TrackedItem
import com.example.data.UserProfile
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// --- "OMNIVERSE TRACKER" COSMIC SLATE STYLE SYSTEM ---
object CosmicTheme {
    var isLightMode by mutableStateOf(false)

    val Bg get() = if (isLightMode) Color(0xFFF3F6FD) else Color(0xFF0C101B)
    val CardBg get() = if (isLightMode) Color(0xFFFFFFFF) else Color(0xFF141A29)
    val StrokeColor get() = if (isLightMode) Color(0xFFD4E2F5) else Color(0xFF222C41)
    val Cyan get() = if (isLightMode) Color(0xFF007D88) else Color(0xFF00ADB5)
    val Rose get() = if (isLightMode) Color(0xFFD32F2F) else Color(0xFFE23E57)
    val Gold get() = if (isLightMode) Color(0xFFB57A00) else Color(0xFFFFD369)
    val Muted get() = if (isLightMode) Color(0xFF5C6374) else Color(0xFF6B7280)
    val Ghostly get() = if (isLightMode) Color(0xFF111625) else Color(0xFFEEEEEE)
}

val CosmicDarkBg: Color @Composable get() = CosmicTheme.Bg
val CosmicCardBg: Color @Composable get() = CosmicTheme.CardBg
val CosmicStrokeColor: Color @Composable get() = CosmicTheme.StrokeColor
val NeonCyan: Color @Composable get() = CosmicTheme.Cyan
val NeonRose: Color @Composable get() = CosmicTheme.Rose
val AmberGold: Color @Composable get() = CosmicTheme.Gold
val MutedSlate: Color @Composable get() = CosmicTheme.Muted
val GhostlyWhite: Color @Composable get() = CosmicTheme.Ghostly

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackerScreen(
    viewModel: TrackerViewModel,
    modifier: Modifier = Modifier
) {
    val items by viewModel.trackedItems.collectAsStateWithLifecycle()
    val filter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val tickerTime by viewModel.timeTicker.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val rawUserProfile by viewModel.rawUserProfile.collectAsStateWithLifecycle()
    val secureModeActive by viewModel.secureModeActive.collectAsStateWithLifecycle()
    val cosmicScaleActive by viewModel.cosmicScaleActive.collectAsStateWithLifecycle()
    val notesAnalyzing by viewModel.notesAnalyzing.collectAsStateWithLifecycle()
    val forcedLightMode by viewModel.forcedLightMode.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var activeTab by remember { mutableStateOf(0) } // 0: Dashboard, 1: Scratchpad, 2: Character Voices

    // Modal/Interactive States
    var showBiometricAuthDialog by remember { mutableStateOf(false) }
    var itemToUnlockByCategory by remember { mutableStateOf<String?>(null) }
    var notesDraft by remember { mutableStateOf("") }
    
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // Launcher to select a file path destination for saving the JSON database
    val exportSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            viewModel.exportDatabaseToUri(context, it) { success, msg ->
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Launcher to browse and select a JSON database backup file to import
    val importSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uris ->
        // Handle single selection of document uri
        val selectedUri = uris ?: return@rememberLauncherForActivityResult
        viewModel.importDatabaseFromUri(context, selectedUri) { success, msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(forcedLightMode) {
        CosmicTheme.isLightMode = forcedLightMode
    }

    // Sync draft text once notes content loads initially
    LaunchedEffect(userProfile.scratchpadText) {
        if (!secureModeActive && !userProfile.scratchpadText.startsWith("🔒")) {
            notesDraft = userProfile.scratchpadText
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(CosmicDarkBg),
        containerColor = CosmicDarkBg,
        topBar = {
            Column {
                // Outer Cosmos Tech Header
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AllInbox,
                                contentDescription = "Omniverse Seal",
                                tint = NeonCyan,
                                modifier = Modifier.size(26.dp)
                            )
                            Text(
                                text = "OMNIVERSE TRACKER",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 2.sp,
                                    color = GhostlyWhite,
                                    fontFamily = FontFamily.Monospace
                                ),
                                modifier = Modifier.testTag("app_title_text")
                            )
                        }
                    },
                    actions = {
                        // Manual Settings Configuration
                        IconButton(
                            onClick = { showSettingsDialog = true },
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings Configuration",
                                tint = NeonCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Secure Mode privacy shutter toggle
                        IconButton(
                            onClick = {
                                if (secureModeActive) {
                                    // Trigger unlock flow
                                    showBiometricAuthDialog = true
                                    itemToUnlockByCategory = "ALL"
                                } else {
                                    viewModel.setSecureMode(true)
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (secureModeActive) Icons.Default.Lock else Icons.Default.LockOpen,
                                contentDescription = "Biometric Privacy Shutter",
                                tint = if (secureModeActive) NeonRose else NeonCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = CosmicDarkBg,
                        titleContentColor = GhostlyWhite
                    )
                )

                // Gamification EXP Progress Panel
                ExpProgressionHeader(userProfile = rawUserProfile)

                // Navigation Tabs
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = CosmicDarkBg,
                    contentColor = NeonCyan
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Dashboard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("DASHBOARD")
                        }},
                        selectedContentColor = NeonCyan,
                        unselectedContentColor = MutedSlate
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Notes, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("SCRATCHPAD")
                        }},
                        selectedContentColor = NeonCyan,
                        unselectedContentColor = MutedSlate
                    )
                    Tab(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        text = { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("VOICE ROOM")
                        }},
                        selectedContentColor = NeonCyan,
                        unselectedContentColor = MutedSlate
                    )
                }
            }
        },
        floatingActionButton = {
            if (activeTab == 0) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = NeonCyan,
                    contentColor = CosmicDarkBg,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New cosmic stream",
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else if (activeTab == 1 && !secureModeActive) {
                FloatingActionButton(
                    onClick = {
                        viewModel.analyzeConcept(notesDraft)
                    },
                    containerColor = AmberGold,
                    contentColor = CosmicDarkBg,
                    modifier = Modifier.testTag("analyze_concept_fab"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (notesAnalyzing) {
                            CircularProgressIndicator(color = CosmicDarkBg, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Psychology, contentDescription = null)
                        }
                        Text("Analyze Concept", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(CosmicDarkBg)
        ) {
            // Success/Error Feedback Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .zIndex(10f)
            ) {
                when (val state = uiState) {
                    is TrackerUiState.Success -> {
                        FeedbackBanner(
                            message = state.message,
                            backgroundColor = NeonCyan.copy(alpha = 0.95f),
                            textColor = CosmicDarkBg,
                            onDismiss = { viewModel.clearStatus() }
                        )
                    }
                    is TrackerUiState.Error -> {
                        FeedbackBanner(
                            message = state.error,
                            backgroundColor = NeonRose.copy(alpha = 0.95f),
                            textColor = Color.White,
                            onDismiss = { viewModel.clearStatus() }
                        )
                    }
                    is TrackerUiState.Loading -> {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = NeonCyan,
                            trackColor = CosmicDarkBg
                        )
                    }
                    else -> {}
                }
            }

            // Main Screens Controller
            when (activeTab) {
                0 -> {
                    DashboardTabContent(
                        items = items,
                        selectedFilter = filter,
                        cosmicScaleActive = cosmicScaleActive,
                        secureModeActive = secureModeActive,
                        tickerTime = tickerTime,
                        onFilterChanged = { viewModel.setFilter(it) },
                        onTogglePin = { viewModel.togglePin(it) },
                        onAdvanceMilestone = { viewModel.advanceMilestone(it) },
                        onRefreshItem = { viewModel.refreshItem(it) },
                        onStopTracking = { viewModel.stopTracking(it.id) },
                        onDeleteMultipleItems = { viewModel.deleteMultipleItems(it) },
                        onToggleCosmicMetric = { viewModel.toggleCosmicScale() },
                        onUnlockSecureCategory = {
                            itemToUnlockByCategory = it
                            showBiometricAuthDialog = true
                        }
                    )
                }
                1 -> {
                    ScratchpadTabContent(
                        secureModeActive = secureModeActive,
                        notesText = userProfile.scratchpadText,
                        notesDraft = notesDraft,
                        onNotesDraftChanged = {
                            notesDraft = it
                            viewModel.saveNotes(it)
                        },
                        onUnlock = {
                            itemToUnlockByCategory = "NOTE"
                            showBiometricAuthDialog = true
                        }
                    )
                }
                2 -> {
                    VoiceRoomTabContent(
                        items = items,
                        onTriggerVoiceAlert = { title, milestone, archetype ->
                            viewModel.triggerVoiceNotificationDemo(title, milestone, archetype)
                        }
                    )
                }
            }
        }
    }

    // --- DIALOGS ---

    // 1. Add Cosmic Tracker Dialog
    if (showAddDialog) {
        AddTrackerDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { title, category, progress, target ->
                viewModel.trackNewItem(title, category, progress, target)
                showAddDialog = false
            }
        )
    }

    // 2. Simulated Biometric Authentication Shutter Dialog
    if (showBiometricAuthDialog) {
        BiometricSimDialog(
            onDismiss = { showBiometricAuthDialog = false },
            onAuthenticationSuccess = {
                showBiometricAuthDialog = false
                viewModel.setSecureMode(false)
                itemToUnlockByCategory = null
            }
        )
    }

    // 3. Cosmic Settings Configuration Dialog
    if (showSettingsDialog) {
        val isForcedLight by viewModel.forcedLightMode.collectAsStateWithLifecycle()
        Dialog(onDismissRequest = { showSettingsDialog = false }) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(CosmicCardBg)
                    .border(1.dp, CosmicStrokeColor, RoundedCornerShape(16.dp))
                    .padding(20.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "COSMIC CONFIGURATION",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = GhostlyWhite,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp
                        )
                    )
                    
                    HorizontalDivider(color = CosmicStrokeColor)
                    
                    // Theme Toggle switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "High Ambient Theme",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = GhostlyWhite
                                )
                            )
                            Text(
                                text = "Force clean light template for outdoor sunlight visibility",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = MutedSlate
                                )
                            )
                        }
                        
                        Switch(
                            checked = isForcedLight,
                            onCheckedChange = { viewModel.setForcedLightMode(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CosmicDarkBg,
                                checkedTrackColor = NeonCyan,
                                uncheckedThumbColor = MutedSlate,
                                uncheckedTrackColor = CosmicDarkBg
                            ),
                            modifier = Modifier.testTag("forced_light_mode_switch")
                        )
                    }
                    
                    HorizontalDivider(color = CosmicStrokeColor)
                    
                    // --- DATABASE PORTABILITY CONTROLS ---
                    Text(
                        text = "DATA PORTABILITY ENGINE",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Bold,
                            color = AmberGold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    Text(
                        text = "Export or import your complete release trackers, completion history, and EXP levels using standard structured backups.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MutedSlate
                        ),
                        modifier = Modifier.align(Alignment.Start)
                    )
                    
                    // Row for SAF picker actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                try {
                                    exportSafLauncher.launch("OmniverseBackup.json")
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Document manager not available, use local option", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CosmicStrokeColor,
                                contentColor = GhostlyWhite
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Share,
                                contentDescription = "Export File",
                                modifier = Modifier.size(16.dp),
                                tint = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "EXPORT FILE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        
                        Button(
                            onClick = {
                                try {
                                    importSafLauncher.launch(arrayOf("application/json"))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "Document manager not available, use local option", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CosmicStrokeColor,
                                contentColor = GhostlyWhite
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileOpen,
                                contentDescription = "Import File",
                                modifier = Modifier.size(16.dp),
                                tint = NeonCyan
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "IMPORT FILE",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    
                    // Fallback Quick Local storage actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                viewModel.exportDatabaseToLocalFile(context) { success, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, CosmicStrokeColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = GhostlyWhite
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "QUICK BACKUP",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = GhostlyWhite
                            )
                        }
                        
                        OutlinedButton(
                            onClick = {
                                viewModel.importDatabaseFromLocalFile(context) { success, msg ->
                                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                }
                            },
                            border = BorderStroke(1.dp, CosmicStrokeColor),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = GhostlyWhite
                            ),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "QUICK RESTORE",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                color = GhostlyWhite
                            )
                        }
                    }
                    
                    HorizontalDivider(color = CosmicStrokeColor)
                    
                    // Close settings button
                    Button(
                        onClick = { showSettingsDialog = false },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = CosmicDarkBg
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("CLOSE", fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
    }
}

// --- SUB-COMPOSABLES ---

@Composable
fun ExpProgressionHeader(userProfile: UserProfile) {
    val levelThresholds = listOf(0, 100, 500, 1500, Int.MAX_VALUE)
    val index = when {
        userProfile.totalExp < 100 -> 0
        userProfile.totalExp < 500 -> 1
        userProfile.totalExp < 1500 -> 2
        else -> 3
    }
    val currentTierMin = levelThresholds[index]
    val currentTierMax = levelThresholds[index + 1]
    
    val progressFraction = if (currentTierMax == Int.MAX_VALUE) {
        1.0f
    } else {
        (userProfile.totalExp - currentTierMin).toFloat() / (currentTierMax - currentTierMin).toFloat()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .border(1.dp, CosmicStrokeColor, RoundedCornerShape(12.dp)),
        colors = CardDefaults.cardColors(containerColor = CosmicCardBg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "RANK: ${userProfile.userTitle.uppercase()}",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Black,
                            color = AmberGold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.sp
                        ),
                        modifier = Modifier.testTag("user_rank_badge")
                    )
                    Box(
                        modifier = Modifier
                            .background(NeonCyan.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${userProfile.totalExp} EXP",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = NeonCyan,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progressFraction.coerceIn(0.0f, 1.0f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape),
                    color = NeonCyan,
                    trackColor = CosmicDarkBg
                )
                if (currentTierMax != Int.MAX_VALUE) {
                    Text(
                        text = "Next tier at $currentTierMax EXP (${currentTierMax - userProfile.totalExp} needed)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = MutedSlate,
                            fontFamily = FontFamily.Monospace
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                } else {
                    Text(
                        text = "Ultimate Cosmic Omnipresence Achieved!",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            color = AmberGold,
                            fontFamily = FontFamily.Monospace
                        ),
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Beautiful avatar placeholder
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(NeonCyan, CosmicDarkBg))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Token,
                    contentDescription = null,
                    tint = AmberGold,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun DashboardTabContent(
    items: List<TrackedItem>,
    selectedFilter: String,
    cosmicScaleActive: Boolean,
    secureModeActive: Boolean,
    tickerTime: Long,
    onFilterChanged: (String) -> Unit,
    onTogglePin: (TrackedItem) -> Unit,
    onAdvanceMilestone: (TrackedItem) -> Unit,
    onRefreshItem: (TrackedItem) -> Unit,
    onStopTracking: (TrackedItem) -> Unit,
    onDeleteMultipleItems: (List<String>) -> Unit,
    onToggleCosmicMetric: () -> Unit,
    onUnlockSecureCategory: (String) -> Unit
) {
    val categories = listOf("ALL", "NOVEL", "ANIME", "SHOW", "BOOK", "GAME", "DEV_PROJECT")
    var searchQuery by remember { mutableStateOf("") }

    var isMultiSelectMode by remember { mutableStateOf(false) }
    val selectedItemIds = remember { mutableStateListOf<String>() }

    fun exitMultiSelect() {
        isMultiSelectMode = false
        selectedItemIds.clear()
    }

    val filteredItems = remember(items, searchQuery) {
        items.filter { item ->
            item.title.contains(searchQuery, ignoreCase = true) ||
            item.category.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Real-time Cosmic Search Bar paired with Multi-Select Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("dashboard_search_bar"),
                placeholder = { Text("Search title or category...", color = MutedSlate) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search Icon",
                        tint = NeonCyan
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear Search",
                                tint = NeonCyan
                            )
                        }
                    }
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = GhostlyWhite,
                    unfocusedTextColor = GhostlyWhite,
                    focusedContainerColor = CosmicCardBg,
                    unfocusedContainerColor = CosmicCardBg,
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = CosmicStrokeColor
                ),
                shape = RoundedCornerShape(12.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            // Multi-Select Mode Action Trigger checklist icon
            IconButton(
                onClick = { 
                    isMultiSelectMode = !isMultiSelectMode 
                    if (!isMultiSelectMode) {
                        selectedItemIds.clear()
                    }
                },
                modifier = Modifier
                    .background(if (isMultiSelectMode) NeonCyan.copy(alpha = 0.2f) else CosmicCardBg, RoundedCornerShape(12.dp))
                    .border(1.dp, if (isMultiSelectMode) NeonCyan else CosmicStrokeColor, RoundedCornerShape(12.dp))
                    .testTag("multi_select_toggle")
            ) {
                Icon(
                    imageVector = if (isMultiSelectMode) Icons.Default.LibraryAddCheck else Icons.Default.Checklist,
                    contentDescription = "Toggle Select Mode",
                    tint = if (isMultiSelectMode) NeonCyan else MutedSlate
                )
            }
        }

        // Multi-Select Action Panel
        AnimatedVisibility(
            visible = isMultiSelectMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(CosmicCardBg)
                    .border(1.dp, NeonRose.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { exitMultiSelect() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = MutedSlate)
                    }
                    Text(
                        text = "${selectedItemIds.size} SELECTED",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = NeonRose,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            selectedItemIds.clear()
                            selectedItemIds.addAll(filteredItems.map { it.id })
                        }
                    ) {
                        Text("ALL", color = NeonCyan, style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold))
                    }
                    
                    Button(
                        onClick = {
                            if (selectedItemIds.isNotEmpty()) {
                                onDeleteMultipleItems(selectedItemIds.toList())
                                exitMultiSelect()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonRose,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("delete_selected_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete Selected", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("DELETE", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Flat Filter Horizontal Scroller
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(categories) { cat ->
                val isActive = selectedFilter == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isActive) NeonCyan else CosmicCardBg)
                        .border(1.dp, if (isActive) Color.Transparent else CosmicStrokeColor, RoundedCornerShape(8.dp))
                        .clickable { onFilterChanged(cat) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = cat,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) CosmicDarkBg else GhostlyWhite,
                            fontFamily = FontFamily.Monospace
                        )
                    )
                }
            }
        }

        if (items.isEmpty()) {
            EmptyDashboardHint()
        } else if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = "No Results",
                        tint = MutedSlate,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "No tracks matching search query.",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            color = GhostlyWhite,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Verify your spelling or refine active filtering category.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = MutedSlate,
                            textAlign = TextAlign.Center
                        )
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                // Pin items first logic
                val sortedList = filteredItems.sortedWith(compareByDescending<TrackedItem> { it.isPinned }.thenByDescending { it.lastUpdated })
                
                items(sortedList, key = { it.id }) { item ->
                    val isLocked = secureModeActive && item.isSecureCategory()
                    val isSelected = selectedItemIds.contains(item.id)
                    TrackedItemCard(
                        item = item,
                        cosmicScaleActive = cosmicScaleActive,
                        isLocked = isLocked,
                        tickerTime = tickerTime,
                        isMultiSelectMode = isMultiSelectMode,
                        isSelected = isSelected,
                        onToggleSelect = {
                            if (selectedItemIds.contains(item.id)) {
                                selectedItemIds.remove(item.id)
                            } else {
                                selectedItemIds.add(item.id)
                            }
                        },
                        onTogglePin = { onTogglePin(item) },
                        onAdvanceMilestone = { onAdvanceMilestone(item) },
                        onRefreshItem = { onRefreshItem(item) },
                        onStopTracking = { onStopTracking(item) },
                        onToggleCosmicMetric = onToggleCosmicMetric,
                        onUnlock = { onUnlockSecureCategory(item.category) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackedItemCard(
    item: TrackedItem,
    cosmicScaleActive: Boolean,
    isLocked: Boolean,
    tickerTime: Long,
    isMultiSelectMode: Boolean,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onTogglePin: () -> Unit,
    onAdvanceMilestone: () -> Unit,
    onRefreshItem: () -> Unit,
    onStopTracking: () -> Unit,
    onToggleCosmicMetric: () -> Unit,
    onUnlock: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                if (isSelected) NeonCyan else if (item.isPinned) NeonCyan.copy(alpha = 0.5f) else CosmicStrokeColor,
                RoundedCornerShape(12.dp)
            )
            .combinedClickable(
                onLongClick = { onToggleSelect() },
                onClick = {
                    if (isMultiSelectMode) {
                        onToggleSelect()
                    } else if (!isLocked) {
                        expanded = !expanded
                    }
                }
            )
            .testTag("item_item_card"),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) NeonCyan.copy(alpha = 0.12f) else CosmicCardBg
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (isLocked) {
                // Blurred/Locked Overlap
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .blur(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Super Private Technical Project Logs...", color = MutedSlate)
                }
                
                // Privacy Shutter Shading overlay
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(CosmicDarkBg.copy(alpha = 0.85f))
                        .clickable { onUnlock() },
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = NeonRose)
                        Text(
                            text = "${item.category} SENSITIVE LOCK",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = NeonRose,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                        Text(
                            text = "Tap to unlock profile via face/fingerprint biometric",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MutedSlate,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                    }
                }
            } else {
                // standard dynamic cards content
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = isMultiSelectMode,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut()
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { onToggleSelect() },
                            colors = CheckboxDefaults.colors(
                                checkedColor = NeonCyan,
                                uncheckedColor = MutedSlate,
                                checkmarkColor = CosmicDarkBg
                            ),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .testTag("item_checkbox_${item.id}")
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Category Tag Label indicator
                            Box(
                                modifier = Modifier
                                    .background(NeonCyan.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = item.category,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = NeonCyan,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp
                                    )
                                )
                            }

                            // Title
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = GhostlyWhite
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Actions pin/expand icons
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconButton(onClick = onTogglePin, modifier = Modifier.size(32.dp)) {
                                Icon(
                                    imageVector = if (item.isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = "Pin Track",
                                    tint = if (item.isPinned) NeonCyan else MutedSlate,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Progress indicators
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "CURRENT MILESTONE",
                                style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontSize = 9.sp)
                            )
                            Text(
                                text = item.currentMilestone.toString() + (if (item.targetMilestone != null) " / ${item.targetMilestone}" else ""),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = AmberGold,
                                    fontFamily = FontFamily.Monospace
                                )
                            )
                        }

                        // Inline quick increment "+1" button
                        Button(
                            onClick = onAdvanceMilestone,
                            modifier = Modifier
                                .testTag("advance_plus_button")
                                .height(32.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            shape = RoundedCornerShape(6.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = CosmicDarkBg
                            )
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.PlusOne, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("ADVANCE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Countdown Clock / Physics indicators Row
                    if (item.releaseTimestamp != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CosmicDarkBg.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .border(1.dp, CosmicStrokeColor, RoundedCornerShape(8.dp))
                                .clickable { onToggleCosmicMetric() }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (cosmicScaleActive) "COSMIC METRIC SYSTEM" else "NEXT PREDICTED RELEASE",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (cosmicScaleActive) AmberGold else NeonCyan,
                                        fontSize = 8.sp,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.sp
                                    )
                                )
                                Spacer(modifier = Modifier.height(2.dp))

                                if (cosmicScaleActive) {
                                    val meters = item.getCosmicLightTravelMeters(tickerTime)
                                    val expansion = item.getCosmicExpansionFactor(tickerTime)
                                    Text(
                                        text = "📡 Light Traveled: ${String.format(Locale.US, "%.3e", meters)} m",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = GhostlyWhite,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.sp
                                        )
                                    )
                                    Text(
                                        text = "🌌 Space Expansion: +${String.format(Locale.US, "%.3e", expansion)} fraction",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = GhostlyWhite,
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 10.sp
                                        )
                                    )
                                } else {
                                    // Calculate hours/minutes remaining standard countdown
                                    val remaining = item.getMillisecondsRemaining(tickerTime)
                                    if (remaining <= 0) {
                                        Text(
                                            text = "RELEASE DETECTED • CLICK REFRESH",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = NeonRose,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        )
                                    } else {
                                        val totalSeconds = remaining / 1000
                                        val hrs = totalSeconds / 3600
                                        val mins = (totalSeconds % 3600) / 60
                                        val secs = totalSeconds % 60
                                        Text(
                                            text = String.format(Locale.US, "%02d hrs : %02d mins : %02d secs", hrs, mins, secs),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                color = GhostlyWhite,
                                                fontFamily = FontFamily.Monospace,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }

                            Icon(
                                imageVector = if (cosmicScaleActive) Icons.Default.BlurCircular else Icons.Default.Timer,
                                contentDescription = "Toggle Metric",
                                tint = if (cosmicScaleActive) AmberGold else NeonCyan,
                                modifier = Modifier.size(20.dp)
                              )
                          }
                      }

                      // Expandable Extended section
                      AnimatedVisibility(
                          visible = expanded,
                          enter = expandVertically() + fadeIn(),
                          exit = shrinkVertically() + fadeOut()
                      ) {
                          Column {
                              Spacer(modifier = Modifier.height(12.dp))
                              HorizontalDivider(color = CosmicStrokeColor)
                              Spacer(modifier = Modifier.height(8.dp))

                              if (item.synopsis.isNotBlank()) {
                                  Text(
                                      text = "SYNOPSIS / STATUS REPORT",
                                      style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontSize = 9.sp)
                                  )
                                  Spacer(modifier = Modifier.height(2.dp))
                                  Text(
                                      text = item.synopsis,
                                      style = MaterialTheme.typography.bodySmall.copy(color = GhostlyWhite)
                                  )
                                  Spacer(modifier = Modifier.height(10.dp))
                              }

                              // Metadata specifics
                              if (item.metadataJson != "{}") {
                                  Text(
                                      text = "CORE METADATA",
                                      style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontSize = 9.sp)
                                  )
                                  Spacer(modifier = Modifier.height(2.dp))
                                  Text(
                                      text = item.metadataJson,
                                      style = MaterialTheme.typography.bodySmall.copy(
                                          color = AmberGold,
                                          fontFamily = FontFamily.Monospace,
                                          fontSize = 11.sp
                                      )
                                  )
                                  Spacer(modifier = Modifier.height(12.dp))
                              }

                              // Bottom actions list
                              Row(
                                  modifier = Modifier.fillMaxWidth(),
                                  horizontalArrangement = Arrangement.SpaceBetween,
                                  verticalAlignment = Alignment.CenterVertically
                              ) {
                                  IconButton(onClick = onStopTracking, modifier = Modifier.size(36.dp)) {
                                      Icon(Icons.Default.Delete, contentDescription = "Delete", tint = NeonRose)
                                  }

                                  if (item.category == "NOVEL" || item.category == "ANIME") {
                                      TextButton(onClick = onRefreshItem) {
                                          Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                              Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = NeonCyan)
                                              Text("AI REFRESH", color = NeonCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                          }
                                      }
                                  }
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
fun ScratchpadTabContent(
    secureModeActive: Boolean,
    notesText: String,
    notesDraft: String,
    onNotesDraftChanged: (String) -> Unit,
    onUnlock: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        if (secureModeActive) {
            Card(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onUnlock() },
                colors = CardDefaults.cardColors(containerColor = CosmicCardBg),
                border = BorderStroke(1.dp, CosmicStrokeColor)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = "Locked", tint = NeonRose, modifier = Modifier.size(48.dp))
                        Text(
                            text = "DEEP REALITY SCRATCHPAD LOCKED",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Black,
                                color = NeonRose,
                                fontFamily = FontFamily.Monospace
                            )
                        )
                        Text(
                            text = "Authenticated secure mode required to read or modify.",
                            color = MutedSlate,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = onUnlock,
                            colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CosmicDarkBg)
                        ) {
                            Text("SCAN BIOMETRICS", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            // Edit Scratchpad Form
            Column(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "DEEP REALITY METAPHYSICAL SCRATCHPAD",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = NeonCyan,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = notesDraft,
                    onValueChange = onNotesDraftChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("scratchpad_notes_field"),
                    placeholder = { Text("Unveil your thoughts and paradoxes behind reality and technology streams...", color = MutedSlate) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = GhostlyWhite,
                        unfocusedTextColor = GhostlyWhite,
                        focusedContainerColor = CosmicCardBg,
                        unfocusedContainerColor = CosmicCardBg,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CosmicStrokeColor
                    ),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(80.dp)) // Floating buffer Space
            }
        }
    }
}

@Composable
fun VoiceRoomTabContent(
    items: List<TrackedItem>,
    onTriggerVoiceAlert: (String, Int, String) -> Unit
) {
    var selectedArchetype by remember { mutableStateOf("STOIC") }
    val archetypes = listOf("STOIC", "ARROGANT", "CHAOTIC")

    val novelAnimeOnly = items.filter { it.category == "NOVEL" || it.category == "ANIME" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column {
            Text(
                text = "CHARACTER VOICE GENERATION LAB",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    color = NeonCyan,
                    fontFamily = FontFamily.Monospace
                )
            )
            Text(
                text = "Enforce custom character personalities onto release notifications.",
                style = MaterialTheme.typography.bodySmall.copy(color = MutedSlate)
            )
        }

        // Selected Archetype horizontal card selectors
        Text(
            text = "SELECT ARCHETYPE",
            style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontFamily = FontFamily.Monospace)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            archetypes.forEach { arch ->
                val isActive = selectedArchetype == arch
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedArchetype = arch }
                        .border(1.dp, if (isActive) NeonCyan else CosmicStrokeColor, RoundedCornerShape(8.dp)),
                    colors = CardDefaults.cardColors(containerColor = if (isActive) NeonCyan.copy(alpha = 0.15f) else CosmicCardBg)
                ) {
                    Box(modifier = Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = arch,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) NeonCyan else GhostlyWhite,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = CosmicStrokeColor)

        if (novelAnimeOnly.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No active Novel or Anime streams tracked yet to test notifications.",
                    color = MutedSlate,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                text = "TRIGGER TEST NOTIFICATION ALERT",
                style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontFamily = FontFamily.Monospace)
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(novelAnimeOnly) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, CosmicStrokeColor, RoundedCornerShape(10.dp)),
                        colors = CardDefaults.cardColors(containerColor = CosmicCardBg)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = GhostlyWhite
                                    )
                                )
                                Text(
                                    text = "Milestone: ${item.currentMilestone}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = AmberGold,
                                        fontFamily = FontFamily.Monospace
                                    )
                                )
                            }
                            Button(
                                onClick = {
                                    onTriggerVoiceAlert(
                                        item.title,
                                        item.currentMilestone,
                                        selectedArchetype
                                    )
                                },
                                shape = RoundedCornerShape(6.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CosmicDarkBg)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("TEST", fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
fun AddTrackerDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("NOVEL") }
    var progressText by remember { mutableStateOf("1") }
    var targetText by remember { mutableStateOf("") }
    
    val categories = listOf("NOVEL", "ANIME", "SHOW", "BOOK", "GAME", "DEV_PROJECT")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CosmicStrokeColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CosmicCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "INITIATE OMNIVERSE STREAM",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        color = NeonCyan,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.sp
                    )
                )

                // Title Input
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Stream Title") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("stream_title_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = GhostlyWhite,
                        unfocusedTextColor = GhostlyWhite,
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CosmicStrokeColor
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                // Category selection Dropdown replacement scroller
                Column {
                    Text(
                        text = "SELECT CATEGORY",
                        style = MaterialTheme.typography.labelSmall.copy(color = MutedSlate, fontFamily = FontFamily.Monospace)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(categories) { cat ->
                            val isSel = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSel) NeonCyan else CosmicDarkBg)
                                    .border(1.dp, if (isSel) Color.Transparent else CosmicStrokeColor, RoundedCornerShape(6.dp))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSel) CosmicDarkBg else GhostlyWhite,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }

                // Progress + Target side by side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = progressText,
                        onValueChange = { progressText = it },
                        label = { Text("Init Milestone") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stream_progress_input"),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = GhostlyWhite,
                            unfocusedTextColor = GhostlyWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = CosmicStrokeColor
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )

                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it },
                        label = { Text("Target (Opt)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = GhostlyWhite,
                            unfocusedTextColor = GhostlyWhite,
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = CosmicStrokeColor
                        ),
                        shape = RoundedCornerShape(8.dp)
                    )
                }

                // Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("CANCEL", color = NeonRose, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Button(
                        onClick = { onConfirm(title, selectedCategory, progressText, targetText) },
                        modifier = Modifier.testTag("submit_stream_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = CosmicDarkBg)
                    ) {
                        Text("START TRACKING", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun BiometricSimDialog(
    onDismiss: () -> Unit,
    onAuthenticationSuccess: () -> Unit
) {
    var authenticating by remember { mutableStateOf(true) }
    var resultText by remember { mutableStateOf("SCANNING FINGERPRINT...") }
    val scannerColor by animateColorAsState(targetValue = if (authenticating) NeonCyan else NeonCyan, label = "")

    LaunchedEffect(Unit) {
        delay(1500)
        authenticating = false
        resultText = "BIOMETRICS CONFIRMED"
        delay(500)
        onAuthenticationSuccess()
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, CosmicStrokeColor, RoundedCornerShape(16.dp)),
            colors = CardDefaults.cardColors(containerColor = CosmicCardBg),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = "BIOMETRIC AUTHENTICATION",
                    fontWeight = FontWeight.Bold,
                    color = GhostlyWhite,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Pulsing Scanner animation placeholder
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(scannerColor.copy(alpha = 0.12f))
                        .border(2.dp, scannerColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (authenticating) Icons.Default.Fingerprint else Icons.Default.Check,
                        contentDescription = null,
                        tint = scannerColor,
                        modifier = Modifier.size(48.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = resultText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = if (authenticating) NeonCyan else NeonCyan,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                )

                TextButton(onClick = onDismiss) {
                    Text("CANCEL AUTHENTICATION", color = NeonRose)
                }
            }
        }
    }
}

@Composable
fun FeedbackBanner(
    message: String,
    backgroundColor: Color,
    textColor: Color,
    onDismiss: () -> Unit
) {
    LaunchedEffect(message) {
        delay(3500)
        onDismiss()
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp)
            .border(1.dp, backgroundColor.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = textColor,
                    fontWeight = FontWeight.Bold
                ),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Close, contentDescription = "dismiss", tint = textColor, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
fun EmptyDashboardHint() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.CloudQueue, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(60.dp))
            Text(
                text = "NO CONSTELLATIONS ALIGNED",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = GhostlyWhite,
                    fontFamily = FontFamily.Monospace
                )
            )
            Text(
                text = "You are not tracking any streams in this quadrant. Click + to align a new tracker.",
                style = MaterialTheme.typography.bodySmall.copy(color = MutedSlate),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
