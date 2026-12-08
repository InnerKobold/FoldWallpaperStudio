package com.foldstudio.wallpaper.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.foldstudio.wallpaper.R
import com.foldstudio.wallpaper.data.WallpaperRepository
import com.foldstudio.wallpaper.engine.WallpaperApplier
import com.foldstudio.wallpaper.engine.WallpaperScheduler
import com.foldstudio.wallpaper.foldable.FoldPosture
import com.foldstudio.wallpaper.foldable.FoldPostureMonitor
import com.foldstudio.wallpaper.foldable.FoldUiState
import com.foldstudio.wallpaper.foldable.rememberFoldUiState
import com.foldstudio.wallpaper.model.DeviceDimensionProfile
import com.foldstudio.wallpaper.model.FoldDisplayTarget
import com.foldstudio.wallpaper.model.PictureAlignment
import com.foldstudio.wallpaper.model.RotationScheduleConfig
import com.foldstudio.wallpaper.model.ScaleMode
import com.foldstudio.wallpaper.model.ScreenDimensions
import com.foldstudio.wallpaper.model.WallpaperCollection
import com.foldstudio.wallpaper.model.WallpaperItem
import com.foldstudio.wallpaper.model.navigateAdjacentWallpaper
import com.foldstudio.wallpaper.update.GitHubOtaUpdater
import com.foldstudio.wallpaper.update.GitHubReleaseInfo
import com.foldstudio.wallpaper.update.OtaUpdateState
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

private enum class CompactTab(val label: String) {
    COLLECTION("Collection"),
    STUDIO("Align Studio"),
    SCHEDULE("Schedule")
}

private enum class PreviewDisplayMode(val label: String) {
    SIDE_BY_SIDE("Side-by-Side"),
    COVER_ONLY("Cover (21.5:9)"),
    MAIN_ONLY("Main (10:9)")
}

@Composable
fun FoldWallpaperApp(activity: ComponentActivity) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val repository = remember { WallpaperRepository.getInstance(context) }
    val collections by repository.collections.collectAsState()
    val items by repository.items.collectAsState()
    val scheduleConfig by repository.scheduleConfig.collectAsState()
    val importProgress by repository.importProgress.collectAsState()
    val foldUiState = rememberFoldUiState(activity)

    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var isLiveEngineActive by remember {
        mutableStateOf(WallpaperApplier.isLiveWallpaperActive(context))
    }
    var selectedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingTarget by rememberSaveable { mutableStateOf(foldUiState.activeDisplayTarget) }
    var previewDisplayMode by rememberSaveable { mutableStateOf(PreviewDisplayMode.SIDE_BY_SIDE) }
    var compactTab by rememberSaveable { mutableStateOf(CompactTab.COLLECTION) }
    var showRuleOfThirds by rememberSaveable { mutableStateOf(true) }
    var showHomeOverlay by rememberSaveable { mutableStateOf(true) }
    var showAddSourceDialog by rememberSaveable { mutableStateOf(false) }
    var showCreateCollectionDialog by rememberSaveable { mutableStateOf(false) }
    var showRenameCollectionDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteCollectionDialog by rememberSaveable { mutableStateOf(false) }

    val otaUpdater = remember { GitHubOtaUpdater.getInstance(context) }
    val otaState by otaUpdater.state.collectAsState()
    val installedVersionName = remember(otaUpdater) { otaUpdater.getInstalledVersionName() }
    val isOtaBuild = remember(context) { GitHubOtaUpdater.isOtaEnabledForBuild(context) }
    var hasCheckedOtaOnLaunch by rememberSaveable { mutableStateOf(false) }
    var showOtaDialog by rememberSaveable { mutableStateOf(false) }

    val activeCollection = collections.firstOrNull { it.id == scheduleConfig.activeCollectionId }
        ?: collections.firstOrNull()

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isLiveEngineActive = WallpaperApplier.isLiveWallpaperActive(context)
                if (isOtaBuild) {
                    otaUpdater.onAppResumed(activity)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (isOtaBuild && !hasCheckedOtaOnLaunch) {
            hasCheckedOtaOnLaunch = true
            if (scheduleConfig.checkUpdatesOnLaunch) {
                otaUpdater.checkForUpdates(
                    isManual = false,
                    skippedTag = scheduleConfig.skippedUpdateTag
                )
            }
        }
    }

    LaunchedEffect(otaState) {
        when (val st = otaState) {
            is OtaUpdateState.UpdateAvailable,
            is OtaUpdateState.Downloading,
            is OtaUpdateState.ReadyToInstall -> {
                showOtaDialog = true
            }
            is OtaUpdateState.UpToDate -> {
                if (st.isManual) {
                    val suffix = st.latestCheckedTag?.let { " (latest: $it)" }
                        ?: " (no published releases yet)"
                    snackbarHostState.showSnackbar(
                        "FoldScape Studio v${st.currentVersion} is up to date$suffix"
                    )
                }
            }
            is OtaUpdateState.Error -> {
                if (st.isManual) {
                    snackbarHostState.showSnackbar("Update check failed: ${st.message}")
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(items, scheduleConfig.currentWallpaperId) {
        if (selectedItemId == null || items.none { it.id == selectedItemId }) {
            selectedItemId = scheduleConfig.currentWallpaperId?.takeIf { id ->
                items.any { it.id == id }
            } ?: items.firstOrNull()?.id
        }
    }

    LaunchedEffect(foldUiState.activeDisplayTarget) {
        editingTarget = foldUiState.activeDisplayTarget
    }

    LaunchedEffect(
        foldUiState.activeDisplayTarget,
        foldUiState.windowWidthDp,
        foldUiState.windowHeightDp
    ) {
        val detected = FoldPostureMonitor.detectDeviceScreens(context)
        repository.updateDetectedDimensions(detected.cover, detected.main)
    }

    val selectedItem = items.firstOrNull { it.id == selectedItemId } ?: items.firstOrNull()

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val imported = repository.importUris(uris)
                if (imported.isNotEmpty()) {
                    selectedItemId = imported.first().id
                    snackbarHostState.showSnackbar("Added ${imported.size} photo(s) to collection")
                } else {
                    snackbarHostState.showSnackbar("Could not decode selected photo(s)")
                }
            }
        }
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            coroutineScope.launch {
                val imported = repository.importFromFolderTree(treeUri)
                if (imported.isNotEmpty()) {
                    selectedItemId = imported.first().id
                    snackbarHostState.showSnackbar(
                        "Imported ${imported.size} image(s) from folder"
                    )
                } else {
                    snackbarHostState.showSnackbar(
                        "Folder linked (no new images found to import)"
                    )
                }
            }
        }
    }

    val filesAppPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            coroutineScope.launch {
                val imported = repository.importUris(uris)
                if (imported.isNotEmpty()) {
                    selectedItemId = imported.first().id
                    snackbarHostState.showSnackbar(
                        "Added ${imported.size} image(s) from Files app"
                    )
                } else {
                    snackbarHostState.showSnackbar(
                        "Selected files could not be downloaded or decoded as images"
                    )
                }
            }
        }
    }

    val cloudGetContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val extractedUris = buildList {
                if (data != null) {
                    data.clipData?.let { clip ->
                        for (i in 0 until clip.itemCount) {
                            clip.getItemAt(i).uri?.let { add(it) }
                        }
                    }
                    data.data?.let { add(it) }
                }
            }.distinct()

            if (extractedUris.isNotEmpty()) {
                coroutineScope.launch {
                    val imported = repository.importUris(extractedUris)
                    if (imported.isNotEmpty()) {
                        selectedItemId = imported.first().id
                        snackbarHostState.showSnackbar(
                            "Added ${imported.size} photo(s) from pCloud / Cloud app"
                        )
                    } else {
                        snackbarHostState.showSnackbar(
                            "Selected cloud file(s) could not be downloaded or decoded"
                        )
                    }
                }
            }
        }
    }

    val launchGalleryPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchFolderPicker: () -> Unit = {
        folderPickerLauncher.launch(null)
    }

    val launchFilesAppPicker: () -> Unit = {
        filesAppPickerLauncher.launch(arrayOf("image/*", "application/octet-stream"))
    }

    val launchCloudGetContentPicker: () -> Unit = {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addCategory(Intent.CATEGORY_OPENABLE)
        }
        cloudGetContentLauncher.launch(Intent.createChooser(intent, "Select from pCloud / Cloud"))
    }

    val openSourcePickerDialog: () -> Unit = {
        showAddSourceDialog = true
    }

    val onSyncConnectedFolder: () -> Unit = {
        coroutineScope.launch {
            val imported = repository.syncConnectedFolder()
            if (imported.isNotEmpty()) {
                selectedItemId = imported.first().id
                snackbarHostState.showSnackbar(
                    "Synced ${imported.size} new image(s) from folder"
                )
            } else {
                snackbarHostState.showSnackbar("Connected folder is already up to date")
            }
        }
    }

    val onConfigChange: (RotationScheduleConfig) -> Unit = { newConfig ->
        repository.updateScheduleConfig(newConfig)
        WallpaperScheduler.syncSchedule(context, newConfig)
    }

    val onDetectScreenDimensions: () -> Unit = {
        val detected = FoldPostureMonitor.detectDeviceScreens(context)
        repository.updateDetectedDimensions(detected.cover, detected.main)
        val updated = repository.scheduleConfig.value.copy(
            dimensionProfile = DeviceDimensionProfile.AUTO_DETECT
        )
        repository.updateScheduleConfig(updated)
        val coverStr = detected.cover?.resolutionLabel ?: "Pending fold"
        val mainStr = detected.main?.resolutionLabel ?: "Pending unfold"
        coroutineScope.launch {
            snackbarHostState.showSnackbar(
                "Detected • Active ${detected.activeScreen.resolutionLabel} (Cover: $coverStr, Main: $mainStr)"
            )
        }
    }

    val onSelectDimensionProfile: (DeviceDimensionProfile) -> Unit = { profile ->
        if (profile == DeviceDimensionProfile.AUTO_DETECT) {
            val detected = FoldPostureMonitor.detectDeviceScreens(context)
            repository.updateDetectedDimensions(detected.cover, detected.main)
        }
        repository.updateScheduleConfig(
            repository.scheduleConfig.value.copy(dimensionProfile = profile)
        )
    }

    val onRotateNow: () -> Unit = {
        coroutineScope.launch {
            val liveActive = WallpaperApplier.isLiveWallpaperActive(context)
            isLiveEngineActive = liveActive
            WallpaperScheduler.rotateNow(context).onSuccess { applied ->
                selectedItemId = applied.id
                val suffix = if (liveActive) "in WallpaperService" else "(static fallback)"
                snackbarHostState.showSnackbar("Rotated wallpaper to ${applied.title} $suffix")
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Unable to rotate wallpaper")
            }
        }
    }

    val onApplyItemNow: (WallpaperItem, FoldDisplayTarget?) -> Unit = { item, overrideTarget ->
        coroutineScope.launch {
            val liveActive = WallpaperApplier.isLiveWallpaperActive(context)
            isLiveEngineActive = liveActive
            WallpaperApplier.applyWallpaper(
                context = context,
                item = item,
                destination = scheduleConfig.destination,
                overrideTarget = overrideTarget
            ).onSuccess { targetUsed ->
                val msg = if (liveActive) {
                    "WallpaperService updated to ${item.title}"
                } else {
                    "Applied ${item.title} (${targetUsed.shortLabel}) • Activate WallpaperService for auto fold-switch"
                }
                snackbarHostState.showSnackbar(msg)
            }.onFailure { err ->
                snackbarHostState.showSnackbar(err.message ?: "Failed to apply wallpaper")
            }
        }
    }

    val onCheckForUpdatesNow: () -> Unit = {
        if (isOtaBuild) {
            coroutineScope.launch {
                otaUpdater.checkForUpdates(
                    isManual = true,
                    skippedTag = scheduleConfig.skippedUpdateTag
                )
            }
        }
    }

    val hasUpdateAvailable = isOtaBuild && (
        otaState is OtaUpdateState.UpdateAvailable ||
            otaState is OtaUpdateState.Downloading ||
            otaState is OtaUpdateState.ReadyToInstall
        )

    val isExpanded = foldUiState.windowWidthDp >= 600f
    val isTabletop = foldUiState.posture == FoldPosture.TABLETOP_HALF_OPENED

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            StudioTopBar(
                foldUiState = foldUiState,
                isExpanded = isExpanded,
                hasUpdateAvailable = hasUpdateAvailable,
                onOpenUpdateDialog = { showOtaDialog = true },
                onRotateNow = onRotateNow,
                onAddPhotos = openSourcePickerDialog
            )
        },
        bottomBar = {
            if (!isExpanded && !isTabletop) {
                NavigationBar {
                    NavigationBarItem(
                        selected = compactTab == CompactTab.COLLECTION,
                        onClick = { compactTab = CompactTab.COLLECTION },
                        icon = { Icon(Icons.Default.Collections, contentDescription = null) },
                        label = { Text(CompactTab.COLLECTION.label) }
                    )
                    NavigationBarItem(
                        selected = compactTab == CompactTab.STUDIO,
                        onClick = { compactTab = CompactTab.STUDIO },
                        icon = { Icon(Icons.Default.Tune, contentDescription = null) },
                        label = { Text(CompactTab.STUDIO.label) }
                    )
                    NavigationBarItem(
                        selected = compactTab == CompactTab.SCHEDULE,
                        onClick = { compactTab = CompactTab.SCHEDULE },
                        icon = { Icon(Icons.Default.Schedule, contentDescription = null) },
                        label = { Text(CompactTab.SCHEDULE.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            importProgress?.let { progressMsg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = progressMsg,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                isTabletop -> {
                    TabletopStudioLayout(
                        foldUiState = foldUiState,
                        collections = collections,
                        activeCollection = activeCollection,
                        items = items,
                        selectedItem = selectedItem,
                        scheduleConfig = scheduleConfig,
                        isLiveEngineActive = isLiveEngineActive,
                        installedVersionName = installedVersionName,
                        otaState = otaState,
                        isOtaBuild = isOtaBuild,
                        editingTarget = editingTarget,
                        showRuleOfThirds = showRuleOfThirds,
                        showHomeOverlay = showHomeOverlay,
                        onSelectTarget = { editingTarget = it },
                        onAlignmentChange = { item, target, alignment ->
                            repository.updateItemAlignment(item.id, target, alignment)
                        },
                        onToggleSeparate = { item, separate ->
                            repository.toggleSeparateFoldAlignments(item.id, separate)
                        },
                        onCopyCoverToMain = { repository.copyCoverToMain(it.id) },
                        onCopyMainToCover = { repository.copyMainToCover(it.id) },
                        onToggleGrid = { showRuleOfThirds = !showRuleOfThirds },
                        onToggleHomeOverlay = { showHomeOverlay = !showHomeOverlay },
                        onApplyItem = { item -> onApplyItemNow(item, editingTarget) },
                        onConfigChange = onConfigChange,
                        onEnableLiveEngine = { WallpaperApplier.openLiveWallpaperChooser(context) },
                        onCheckForUpdatesNow = onCheckForUpdatesNow,
                        onOpenUpdateDialog = { showOtaDialog = true },
                        onSelectCollection = { col ->
                            repository.selectCollection(col.id)
                            selectedItemId = col.currentWallpaperId ?: col.items.firstOrNull()?.id
                        },
                        onCreateCollection = { showCreateCollectionDialog = true },
                        onRenameCollection = { showRenameCollectionDialog = true },
                        onDeleteCollection = { showDeleteCollectionDialog = true },
                        onSelectItem = { selectedItemId = it.id },
                        onToggleItemEnabled = { repository.toggleItemEnabled(it.id) },
                        onMoveItem = { item, dir -> repository.moveItem(item.id, dir) },
                        onDeleteItem = { repository.removeItem(it.id) },
                        onAddPhotos = openSourcePickerDialog,
                        onPickFolder = openSourcePickerDialog,
                        onSyncFolder = onSyncConnectedFolder,
                        onLoadSamplePack = {
                            repository.loadStarterSamples()
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Starter sample pack ensured")
                            }
                        }
                    )
                }
                isExpanded -> {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LeftCollectionAndSchedulePane(
                            collections = collections,
                            activeCollection = activeCollection,
                            items = items,
                            selectedItemId = selectedItem?.id,
                            scheduleConfig = scheduleConfig,
                            isLiveEngineActive = isLiveEngineActive,
                            installedVersionName = installedVersionName,
                            otaState = otaState,
                            isOtaBuild = isOtaBuild,
                            onConfigChange = onConfigChange,
                            onApplyActiveWallpaper = {
                                val active = repository.getActiveOrFirstItem()
                                if (active != null) {
                                    onApplyItemNow(active, null)
                                }
                            },
                            onEnableLiveEngine = {
                                WallpaperApplier.openLiveWallpaperChooser(context)
                            },
                            onCheckForUpdatesNow = onCheckForUpdatesNow,
                            onOpenUpdateDialog = { showOtaDialog = true },
                            onSelectCollection = { col ->
                                repository.selectCollection(col.id)
                                selectedItemId = col.currentWallpaperId ?: col.items.firstOrNull()?.id
                            },
                            onCreateCollection = { showCreateCollectionDialog = true },
                            onRenameCollection = { showRenameCollectionDialog = true },
                            onDeleteCollection = { showDeleteCollectionDialog = true },
                            onSelectItem = { selectedItemId = it.id },
                            onToggleEnabled = { repository.toggleItemEnabled(it.id) },
                            onMoveItem = { item, dir -> repository.moveItem(item.id, dir) },
                            onDeleteItem = { repository.removeItem(it.id) },
                            onAddPhotos = openSourcePickerDialog,
                            onPickFolder = openSourcePickerDialog,
                            onSyncFolder = onSyncConnectedFolder,
                            onLoadSamplePack = {
                                repository.loadStarterSamples()
                                coroutineScope.launch {
                                    snackbarHostState.showSnackbar("Starter sample pack ready")
                                }
                            },
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                        )
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        AlignmentStudioPane(
                            items = items,
                            item = selectedItem,
                            scheduleConfig = scheduleConfig,
                            editingTarget = editingTarget,
                            previewDisplayMode = previewDisplayMode,
                            showRuleOfThirds = showRuleOfThirds,
                            showHomeOverlay = showHomeOverlay,
                            onSelectItem = { selectedItemId = it.id },
                            onSelectTarget = { editingTarget = it },
                            onSelectPreviewMode = { previewDisplayMode = it },
                            onSelectDimensionProfile = onSelectDimensionProfile,
                            onDetectNow = onDetectScreenDimensions,
                            onToggleGrid = { showRuleOfThirds = !showRuleOfThirds },
                            onToggleHomeOverlay = { showHomeOverlay = !showHomeOverlay },
                            onAlignmentChange = { item, target, alignment ->
                                repository.updateItemAlignment(item.id, target, alignment)
                            },
                            onToggleSeparate = { item, separate ->
                                repository.toggleSeparateFoldAlignments(item.id, separate)
                            },
                            onCopyCoverToMain = { repository.copyCoverToMain(it.id) },
                            onCopyMainToCover = { repository.copyMainToCover(it.id) },
                            onApplyThisPicture = { item ->
                                onApplyItemNow(item, editingTarget)
                            },
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                        )
                    }
                }
                else -> {
                    when (compactTab) {
                        CompactTab.COLLECTION -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    CollectionsSwitcherCard(
                                        collections = collections,
                                        activeCollectionId = scheduleConfig.activeCollectionId,
                                        onSelectCollection = { col ->
                                            repository.selectCollection(col.id)
                                            selectedItemId = col.currentWallpaperId ?: col.items.firstOrNull()?.id
                                        },
                                        onCreateCollection = { showCreateCollectionDialog = true },
                                        onRenameCollection = { showRenameCollectionDialog = true },
                                        onDeleteCollection = { showDeleteCollectionDialog = true }
                                    )
                                }
                                item {
                                    CollectionActionHeader(
                                        itemCount = items.size,
                                        connectedFolderName = scheduleConfig.connectedFolderName,
                                        onAddPhotos = openSourcePickerDialog,
                                        onPickFolder = openSourcePickerDialog,
                                        onSyncFolder = onSyncConnectedFolder,
                                        onLoadSamplePack = {
                                            repository.loadStarterSamples()
                                            coroutineScope.launch {
                                                snackbarHostState.showSnackbar("Starter sample pack ready")
                                            }
                                        },
                                        collectionName = activeCollection?.name
                                    )
                                }
                                itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
                                    WallpaperCollectionCard(
                                        item = item,
                                        index = idx,
                                        totalCount = items.size,
                                        isSelected = item.id == selectedItem?.id,
                                        isActiveOnDevice = item.id == scheduleConfig.currentWallpaperId,
                                        onSelect = {
                                            selectedItemId = item.id
                                            compactTab = CompactTab.STUDIO
                                        },
                                        onToggleEnabled = { repository.toggleItemEnabled(item.id) },
                                        onMoveUp = { repository.moveItem(item.id, -1) },
                                        onMoveDown = { repository.moveItem(item.id, 1) },
                                        onDelete = { repository.removeItem(item.id) }
                                    )
                                }
                            }
                        }
                        CompactTab.STUDIO -> {
                            AlignmentStudioPane(
                                items = items,
                                item = selectedItem,
                                scheduleConfig = scheduleConfig,
                                editingTarget = editingTarget,
                                previewDisplayMode = previewDisplayMode,
                                showRuleOfThirds = showRuleOfThirds,
                                showHomeOverlay = showHomeOverlay,
                                onSelectItem = { selectedItemId = it.id },
                                onSelectTarget = { editingTarget = it },
                                onSelectPreviewMode = { previewDisplayMode = it },
                                onSelectDimensionProfile = onSelectDimensionProfile,
                                onDetectNow = onDetectScreenDimensions,
                                onToggleGrid = { showRuleOfThirds = !showRuleOfThirds },
                                onToggleHomeOverlay = { showHomeOverlay = !showHomeOverlay },
                                onAlignmentChange = { item, target, alignment ->
                                    repository.updateItemAlignment(item.id, target, alignment)
                                },
                                onToggleSeparate = { item, separate ->
                                    repository.toggleSeparateFoldAlignments(item.id, separate)
                                },
                                onCopyCoverToMain = { repository.copyCoverToMain(it.id) },
                                onCopyMainToCover = { repository.copyMainToCover(it.id) },
                                onApplyThisPicture = { item ->
                                    onApplyItemNow(item, editingTarget)
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        CompactTab.SCHEDULE -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                ScheduleControlCard(
                                    config = scheduleConfig,
                                    isLiveEngineActive = isLiveEngineActive,
                                    installedVersionName = installedVersionName,
                                    otaState = otaState,
                                    onConfigChange = onConfigChange,
                                    onApplyActiveWallpaper = {
                                        val active = repository.getActiveOrFirstItem()
                                        if (active != null) {
                                            onApplyItemNow(active, null)
                                        }
                                    },
                                    onEnableLiveEngine = {
                                        WallpaperApplier.openLiveWallpaperChooser(context)
                                    },
                                    onCheckForUpdatesNow = onCheckForUpdatesNow,
                                    onOpenUpdateDialog = { showOtaDialog = true },
                                    isOtaBuild = isOtaBuild
                                )
                            }
                        }
                    }
                }
            }
        }
        }

        if (showAddSourceDialog) {
            AddWallpaperSourceDialog(
                onDismiss = { showAddSourceDialog = false },
                onPickCloudGetContent = {
                    showAddSourceDialog = false
                    launchCloudGetContentPicker()
                },
                onPickFilesInFiles = {
                    showAddSourceDialog = false
                    launchFilesAppPicker()
                },
                onPickFolderInFiles = {
                    showAddSourceDialog = false
                    launchFolderPicker()
                },
                onPickGallery = {
                    showAddSourceDialog = false
                    launchGalleryPicker()
                }
            )
        }

        if (showCreateCollectionDialog) {
            CreateCollectionDialog(
                suggestedName = "Collection ${collections.size + 1}",
                onDismiss = { showCreateCollectionDialog = false },
                onConfirm = { name, includeSamples ->
                    showCreateCollectionDialog = false
                    val created = repository.createCollection(name, includeSamples)
                    selectedItemId = created.currentWallpaperId
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Created & switched to \"${created.name}\"")
                    }
                }
            )
        }

        if (showRenameCollectionDialog && activeCollection != null) {
            RenameCollectionDialog(
                currentName = activeCollection.name,
                onDismiss = { showRenameCollectionDialog = false },
                onConfirm = { newName ->
                    showRenameCollectionDialog = false
                    repository.renameCollection(activeCollection.id, newName)
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Renamed collection to \"${newName.trim()}\"")
                    }
                }
            )
        }

        if (showDeleteCollectionDialog && activeCollection != null) {
            DeleteCollectionDialog(
                collection = activeCollection,
                onDismiss = { showDeleteCollectionDialog = false },
                onConfirm = {
                    showDeleteCollectionDialog = false
                    val deletedName = activeCollection.name
                    repository.deleteCollection(activeCollection.id)
                    selectedItemId = repository.items.value.firstOrNull()?.id
                    coroutineScope.launch {
                        snackbarHostState.showSnackbar("Deleted collection \"$deletedName\"")
                    }
                }
            )
        }

        if (isOtaBuild && showOtaDialog) {
            OtaUpdateDialog(
                otaState = otaState,
                installedVersionName = installedVersionName,
                onDismiss = { showOtaDialog = false },
                onDownloadAndInstall = { release ->
                    coroutineScope.launch {
                        otaUpdater.downloadAndInstall(activity, release)
                    }
                },
                onInstallOrRequestPermission = {
                    otaUpdater.installOrRequestPermission(activity)
                },
                onOpenReleaseInBrowser = { url ->
                    otaUpdater.openReleaseInBrowser(activity, url)
                },
                onSkipVersion = { release ->
                    repository.updateScheduleConfig(
                        scheduleConfig.copy(skippedUpdateTag = release.tagName)
                    )
                    otaUpdater.markReleaseSkipped(release)
                    showOtaDialog = false
                },
                onRecheck = onCheckForUpdatesNow
            )
        }
    }
}

@Composable
private fun OtaUpdateDialog(
    otaState: OtaUpdateState,
    installedVersionName: String,
    onDismiss: () -> Unit,
    onDownloadAndInstall: (GitHubReleaseInfo) -> Unit,
    onInstallOrRequestPermission: () -> Unit,
    onOpenReleaseInBrowser: (String) -> Unit,
    onSkipVersion: (GitHubReleaseInfo) -> Unit,
    onRecheck: () -> Unit
) {
    val activeRelease: GitHubReleaseInfo? = when (otaState) {
        is OtaUpdateState.UpdateAvailable -> otaState.release
        is OtaUpdateState.Downloading -> otaState.release
        is OtaUpdateState.ReadyToInstall -> otaState.release
        else -> null
    }

    val titleText = when (otaState) {
        is OtaUpdateState.UpdateAvailable -> "Update Available • ${otaState.release.tagName}"
        is OtaUpdateState.Downloading -> "Downloading ${otaState.release.tagName}"
        is OtaUpdateState.ReadyToInstall -> "Ready to Install ${otaState.release.tagName}"
        is OtaUpdateState.Error -> "Update Error"
        is OtaUpdateState.Checking -> "Checking GitHub Releases..."
        is OtaUpdateState.UpToDate -> "Up to Date"
        is OtaUpdateState.Idle -> "GitHub OTA Updates"
    }

    AlertDialog(
        onDismissRequest = {
            if (otaState !is OtaUpdateState.Downloading) {
                onDismiss()
            }
        },
        title = { Text(titleText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activeRelease != null) {
                    val assetSizeLabel = activeRelease.apkAsset?.let {
                        " • APK ${GitHubOtaUpdater.formatBytes(it.sizeBytes)}"
                    } ?: " • Web Release"
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    ) {
                        Text(
                            text = "v$installedVersionName → ${activeRelease.tagName}$assetSizeLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (activeRelease.title.isNotBlank() &&
                        !activeRelease.title.equals(activeRelease.tagName, ignoreCase = true)
                    ) {
                        Text(
                            text = activeRelease.title,
                            style = MaterialTheme.typography.titleSmall
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp, max = 180.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(10.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = activeRelease.releaseNotes.ifBlank {
                                    "New GitHub release published for FoldScape Studio."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (otaState is OtaUpdateState.Downloading) {
                        val total = otaState.totalBytes
                        val downloaded = otaState.downloadedBytes
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (total > 0L) {
                                val fraction = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                                val pct = (fraction * 100f).roundToInt()
                                LinearProgressIndicator(
                                    progress = { fraction },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Downloaded ${GitHubOtaUpdater.formatBytes(downloaded)} of ${GitHubOtaUpdater.formatBytes(total)} ($pct%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Downloaded ${GitHubOtaUpdater.formatBytes(downloaded)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (otaState is OtaUpdateState.ReadyToInstall) {
                        Text(
                            text = if (otaState.needsInstallPermission) {
                                "Allow FoldScape Studio to install app updates in Android Settings, then return to complete installation."
                            } else {
                                "APK verified and ready. Tap Install APK to launch Android's package installer."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Text(
                        text = when (otaState) {
                            is OtaUpdateState.Error -> otaState.message
                            is OtaUpdateState.UpToDate ->
                                "FoldScape Studio v$installedVersionName is up to date."
                            else -> "Checking ${GitHubOtaUpdater.GITHUB_REPO_SLUG} for releases..."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            when (otaState) {
                is OtaUpdateState.UpdateAvailable -> {
                    val release = otaState.release
                    if (release.apkAsset != null) {
                        Button(onClick = { onDownloadAndInstall(release) }) {
                            Text("Download & Install")
                        }
                    } else {
                        Button(onClick = { onOpenReleaseInBrowser(release.htmlUrl) }) {
                            Text("Open on GitHub")
                        }
                    }
                }
                is OtaUpdateState.Downloading -> {
                    Button(onClick = {}, enabled = false) {
                        Text("Downloading...")
                    }
                }
                is OtaUpdateState.ReadyToInstall -> {
                    Button(onClick = onInstallOrRequestPermission) {
                        Text(
                            if (otaState.needsInstallPermission) "Allow & Install"
                            else "Install APK"
                        )
                    }
                }
                is OtaUpdateState.Error -> {
                    Button(onClick = onRecheck) {
                        Text("Retry")
                    }
                }
                else -> {
                    Button(onClick = onDismiss) {
                        Text("OK")
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (otaState is OtaUpdateState.UpdateAvailable) {
                    TextButton(onClick = { onSkipVersion(otaState.release) }) {
                        Text("Skip Version")
                    }
                }
                if (otaState !is OtaUpdateState.Downloading) {
                    TextButton(onClick = onDismiss) {
                        Text("Later")
                    }
                }
            }
        }
    )
}

@Composable
private fun CreateCollectionDialog(
    suggestedName: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var includeSamples by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Collection") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Collection Name") },
                    placeholder = { Text(suggestedName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Preload starter sample pack",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = includeSamples,
                        onCheckedChange = { includeSamples = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.ifBlank { suggestedName }, includeSamples) }) {
                Text("Create")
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
private fun RenameCollectionDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Collection") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Collection Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Save")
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
private fun DeleteCollectionDialog(
    collection: WallpaperCollection,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete \"${collection.name}\"?") },
        text = {
            Text(
                text = "This removes the collection and its ${collection.items.size} wallpaper alignment entry/entries. Imported images unused by other collections will be cleaned up.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onConfirm) {
                Text("Delete")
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
private fun AddWallpaperSourceDialog(
    onDismiss: () -> Unit,
    onPickCloudGetContent: () -> Unit,
    onPickFilesInFiles: () -> Unit,
    onPickFolderInFiles: () -> Unit,
    onPickGallery: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Wallpapers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Select photos from pCloud Drive, the Android Files app, or your photo gallery:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SourceOptionRow(
                    icon = Icons.Default.CloudDownload,
                    title = "pCloud Drive / Cloud App",
                    subtitle = "Open pCloud (or Cloud chooser) to pick one or multiple photos from your folders",
                    onClick = onPickCloudGetContent
                )
                SourceOptionRow(
                    icon = Icons.AutoMirrored.Filled.InsertDriveFile,
                    title = "Files App — Select Images in pCloud Folder",
                    subtitle = "Browse pCloud Drive in Files, open a folder, and select photos (including uncached files)",
                    onClick = onPickFilesInFiles
                )
                SourceOptionRow(
                    icon = Icons.Default.FolderOpen,
                    title = "Files App — Connect Folder",
                    subtitle = "Connect an entire folder for providers that support directory trees",
                    onClick = onPickFolderInFiles
                )
                SourceOptionRow(
                    icon = Icons.Default.PhotoLibrary,
                    title = "Photo Gallery Picker",
                    subtitle = "Choose photos from your device gallery",
                    onClick = onPickGallery
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SourceOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioTopBar(
    foldUiState: FoldUiState,
    isExpanded: Boolean,
    hasUpdateAvailable: Boolean,
    onOpenUpdateDialog: () -> Unit,
    onRotateNow: () -> Unit,
    onAddPhotos: () -> Unit
) {
    TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_background),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = 1.45f, scaleY = 1.45f)
                    )
                    Image(
                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                        contentDescription = "FoldScape icon",
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = 1.45f, scaleY = 1.45f)
                    )
                }
                Column {
                    Text(
                        text = "FoldScape Studio",
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = "${foldUiState.posture.label} • ${foldUiState.activeScreenDimensions.resolutionLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        },
        actions = {
            if (isExpanded) {
                if (hasUpdateAvailable) {
                    FilledTonalButton(
                        onClick = onOpenUpdateDialog,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            Icons.Default.SystemUpdate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Update")
                    }
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(
                    onClick = onRotateNow,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Rotate Now")
                }
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = onAddPhotos,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.padding(end = 8.dp)
                ) {
                    Icon(
                        Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Add Photos")
                }
            } else {
                if (hasUpdateAvailable) {
                    IconButton(onClick = onOpenUpdateDialog) {
                        Icon(
                            Icons.Default.SystemUpdate,
                            contentDescription = "App Update Available",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = onRotateNow) {
                    Icon(Icons.Default.Refresh, contentDescription = "Rotate Now")
                }
                IconButton(onClick = onAddPhotos) {
                    Icon(Icons.Default.AddPhotoAlternate, contentDescription = "Add Photos")
                }
            }
        }
    )
}

@Composable
private fun LeftCollectionAndSchedulePane(
    collections: List<WallpaperCollection>,
    activeCollection: WallpaperCollection?,
    items: List<WallpaperItem>,
    selectedItemId: String?,
    scheduleConfig: RotationScheduleConfig,
    isLiveEngineActive: Boolean,
    installedVersionName: String,
    otaState: OtaUpdateState,
    isOtaBuild: Boolean,
    onConfigChange: (RotationScheduleConfig) -> Unit,
    onApplyActiveWallpaper: () -> Unit,
    onEnableLiveEngine: () -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onSelectCollection: (WallpaperCollection) -> Unit,
    onCreateCollection: () -> Unit,
    onRenameCollection: () -> Unit,
    onDeleteCollection: () -> Unit,
    onSelectItem: (WallpaperItem) -> Unit,
    onToggleEnabled: (WallpaperItem) -> Unit,
    onMoveItem: (WallpaperItem, Int) -> Unit,
    onDeleteItem: (WallpaperItem) -> Unit,
    onAddPhotos: () -> Unit,
    onPickFolder: () -> Unit,
    onSyncFolder: () -> Unit,
    onLoadSamplePack: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScheduleControlCard(
                config = scheduleConfig,
                isLiveEngineActive = isLiveEngineActive,
                installedVersionName = installedVersionName,
                otaState = otaState,
                onConfigChange = onConfigChange,
                onApplyActiveWallpaper = onApplyActiveWallpaper,
                onEnableLiveEngine = onEnableLiveEngine,
                onCheckForUpdatesNow = onCheckForUpdatesNow,
                onOpenUpdateDialog = onOpenUpdateDialog,
                isOtaBuild = isOtaBuild
            )
        }
        item {
            CollectionsSwitcherCard(
                collections = collections,
                activeCollectionId = scheduleConfig.activeCollectionId,
                onSelectCollection = onSelectCollection,
                onCreateCollection = onCreateCollection,
                onRenameCollection = onRenameCollection,
                onDeleteCollection = onDeleteCollection
            )
        }
        item {
            CollectionActionHeader(
                itemCount = items.size,
                connectedFolderName = scheduleConfig.connectedFolderName,
                onAddPhotos = onAddPhotos,
                onPickFolder = onPickFolder,
                onSyncFolder = onSyncFolder,
                onLoadSamplePack = onLoadSamplePack,
                modifier = Modifier.padding(top = 4.dp),
                collectionName = activeCollection?.name
            )
        }
        itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
            WallpaperCollectionCard(
                item = item,
                index = idx,
                totalCount = items.size,
                isSelected = item.id == selectedItemId,
                isActiveOnDevice = item.id == scheduleConfig.currentWallpaperId,
                onSelect = { onSelectItem(item) },
                onToggleEnabled = { onToggleEnabled(item) },
                onMoveUp = { onMoveItem(item, -1) },
                onMoveDown = { onMoveItem(item, 1) },
                onDelete = { onDeleteItem(item) }
            )
        }
    }
}

@Composable
private fun TabletopStudioLayout(
    foldUiState: FoldUiState,
    collections: List<WallpaperCollection>,
    activeCollection: WallpaperCollection?,
    items: List<WallpaperItem>,
    selectedItem: WallpaperItem?,
    scheduleConfig: RotationScheduleConfig,
    isLiveEngineActive: Boolean,
    installedVersionName: String,
    otaState: OtaUpdateState,
    isOtaBuild: Boolean,
    editingTarget: FoldDisplayTarget,
    showRuleOfThirds: Boolean,
    showHomeOverlay: Boolean,
    onSelectTarget: (FoldDisplayTarget) -> Unit,
    onAlignmentChange: (WallpaperItem, FoldDisplayTarget, PictureAlignment) -> Unit,
    onToggleSeparate: (WallpaperItem, Boolean) -> Unit,
    onCopyCoverToMain: (WallpaperItem) -> Unit,
    onCopyMainToCover: (WallpaperItem) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHomeOverlay: () -> Unit,
    onApplyItem: (WallpaperItem) -> Unit,
    onConfigChange: (RotationScheduleConfig) -> Unit,
    onEnableLiveEngine: () -> Unit,
    onCheckForUpdatesNow: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onSelectCollection: (WallpaperCollection) -> Unit,
    onCreateCollection: () -> Unit,
    onRenameCollection: () -> Unit,
    onDeleteCollection: () -> Unit,
    onSelectItem: (WallpaperItem) -> Unit,
    onToggleItemEnabled: (WallpaperItem) -> Unit,
    onMoveItem: (WallpaperItem, Int) -> Unit,
    onDeleteItem: (WallpaperItem) -> Unit,
    onAddPhotos: () -> Unit,
    onPickFolder: () -> Unit,
    onSyncFolder: () -> Unit,
    onLoadSamplePack: () -> Unit
) {
    var bottomTab by rememberSaveable { mutableStateOf(CompactTab.STUDIO) }
    val loadedImage = rememberLoadedPreviewImage(selectedItem?.uriString)
    val coverDims = scheduleConfig.dimensionsFor(FoldDisplayTarget.COVER_SCREEN)
    val mainDims = scheduleConfig.dimensionsFor(FoldDisplayTarget.MAIN_UNFOLDED)
    val hingeSpacerHeight = foldUiState.hingeBoundsDp?.let {
        (it.bottom - it.top).coerceIn(8f, 32f).dp
    } ?: 12.dp

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(0.46f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (selectedItem != null) {
                ProportionalPreviewStage(
                    previewDisplayMode = PreviewDisplayMode.SIDE_BY_SIDE,
                    item = selectedItem,
                    coverDims = coverDims,
                    mainDims = mainDims,
                    loadedImage = loadedImage,
                    editingTarget = editingTarget,
                    showRuleOfThirds = showRuleOfThirds,
                    showHomeOverlay = showHomeOverlay,
                    onSelectTarget = onSelectTarget,
                    onAlignmentChange = onAlignmentChange,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        HorizontalDivider(
            thickness = hingeSpacerHeight / 3,
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Column(modifier = Modifier.weight(0.54f).fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactTab.entries.forEach { tab ->
                    FilterChip(
                        selected = bottomTab == tab,
                        onClick = { bottomTab = tab },
                        label = { Text(tab.label) }
                    )
                }
            }

            when (bottomTab) {
                CompactTab.STUDIO -> {
                    if (selectedItem != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            StudioImageNavigatorCard(
                                items = items,
                                selectedItem = selectedItem,
                                onSelectItem = onSelectItem
                            )
                            AlignmentControlsPanel(
                                item = selectedItem,
                                editingTarget = editingTarget,
                                showRuleOfThirds = showRuleOfThirds,
                                showHomeOverlay = showHomeOverlay,
                                onSelectTarget = onSelectTarget,
                                onToggleGrid = onToggleGrid,
                                onToggleHomeOverlay = onToggleHomeOverlay,
                                onAlignmentChange = onAlignmentChange,
                                onToggleSeparate = onToggleSeparate,
                                onCopyCoverToMain = onCopyCoverToMain,
                                onCopyMainToCover = onCopyMainToCover,
                                onApplyThisPicture = { onApplyItem(selectedItem) }
                            )
                        }
                    }
                }
                CompactTab.COLLECTION -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            CollectionsSwitcherCard(
                                collections = collections,
                                activeCollectionId = scheduleConfig.activeCollectionId,
                                onSelectCollection = onSelectCollection,
                                onCreateCollection = onCreateCollection,
                                onRenameCollection = onRenameCollection,
                                onDeleteCollection = onDeleteCollection
                            )
                        }
                        item {
                            CollectionActionHeader(
                                itemCount = items.size,
                                connectedFolderName = scheduleConfig.connectedFolderName,
                                onAddPhotos = onAddPhotos,
                                onPickFolder = onPickFolder,
                                onSyncFolder = onSyncFolder,
                                onLoadSamplePack = onLoadSamplePack,
                                collectionName = activeCollection?.name
                            )
                        }
                        itemsIndexed(items, key = { _, it -> it.id }) { idx, item ->
                            WallpaperCollectionCard(
                                item = item,
                                index = idx,
                                totalCount = items.size,
                                isSelected = item.id == selectedItem?.id,
                                isActiveOnDevice = item.id == scheduleConfig.currentWallpaperId,
                                onSelect = { onSelectItem(item) },
                                onToggleEnabled = { onToggleItemEnabled(item) },
                                onMoveUp = { onMoveItem(item, -1) },
                                onMoveDown = { onMoveItem(item, 1) },
                                onDelete = { onDeleteItem(item) }
                            )
                        }
                    }
                }
                CompactTab.SCHEDULE -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                    ) {
                        ScheduleControlCard(
                            config = scheduleConfig,
                            isLiveEngineActive = isLiveEngineActive,
                            installedVersionName = installedVersionName,
                            otaState = otaState,
                            isOtaBuild = isOtaBuild,
                            onConfigChange = onConfigChange,
                            onApplyActiveWallpaper = {
                                selectedItem?.let(onApplyItem)
                            },
                            onEnableLiveEngine = onEnableLiveEngine,
                            onCheckForUpdatesNow = onCheckForUpdatesNow,
                            onOpenUpdateDialog = onOpenUpdateDialog
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlignmentStudioPane(
    items: List<WallpaperItem>,
    item: WallpaperItem?,
    scheduleConfig: RotationScheduleConfig,
    editingTarget: FoldDisplayTarget,
    previewDisplayMode: PreviewDisplayMode,
    showRuleOfThirds: Boolean,
    showHomeOverlay: Boolean,
    onSelectItem: (WallpaperItem) -> Unit,
    onSelectTarget: (FoldDisplayTarget) -> Unit,
    onSelectPreviewMode: (PreviewDisplayMode) -> Unit,
    onSelectDimensionProfile: (DeviceDimensionProfile) -> Unit,
    onDetectNow: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHomeOverlay: () -> Unit,
    onAlignmentChange: (WallpaperItem, FoldDisplayTarget, PictureAlignment) -> Unit,
    onToggleSeparate: (WallpaperItem, Boolean) -> Unit,
    onCopyCoverToMain: (WallpaperItem) -> Unit,
    onCopyMainToCover: (WallpaperItem) -> Unit,
    onApplyThisPicture: (WallpaperItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (item == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Add or select a photo to customize its Galaxy Z Fold 8 alignment.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val loadedImage = rememberLoadedPreviewImage(item.uriString)
    val coverDims = scheduleConfig.dimensionsFor(FoldDisplayTarget.COVER_SCREEN)
    val mainDims = scheduleConfig.dimensionsFor(FoldDisplayTarget.MAIN_UNFOLDED)
    val effectiveTarget = if (item.separateFoldAlignments) {
        editingTarget
    } else {
        FoldDisplayTarget.COVER_SCREEN
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StudioImageNavigatorCard(
            items = items,
            selectedItem = item,
            onSelectItem = onSelectItem
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Drag to pan and pinch to zoom directly on each screen preview",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { onApplyThisPicture(item) },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    Icons.Default.Wallpaper,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Apply This Picture")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PreviewDisplayMode.entries.forEach { mode ->
                FilterChip(
                    selected = previewDisplayMode == mode,
                    onClick = {
                        onSelectPreviewMode(mode)
                        when (mode) {
                            PreviewDisplayMode.COVER_ONLY ->
                                onSelectTarget(FoldDisplayTarget.COVER_SCREEN)
                            PreviewDisplayMode.MAIN_ONLY ->
                                onSelectTarget(FoldDisplayTarget.MAIN_UNFOLDED)
                            PreviewDisplayMode.SIDE_BY_SIDE -> Unit
                        }
                    },
                    label = {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Preview Dimensions",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DeviceDimensionProfile.entries.forEach { profile ->
                    FilterChip(
                        selected = scheduleConfig.dimensionProfile == profile,
                        onClick = { onSelectDimensionProfile(profile) },
                        label = { Text(profile.label) }
                    )
                }
                TextButton(onClick = onDetectNow) {
                    Icon(
                        Icons.Default.AspectRatio,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Detect Now")
                }
            }
            Text(
                text = "Cover: ${coverDims.resolutionLabel} (${coverDims.aspectLabel}) • Main: ${mainDims.resolutionLabel} (${mainDims.aspectLabel})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            ProportionalPreviewStage(
                previewDisplayMode = previewDisplayMode,
                item = item,
                coverDims = coverDims,
                mainDims = mainDims,
                loadedImage = loadedImage,
                editingTarget = editingTarget,
                showRuleOfThirds = showRuleOfThirds,
                showHomeOverlay = showHomeOverlay,
                onSelectTarget = onSelectTarget,
                onAlignmentChange = onAlignmentChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 260.dp, max = 350.dp)
                    .padding(14.dp)
            )
        }

        AlignmentControlsPanel(
            item = item,
            editingTarget = effectiveTarget,
            showRuleOfThirds = showRuleOfThirds,
            showHomeOverlay = showHomeOverlay,
            onSelectTarget = onSelectTarget,
            onToggleGrid = onToggleGrid,
            onToggleHomeOverlay = onToggleHomeOverlay,
            onAlignmentChange = onAlignmentChange,
            onToggleSeparate = onToggleSeparate,
            onCopyCoverToMain = onCopyCoverToMain,
            onCopyMainToCover = onCopyMainToCover,
            onApplyThisPicture = { onApplyThisPicture(item) }
        )
    }
}

@Composable
private fun ProportionalPreviewStage(
    previewDisplayMode: PreviewDisplayMode,
    item: WallpaperItem,
    coverDims: ScreenDimensions,
    mainDims: ScreenDimensions,
    loadedImage: ImageBitmap?,
    editingTarget: FoldDisplayTarget,
    showRuleOfThirds: Boolean,
    showHomeOverlay: Boolean,
    onSelectTarget: (FoldDisplayTarget) -> Unit,
    onAlignmentChange: (WallpaperItem, FoldDisplayTarget, PictureAlignment) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val headerReserve = 42.dp
        val maxFrameH = (maxHeight - headerReserve).coerceAtLeast(100.dp)
        val gap = 16.dp
        val bezelPaddingAllowance = 12.dp

        when (previewDisplayMode) {
            PreviewDisplayMode.SIDE_BY_SIDE -> {
                val maxCombinedW = (maxWidth - gap - bezelPaddingAllowance * 2).coerceAtLeast(120.dp)
                val totalAspect = coverDims.aspectRatio + mainDims.aspectRatio
                val sharedFrameHeight = minOf(maxFrameH, maxCombinedW / totalAspect)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom
                ) {
                    FoldBezelPreview(
                        target = FoldDisplayTarget.COVER_SCREEN,
                        screenDimensions = coverDims,
                        image = loadedImage,
                        alignment = item.alignmentFor(FoldDisplayTarget.COVER_SCREEN),
                        isEditingTarget = !item.separateFoldAlignments ||
                            editingTarget == FoldDisplayTarget.COVER_SCREEN,
                        showRuleOfThirds = showRuleOfThirds,
                        showHomeOverlay = showHomeOverlay,
                        onSelectTarget = {
                            onSelectTarget(FoldDisplayTarget.COVER_SCREEN)
                        },
                        onAlignmentGestureChange = { updated ->
                            onAlignmentChange(
                                item,
                                FoldDisplayTarget.COVER_SCREEN,
                                updated
                            )
                        },
                        frameHeight = sharedFrameHeight
                    )
                    FoldBezelPreview(
                        target = FoldDisplayTarget.MAIN_UNFOLDED,
                        screenDimensions = mainDims,
                        image = loadedImage,
                        alignment = item.alignmentFor(FoldDisplayTarget.MAIN_UNFOLDED),
                        isEditingTarget = !item.separateFoldAlignments ||
                            editingTarget == FoldDisplayTarget.MAIN_UNFOLDED,
                        showRuleOfThirds = showRuleOfThirds,
                        showHomeOverlay = showHomeOverlay,
                        onSelectTarget = {
                            onSelectTarget(FoldDisplayTarget.MAIN_UNFOLDED)
                        },
                        onAlignmentGestureChange = { updated ->
                            onAlignmentChange(
                                item,
                                FoldDisplayTarget.MAIN_UNFOLDED,
                                updated
                            )
                        },
                        frameHeight = sharedFrameHeight
                    )
                }
            }
            PreviewDisplayMode.COVER_ONLY -> {
                val singleFrameHeight = minOf(
                    maxFrameH,
                    (maxWidth - bezelPaddingAllowance).coerceAtLeast(100.dp) / coverDims.aspectRatio
                )
                FoldBezelPreview(
                    target = FoldDisplayTarget.COVER_SCREEN,
                    screenDimensions = coverDims,
                    image = loadedImage,
                    alignment = item.alignmentFor(FoldDisplayTarget.COVER_SCREEN),
                    isEditingTarget = true,
                    showRuleOfThirds = showRuleOfThirds,
                    showHomeOverlay = showHomeOverlay,
                    onSelectTarget = { onSelectTarget(FoldDisplayTarget.COVER_SCREEN) },
                    onAlignmentGestureChange = { updated ->
                        onAlignmentChange(item, FoldDisplayTarget.COVER_SCREEN, updated)
                    },
                    frameHeight = singleFrameHeight
                )
            }
            PreviewDisplayMode.MAIN_ONLY -> {
                val singleFrameHeight = minOf(
                    maxFrameH,
                    (maxWidth - bezelPaddingAllowance).coerceAtLeast(100.dp) / mainDims.aspectRatio
                )
                FoldBezelPreview(
                    target = FoldDisplayTarget.MAIN_UNFOLDED,
                    screenDimensions = mainDims,
                    image = loadedImage,
                    alignment = item.alignmentFor(FoldDisplayTarget.MAIN_UNFOLDED),
                    isEditingTarget = true,
                    showRuleOfThirds = showRuleOfThirds,
                    showHomeOverlay = showHomeOverlay,
                    onSelectTarget = { onSelectTarget(FoldDisplayTarget.MAIN_UNFOLDED) },
                    onAlignmentGestureChange = { updated ->
                        onAlignmentChange(item, FoldDisplayTarget.MAIN_UNFOLDED, updated)
                    },
                    frameHeight = singleFrameHeight
                )
            }
        }
    }
}

@Composable
private fun StudioImageNavigatorCard(
    items: List<WallpaperItem>,
    selectedItem: WallpaperItem,
    onSelectItem: (WallpaperItem) -> Unit
) {
    val currentIndex = items.indexOfFirst { it.id == selectedItem.id }.coerceAtLeast(0)
    val canStep = items.size > 1

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        navigateAdjacentWallpaper(items, selectedItem.id, -1)?.let(onSelectItem)
                    },
                    enabled = canStep,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous picture",
                        modifier = Modifier.size(18.dp)
                    )
                    Text("Prev")
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (selectedItem.hasCustomAlignment) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    ) {
                        val badgeSuffix = if (selectedItem.hasCustomAlignment) " • Aligned" else ""
                        Text(
                            text = "Picture ${currentIndex + 1} of ${items.size}$badgeSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selectedItem.hasCustomAlignment) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = selectedItem.title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                FilledTonalButton(
                    onClick = {
                        navigateAdjacentWallpaper(items, selectedItem.id, +1)?.let(onSelectItem)
                    },
                    enabled = canStep,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Next")
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next picture",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (canStep) {
                val listState = rememberLazyListState()
                LaunchedEffect(selectedItem.id, items.size) {
                    listState.animateScrollToItem((currentIndex - 1).coerceAtLeast(0))
                }
                LazyRow(
                    state = listState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(items, key = { _, it -> it.id }) { idx, candidate ->
                        val isSelected = candidate.id == selectedItem.id
                        val thumb = rememberThumbnailBitmap(candidate.uriString, maxDimension = 180)
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.Black)
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onSelectItem(candidate) }
                                .alpha(if (candidate.enabled) 1f else 0.5f)
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = candidate.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(3.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                            if (candidate.hasCustomAlignment) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .border(1.dp, Color.White, CircleShape)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlignmentControlsPanel(
    item: WallpaperItem,
    editingTarget: FoldDisplayTarget,
    showRuleOfThirds: Boolean,
    showHomeOverlay: Boolean,
    onSelectTarget: (FoldDisplayTarget) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleHomeOverlay: () -> Unit,
    onAlignmentChange: (WallpaperItem, FoldDisplayTarget, PictureAlignment) -> Unit,
    onToggleSeparate: (WallpaperItem, Boolean) -> Unit,
    onCopyCoverToMain: (WallpaperItem) -> Unit,
    onCopyMainToCover: (WallpaperItem) -> Unit,
    onApplyThisPicture: () -> Unit
) {
    val activeTarget = if (item.separateFoldAlignments) {
        editingTarget
    } else {
        FoldDisplayTarget.COVER_SCREEN
    }
    val alignment = item.alignmentFor(activeTarget)

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = showRuleOfThirds,
                    onClick = onToggleGrid,
                    leadingIcon = {
                        Icon(
                            Icons.Default.GridOn,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Thirds Grid") }
                )
                FilterChip(
                    selected = showHomeOverlay,
                    onClick = onToggleHomeOverlay,
                    leadingIcon = {
                        Icon(
                            Icons.Default.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Clock & Dock") }
                )
                TextButton(
                    onClick = {
                        onAlignmentChange(item, activeTarget, alignment.resetToCenter())
                    }
                ) {
                    Icon(
                        Icons.Default.RestartAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Center / Reset Pan & Zoom")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Independent Cover & Main Alignment Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Independent Cover & Main Alignments",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = if (item.separateFoldAlignments) {
                            "Separate crops for folded 21.5:9 & unfolded 10:9 landscape displays"
                        } else {
                            "Single shared crop across Cover and Main displays"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = item.separateFoldAlignments,
                    onCheckedChange = { onToggleSeparate(item, it) }
                )
            }

            if (item.separateFoldAlignments) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTarget == FoldDisplayTarget.COVER_SCREEN,
                        onClick = { onSelectTarget(FoldDisplayTarget.COVER_SCREEN) },
                        label = { Text("Editing Cover") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTarget == FoldDisplayTarget.MAIN_UNFOLDED,
                        onClick = { onSelectTarget(FoldDisplayTarget.MAIN_UNFOLDED) },
                        label = { Text("Editing Main") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopyCoverToMain(item) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Cover → Main", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { onCopyMainToCover(item) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Main → Cover", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Fill vs. Center Framing Option
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Framing Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScaleMode.entries.forEach { mode ->
                        val selected = alignment.scaleMode == mode
                        FilledTonalButton(
                            onClick = {
                                onAlignmentChange(
                                    item,
                                    activeTarget,
                                    alignment.copy(scaleMode = mode)
                                )
                            },
                            border = if (selected) {
                                BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            } else null,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (mode == ScaleMode.FILL) {
                                    Icons.Default.FitScreen
                                } else {
                                    Icons.Default.CenterFocusStrong
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(mode.label)
                        }
                    }
                }
                Text(
                    text = alignment.scaleMode.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Interactive Pan & Zoom Fine-Tuning Sliders
            AlignmentSliderRow(
                label = "Horizontal Pan",
                valueText = "${(alignment.effectiveBiasX * 100f).roundToInt()}%",
                value = alignment.effectiveBiasX,
                valueRange = -1f..1f,
                onValueChange = { v ->
                    onAlignmentChange(
                        item,
                        activeTarget,
                        alignment.copy(horizontalBias = v, panOffsetX = 0f)
                    )
                }
            )
            AlignmentSliderRow(
                label = "Vertical Pan",
                valueText = "${(alignment.effectiveBiasY * 100f).roundToInt()}%",
                value = alignment.effectiveBiasY,
                valueRange = -1f..1f,
                onValueChange = { v ->
                    onAlignmentChange(
                        item,
                        activeTarget,
                        alignment.copy(verticalBias = v, panOffsetY = 0f)
                    )
                }
            )
            AlignmentSliderRow(
                label = "Zoom",
                valueText = String.format(Locale.US, "%.2fx", alignment.clampedZoom),
                value = alignment.clampedZoom,
                valueRange = 0.5f..4.0f,
                onValueChange = { v ->
                    onAlignmentChange(item, activeTarget, alignment.copy(zoom = v))
                }
            )
            AlignmentSliderRow(
                label = "Dim Scrim",
                valueText = "${(alignment.clampedDim * 100f).roundToInt()}%",
                value = alignment.clampedDim,
                valueRange = 0f..0.6f,
                onValueChange = { v ->
                    onAlignmentChange(item, activeTarget, alignment.copy(dimOverlay = v))
                }
            )

            Button(
                onClick = onApplyThisPicture,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    Icons.Default.Wallpaper,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Apply This Picture (${activeTarget.shortLabel})")
            }
        }
    }
}

@Composable
private fun AlignmentSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.height(28.dp)
        )
    }
}
