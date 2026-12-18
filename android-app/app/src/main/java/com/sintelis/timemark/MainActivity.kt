package com.sintelis.timemark

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sintelis.timemark.data.AssetCatalogRepository
import com.sintelis.timemark.data.PhotoStorageManager
import com.sintelis.timemark.data.SessionStore
import com.sintelis.timemark.data.WatermarkLogoStore
import com.sintelis.timemark.domain.CameraLocationPolicy
import com.sintelis.timemark.domain.PhotoSlot
import com.sintelis.timemark.domain.SavedAddress
import com.sintelis.timemark.domain.ScheduleCalculator
import com.sintelis.timemark.domain.ScheduleRow
import com.sintelis.timemark.domain.SessionState
import com.sintelis.timemark.location.LocationController
import com.sintelis.timemark.ui.AddRowDialog
import com.sintelis.timemark.ui.AddressDraft
import com.sintelis.timemark.ui.BrandEditDialog
import com.sintelis.timemark.ui.CameraCaptureScreen
import com.sintelis.timemark.ui.CameraMode
import com.sintelis.timemark.ui.LocationAvailability
import com.sintelis.timemark.ui.PhotoPreviewDialog
import com.sintelis.timemark.ui.RowEditDialog
import com.sintelis.timemark.ui.ScheduleGridScreen
import com.sintelis.timemark.ui.SettingsScreen
import com.sintelis.timemark.ui.SurfaceDark
import com.sintelis.timemark.ui.TemplateEditor
import com.sintelis.timemark.ui.TemplateDraft
import com.sintelis.timemark.ui.TemplatePage
import com.sintelis.timemark.ui.TimemarkTheme
import com.sintelis.timemark.ui.showAndroidDatePicker
import com.sintelis.timemark.ui.showAndroidTimePicker
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TimemarkTheme {
                TimemarkAppRoot()
            }
        }
    }
}

private enum class MainTab { DIRECT, SCHEDULE, SETTINGS }

private data class ActiveCameraTarget(
    val rowId: String? = null,
    val slot: PhotoSlot = PhotoSlot.ZERO,
    val isInspection: Boolean = false,
    val inspectionIndex: Int? = null
)

private sealed interface PreviewTarget {
    data class TimedSlot(val rowId: String, val slot: PhotoSlot) : PreviewTarget
    data class InspectionPhoto(val rowId: String, val index: Int) : PreviewTarget
}

@Composable
private fun TimemarkAppRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val catalogRepo = remember { AssetCatalogRepository(context) }
    val sessionStore = remember { SessionStore(context) }
    val storageManager = remember { PhotoStorageManager(context) }
    val locationController = remember { LocationController(context) }

    var catalog by remember { mutableStateOf(catalogRepo.loadCatalog()) }
    var isCustomCatalog by remember { mutableStateOf(catalogRepo.isUsingCustomCatalog()) }
    var session by remember { mutableStateOf(sessionStore.load()) }

    var currentTab by remember { mutableStateOf(MainTab.SCHEDULE) }
    var activeCamera by remember { mutableStateOf<ActiveCameraTarget?>(null) }
    /** Baris yang harus jadi fokus grid setelah foto diambil (semua aset & mode). */
    var focusRowId by remember { mutableStateOf<String?>(null) }
    /** State grid di-hoist agar tidak reset saat kamera membuka/menutup layar. */
    val scheduleListState = rememberLazyListState()

    var showAddRowDialog by remember { mutableStateOf(false) }
    var templateDraft by remember { mutableStateOf<TemplateDraft?>(null) }
    var templatePage by remember { mutableStateOf(TemplatePage.OVERVIEW) }
    var templateGeneration by remember { mutableStateOf(0) }
    var loadingLogo by remember { mutableStateOf(false) }
    var lastDeviceFix by remember { mutableStateOf<Location?>(null) }
    var cameraOpenedAtNanos by remember { mutableStateOf<Long?>(null) }
    var locationPermissionGranted by remember { mutableStateOf(locationController.hasLocationPermission()) }
    var locationEnabledNow by remember { mutableStateOf(locationController.isLocationEnabled()) }
    var locationApproximate by remember { mutableStateOf(locationController.isApproximateLocation()) }
    val cameraActiveState = rememberUpdatedState(activeCamera != null || currentTab == MainTab.DIRECT)
    var lastAddressAttempt by remember { mutableStateOf<Long?>(null) }
    var resolvedAddressPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var addressJob by remember { mutableStateOf<Job?>(null) }
    var refreshJob by remember { mutableStateOf<Job?>(null) }
    var refreshAfterPermission by remember { mutableStateOf(false) }
    var showBrandDialog by remember { mutableStateOf(false) }
    var editingRow by remember { mutableStateOf<ScheduleRow?>(null) }
    var previewTarget by remember { mutableStateOf<PreviewTarget?>(null) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    fun updateSession(newState: SessionState) {
        session = newState
        sessionStore.save(newState)
    }

    fun refreshLocationFlags() {
        locationPermissionGranted = locationController.hasLocationPermission()
        locationEnabledNow = locationController.isLocationEnabled()
        locationApproximate = locationController.isApproximateLocation()
    }

    fun openTemplateEditor(page: TemplatePage = TemplatePage.OVERVIEW) {
        val location = session.location
        templateDraft = TemplateDraft(
            address = AddressDraft(
                isManual = location.isAddressManual,
                value = if (location.isAddressManual) SavedAddress(location.addressLine1, location.addressLine2) else SavedAddress("", ""),
                visible = session.watermarkConfig.showAddress,
                favorites = session.watermarkConfig.favoriteAddresses
            ),
            config = session.watermarkConfig
        )
        templateGeneration++
        templatePage = page
    }

    fun updateDraftLogo(fileName: String?) {
        val draft = templateDraft ?: return
        val previous = draft.config.logoFileName
        templateDraft = draft.copy(config = draft.config.copy(logoFileName = fileName, showLogo = true))
        if (previous != null && previous != fileName && previous != session.watermarkConfig.logoFileName) {
            WatermarkLogoStore.discard(context, previous)
        }
    }

    fun closeTemplateEditor() {
        val fileName = templateDraft?.config?.logoFileName
        templateDraft = null
        if (fileName != session.watermarkConfig.logoFileName) WatermarkLogoStore.discard(context, fileName)
    }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && templateDraft != null && !loadingLogo) {
            val generation = templateGeneration
            loadingLogo = true
            scope.launch {
                var imported: String? = null
                try {
                    withContext(Dispatchers.IO) { imported = WatermarkLogoStore.import(context, uri) }
                    if (templateDraft != null && templateGeneration == generation) {
                        updateDraftLogo(imported)
                        imported = null
                    }
                } catch (error: Exception) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    Toast.makeText(context, "Gambar logo tidak dapat dibaca", Toast.LENGTH_SHORT).show()
                } finally {
                    withContext(NonCancellable + Dispatchers.IO) { WatermarkLogoStore.discard(context, imported) }
                    loadingLogo = false
                }
            }
        }
    }

    /** Hapus foto (internal + MediaStore) di IO thread tanpa menahan UI. Asli dijaga. */
    fun deletePhotoSafe(rowId: String, photo: com.sintelis.timemark.domain.CapturedSlotPhoto) {
        if (ScheduleCalculator.isPhotoUsedElsewhere(session, rowId, photo)) return
        val deleteOriginal = !ScheduleCalculator.isOriginalUsedElsewhere(session, rowId, photo)
        scope.launch(Dispatchers.IO) {
            storageManager.deleteCapturedPhoto(photo, deleteOriginal = deleteOriginal)
        }
    }

    /**
     * Simpan jadwal baru, lalu sesuaikan ulang watermark foto yang sudah ada
     * (hanya foto yang punya berkas asli tertaut).
     */
    fun commitRows(
        newRows: List<ScheduleRow>,
        newWorkDateIso: String = session.workDateIso,
        globalStartMinuteOfDay: Int = session.globalStartMinuteOfDay
    ) {
        val changed = ScheduleCalculator.rechainRows(newRows, globalStartMinuteOfDay)
        val relocated = storageManager.relocateRowsIfFolderChanged(
            workDateIso = newWorkDateIso,
            oldRows = session.rows,
            newRows = changed
        )
        val chained = changed.map { row -> relocated.firstOrNull { it.rowId == row.rowId } ?: row }
        val base = session.copy(
            workDateIso = newWorkDateIso,
            globalStartMinuteOfDay = globalStartMinuteOfDay,
            rows = chained
        )
        updateSession(base)
        if (chained.none { it.photos.isNotEmpty() }) return
        scope.launch {
            val (updatedRows, count) = withContext(Dispatchers.IO) {
                storageManager.restampPhotosForSchedule(
                    workDateIso = newWorkDateIso,
                    rows = chained,
                    config = base.watermarkConfig
                )
            }
            if (count > 0) {
                updateSession(base.copy(rows = updatedRows, location = session.location, watermarkConfig = session.watermarkConfig))
                Toast.makeText(
                    context,
                    "$count foto disesuaikan ke jam baru",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun resolveAddress(lat: Double, lng: Double) {
        addressJob?.cancel()
        lastAddressAttempt = SystemClock.elapsedRealtime()
        addressJob = scope.launch {
            val resolved = locationController.reverseGeocode(lat, lng) ?: run {
                delay(15_000L)
                lastAddressAttempt = SystemClock.elapsedRealtime()
                locationController.reverseGeocode(lat, lng)
            } ?: return@launch
            val latest = session.location
            val matchesPoint = latest.latitude != null && latest.longitude != null &&
                CameraLocationPolicy.distanceMeters(latest.latitude, latest.longitude, lat, lng) <
                CameraLocationPolicy.ADDRESS_LOOKUP_DISTANCE_M
            if (!latest.isAddressManual && matchesPoint) {
                resolvedAddressPoint = lat to lng
                session = session.copy(location = latest.copy(addressLine1 = resolved.first, addressLine2 = resolved.second))
            }
        }
    }

    fun applyDeviceFix(fix: Location, force: Boolean = false) {
        val current = session.location
        if (!fix.latitude.isFinite() || !fix.longitude.isFinite() ||
            fix.latitude !in -90.0..90.0 || fix.longitude !in -180.0..180.0
        ) return
        if (fix.elapsedRealtimeNanos < (lastDeviceFix?.elapsedRealtimeNanos ?: 0L)) return
        lastDeviceFix = fix
        locationEnabledNow = true
        val now = SystemClock.elapsedRealtime()
        val canRetryAddress = current.addressLine1.isBlank() && current.addressLine2.isBlank() &&
            addressJob?.isActive != true && (lastAddressAttempt?.let { now - it >= 15_000L } ?: true)
        val result = CameraLocationPolicy.applyFix(
            current = current,
            latitude = fix.latitude,
            longitude = fix.longitude,
            accuracyMeters = fix.accuracy.takeIf { fix.hasAccuracy() },
            addressPoint = resolvedAddressPoint,
            canRetryAddress = canRetryAddress,
            force = force
        )
        if (result.location == current && !result.resolveAddress) return
        session = session.copy(location = result.location)
        if (result.resolveAddress) resolveAddress(fix.latitude, fix.longitude)
    }

    fun locationUnavailable() {
        addressJob?.cancel()
        lastDeviceFix = null
        lastAddressAttempt = null
        refreshLocationFlags()
        session = session.copy(location = session.location.withoutDeviceFix())
    }

    fun requestFreshFix() {
        refreshJob?.cancel()
        if (!locationController.isLocationEnabled()) {
            locationUnavailable()
            Toast.makeText(context, "Aktifkan lokasi perangkat", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(context, "Memperbarui GPS perangkat...", Toast.LENGTH_SHORT).show()
        val requestedAtNanos = SystemClock.elapsedRealtimeNanos()
        if (cameraActiveState.value) {
            // Saat kamera aktif, listener kamera sudah berjalan; tunggu fix baru dari listener itu.
            refreshJob = scope.launch {
                try {
                    val fresh = withTimeoutOrNull(20_000L) {
                        snapshotFlow { lastDeviceFix?.elapsedRealtimeNanos ?: 0L }.first { it > requestedAtNanos }
                    }
                    if (fresh == null) {
                        Toast.makeText(context, "GPS belum mendapatkan posisi baru", Toast.LENGTH_SHORT).show()
                    }
                } finally {
                    if (refreshJob === coroutineContext[Job]) refreshJob = null
                }
            }
            return
        }
        refreshJob = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val fix = locationController.requestFreshLocation()
                if (fix != null) {
                    applyDeviceFix(lastDeviceFix?.takeIf { it.elapsedRealtimeNanos > fix.elapsedRealtimeNanos } ?: fix, force = true)
                } else {
                    Toast.makeText(context, "GPS belum mendapatkan posisi baru", Toast.LENGTH_SHORT).show()
                }
            } finally {
                if (refreshJob === coroutineContext[Job]) refreshJob = null
            }
        }
        refreshJob?.start()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val locGranted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            locationController.hasLocationPermission()
        val shouldRefresh = refreshAfterPermission
        refreshAfterPermission = false
        refreshLocationFlags()
            if (locGranted) {
            if (cameraActiveState.value) {
                cameraOpenedAtNanos = locationController.startCameraUpdates(::locationUnavailable) { applyDeviceFix(it) }
            } else {
                locationController.startUpdates(::locationUnavailable) { applyDeviceFix(it) }
            }
            if (shouldRefresh) requestFreshFix()
        } else if (shouldRefresh) {
            Toast.makeText(context, "Izin lokasi diperlukan untuk mengambil GPS", Toast.LENGTH_SHORT).show()
        }
    }

    fun refreshLocationFromGps() {
        if (locationController.hasLocationPermission()) {
            requestFreshFix()
        } else {
            refreshAfterPermission = true
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val loaded = catalogRepo.importCatalogFromUri(uri)
            catalog = loaded
            isCustomCatalog = true
            Toast.makeText(context, "Berhasil import ${loaded.aset.size} aset", Toast.LENGTH_SHORT).show()
        }.onFailure { err ->
            Toast.makeText(context, "Gagal import JSON: ${err.message}", Toast.LENGTH_LONG).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    refreshLocationFlags()
                    if (!locationController.hasLocationPermission() || !locationController.isLocationEnabled()) {
                        locationUnavailable()
                    }
                    if (cameraActiveState.value) {
                        cameraOpenedAtNanos = locationController.startCameraUpdates(::locationUnavailable) { applyDeviceFix(it) }
                    } else {
                        locationController.startUpdates(::locationUnavailable) { applyDeviceFix(it) }
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    locationController.stopUpdates()
                    cameraOpenedAtNanos = null
                    refreshJob?.cancel()
                    addressJob?.cancel()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        val needed = buildList {
            if (!hasCameraPermission) add(Manifest.permission.CAMERA)
            if (!locationController.hasLocationPermission()) {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
            }
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            locationController.stopUpdates()
        }
    }

    val isCameraActive = activeCamera != null || currentTab == MainTab.DIRECT
    DisposableEffect(isCameraActive) {
        if (isCameraActive) {
            refreshJob?.cancel()
            cameraOpenedAtNanos = locationController.startCameraUpdates(::locationUnavailable) { applyDeviceFix(it) }
        } else {
            locationController.stopCameraUpdates()
            cameraOpenedAtNanos = null
        }
        onDispose {
            if (isCameraActive) {
                locationController.stopCameraUpdates()
                cameraOpenedAtNanos = null
            }
        }
    }
    val locationAvailability = when {
        !locationPermissionGranted -> LocationAvailability.PERMISSION_DENIED
        !locationEnabledNow -> LocationAvailability.DISABLED
        locationApproximate -> LocationAvailability.APPROXIMATE
        else -> LocationAvailability.NORMAL
    }

    BackHandler(enabled = activeCamera != null || currentTab != MainTab.SCHEDULE) {
        if (activeCamera != null) {
            activeCamera = null
        } else {
            currentTab = MainTab.SCHEDULE
        }
    }

    // Active full-screen camera mode (Scheduled / Inspection)
    val camTarget = activeCamera
    val previewLocation = templateDraft?.applyTo(session.location) ?: session.location
    val previewConfig = templateDraft?.applyTo(session.watermarkConfig) ?: session.watermarkConfig
    val directDateIso = templateDraft?.directDate ?: session.manualDateIso
    val scheduledRow = camTarget?.rowId?.let { id -> session.rows.firstOrNull { it.rowId == id } }
    val editedRows = templateDraft?.rowStartMinute?.let { minute ->
        scheduledRow?.takeIf { !it.startTimeLocked || minute != it.startMinuteOfDay }?.let { row ->
            session.rows.map { if (it.rowId == row.rowId) it.copy(startMinuteOfDay = minute, startTimeLocked = true) else it }
        }
    }
    val previewRow = if (editedRows == null) scheduledRow else {
        ScheduleCalculator.rechainRows(editedRows, session.globalStartMinuteOfDay).firstOrNull { it.rowId == camTarget?.rowId }
    }
    if (camTarget != null && scheduledRow != null) {
        val mode = if (camTarget.isInspection) {
            CameraMode.Inspection(
                workDateIso = session.workDateIso,
                row = scheduledRow,
                photoIndex = camTarget.inspectionIndex
            )
        } else {
            CameraMode.Scheduled(
                workDateIso = session.workDateIso,
                row = checkNotNull(previewRow),
                activeSlot = camTarget.slot
            )
        }

        CameraCaptureScreen(
            mode = mode,
            location = previewLocation,
            watermarkConfig = previewConfig,
            hasCameraPermission = hasCameraPermission,
            latestFixElapsedNanos = lastDeviceFix?.elapsedRealtimeNanos,
            cameraOpenedAtNanos = cameraOpenedAtNanos,
            locationAvailability = locationAvailability,
            showBackButton = true,
            onRequestCameraPermission = {
                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
            },
            onBack = {
                focusRowId = camTarget.rowId
                activeCamera = null
            },
            onSelectScheduledSlot = { slot ->
                activeCamera = camTarget.copy(slot = slot)
            },
            onEditAddress = { openTemplateEditor(TemplatePage.ADDRESS) },
            onEditLogo = { openTemplateEditor(TemplatePage.LOGO) },
            onEditTemplate = { openTemplateEditor() },
            onEditDate = { openTemplateEditor(TemplatePage.DATE) },
            onEditTime = {
                if (mode is CameraMode.Scheduled) {
                    editingRow = mode.row
                }
            },
            onEditBrand = { showBrandDialog = true },
            onDeleteActiveSlot = {
                if (mode is CameraMode.Scheduled) {
                    mode.row.photoFor(mode.activeSlot)?.let { photo ->
                        deletePhotoSafe(mode.row.rowId, photo)
                    }
                    val (updatedRow, rolledBackSlot) = ScheduleCalculator.rollbackOnDelete(
                        mode.row,
                        mode.activeSlot
                    )
                    val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                    updateSession(session.copy(rows = newRows))
                    activeCamera = camTarget.copy(slot = rolledBackSlot)
                    Toast.makeText(
                        context,
                        "Foto ${mode.activeSlot.label} dihapus, preset jam dikembalikan",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            onPhotoCaptured = { stampedBitmap, originalBitmap, presetDateTime, capturedLocation ->
                when (mode) {
                    is CameraMode.Scheduled -> {
                        val handlerStartedAt = SystemClock.elapsedRealtimeNanos()
                        val storageStartedAt = SystemClock.elapsedRealtimeNanos()
                        val currentPhoto = mode.row.photoFor(mode.activeSlot)
                        val slotWasEmpty = currentPhoto == null
                        val sharedJustTaken = slotWasEmpty &&
                            ScheduleCalculator.usesSharedPhotos(mode.row.assetId) &&
                            ScheduleCalculator.isSharedSlot(mode.activeSlot)
                        // File yang masih dipakai baris lain tidak boleh dihapus/timpa saat replace.
                        val keepPrevious = currentPhoto != null &&
                            ScheduleCalculator.isPhotoUsedElsewhere(session, mode.row.rowId, currentPhoto)
                        // Asli shared (hasil sebar) tetap dipakai baris lain: jangan hapus.
                        val keepOriginal = currentPhoto != null &&
                            ScheduleCalculator.isOriginalUsedElsewhere(session, mode.row.rowId, currentPhoto)
                        val savedPhoto = withContext(Dispatchers.IO) {
                            val saved = storageManager.saveScheduledPhoto(
                                bitmap = stampedBitmap,
                                workDateIso = session.workDateIso,
                                row = mode.row,
                                slot = mode.activeSlot,
                                presetDateTime = presetDateTime,
                                location = capturedLocation,
                                deletePrevious = !keepPrevious,
                                deleteOriginalPrevious = !keepOriginal
                            )
                            val originalUri = storageManager.saveOriginalPhoto(
                                bitmap = originalBitmap,
                                presetDateTime = presetDateTime,
                                location = capturedLocation
                            )
                            saved.copy(originalUri = originalUri?.toString())
                        }
                        val storageFinishedAt = SystemClock.elapsedRealtimeNanos()
                        stampedBitmap.recycle()
                        originalBitmap.recycle()
                        val originalUri = savedPhoto.originalUri
                        val candidateIds = if (sharedJustTaken) {
                            ScheduleCalculator.spreadTargetRowIds(
                                session, mode.row.rowId, mode.activeSlot
                            )
                        } else {
                            emptyList()
                        }
                        val targets = if (originalUri != null) {
                            candidateIds.mapNotNull { id -> session.rows.firstOrNull { it.rowId == id } }
                        } else {
                            emptyList()
                        }
                        val spreadPhotos = if (targets.isNotEmpty() && originalUri != null) {
                            withContext(Dispatchers.IO) {
                                storageManager.stampForRows(
                                    originalUri = originalUri,
                                    workDateIso = session.workDateIso,
                                    slot = mode.activeSlot,
                                    targets = targets,
                                    location = capturedLocation,
                                    config = session.watermarkConfig
                                )
                            }
                        } else {
                            emptyMap()
                        }
                        val spreadFinishedAt = SystemClock.elapsedRealtimeNanos()
                        val failedCount = candidateIds.size - spreadPhotos.size
                        val nextSession = ScheduleCalculator.applySlotCapture(
                            session, mode.row.rowId, mode.activeSlot, savedPhoto, spreadPhotos
                        )
                        updateSession(nextSession)
                        if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                            Log.d("CaptureTiming", "storage_ms=${(storageFinishedAt - storageStartedAt) / 1_000_000} spread_ms=${(spreadFinishedAt - storageFinishedAt) / 1_000_000} candidates=${candidateIds.size} targets=${spreadPhotos.size} handler_ms=${(SystemClock.elapsedRealtimeNanos() - handlerStartedAt) / 1_000_000}")
                        }

                        focusRowId = ScheduleCalculator.focusRowAfterCapture(mode.row)
                        val displayRow = nextSession.rows.first { it.rowId == mode.row.rowId }
                        val total = displayRow.totalSlotsCount()
                        val msg = when {
                            displayRow.capturedCount() == total ->
                                "$total/$total foto lengkap untuk ${displayRow.labelName}!"
                            sharedJustTaken -> buildString {
                                append("Foto ${mode.activeSlot.label} tersimpan di ${spreadPhotos.size + 1} baris ${displayRow.assetName}")
                                if (failedCount > 0) append(" ($failedCount gagal)")
                            }
                            else ->
                                "Foto ${mode.activeSlot.label} (+ Asli) tersimpan. Pilih kolom berikutnya."
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        activeCamera = null
                    }
                    is CameraMode.Inspection -> {
                        val existingList = mode.row.allInspectionPhotos()
                        val replaceTarget = mode.photoIndex?.let { existingList.getOrNull(it) }
                        val savedPhoto = withContext(Dispatchers.IO) {
                            val saved = storageManager.saveInspectionPhoto(
                                bitmap = stampedBitmap,
                                workDateIso = session.workDateIso,
                                row = mode.row,
                                existingToReplace = replaceTarget,
                                presetDateTime = presetDateTime,
                                location = capturedLocation
                            )
                            storageManager.saveOriginalPhoto(
                                bitmap = originalBitmap,
                                presetDateTime = presetDateTime,
                                location = capturedLocation
                            )
                            saved
                        }
                        stampedBitmap.recycle()
                        originalBitmap.recycle()
                        val updatedList = existingList.toMutableList().apply {
                            val idx = mode.photoIndex
                            if (idx != null && idx in indices) {
                                set(idx, savedPhoto)
                            } else {
                                add(savedPhoto)
                            }
                        }
                        val cleanedPhotos = mode.row.photos.toMutableMap().apply {
                            remove(PhotoSlot.INSPECTION.name)
                        }
                        val updatedRow = mode.row.copy(
                            photos = cleanedPhotos,
                            inspectionPhotos = updatedList
                        )
                        val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                        updateSession(session.copy(rows = newRows))
                        focusRowId = ScheduleCalculator.focusRowAfterCapture(mode.row)
                        Toast.makeText(
                            context,
                            "Foto pemeriksaan tersimpan (${updatedList.size} foto)",
                            Toast.LENGTH_SHORT
                        ).show()
                        activeCamera = null
                    }
                    is CameraMode.Direct -> Unit
                }
            }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = SurfaceDark) {
                    NavigationBarItem(
                        selected = currentTab == MainTab.DIRECT,
                        onClick = { currentTab = MainTab.DIRECT },
                        icon = { Icon(Icons.Filled.GridView, contentDescription = null) },
                        label = { Text("Foto Langsung") }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainTab.SCHEDULE,
                        onClick = { currentTab = MainTab.SCHEDULE },
                        icon = { Icon(Icons.Filled.CameraAlt, contentDescription = null) },
                        label = { Text("Jadwal Baris") }
                    )
                    NavigationBarItem(
                        selected = currentTab == MainTab.SETTINGS,
                        onClick = { currentTab = MainTab.SETTINGS },
                        icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                        label = { Text("Pengaturan") }
                    )
                }
            }
        ) { innerPadding ->
            when (currentTab) {
                MainTab.DIRECT -> {
                    val directDate = runCatching { LocalDate.parse(directDateIso) }
                        .getOrElse { LocalDate.now() }
                    CameraCaptureScreen(
                        mode = CameraMode.Direct(LocalDateTime.of(directDate, LocalTime.NOON)),
                        location = previewLocation,
                        watermarkConfig = previewConfig,
                        hasCameraPermission = hasCameraPermission,
                        latestFixElapsedNanos = lastDeviceFix?.elapsedRealtimeNanos,
                        cameraOpenedAtNanos = cameraOpenedAtNanos,
                        locationAvailability = locationAvailability,
                        showBackButton = false,
                        onRequestCameraPermission = {
                            permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                        },
                        onBack = { currentTab = MainTab.SCHEDULE },
                        onSelectScheduledSlot = {},
                        onEditAddress = { openTemplateEditor(TemplatePage.ADDRESS) },
                        onEditLogo = { openTemplateEditor(TemplatePage.LOGO) },
                        onEditTemplate = { openTemplateEditor() },
                        onEditTime = {},
                        onEditDate = { openTemplateEditor(TemplatePage.DATE) },
                        onEditBrand = { showBrandDialog = true },
                        onDeleteActiveSlot = {},
                        onPhotoCaptured = { stampedBitmap, originalBitmap, presetDateTime, capturedLocation ->
                            withContext(Dispatchers.IO) {
                                storageManager.saveManualPhoto(
                                    bitmap = stampedBitmap,
                                    presetDateTime = presetDateTime,
                                    location = capturedLocation
                                )
                                storageManager.saveOriginalPhoto(
                                    bitmap = originalBitmap,
                                    presetDateTime = presetDateTime,
                                    location = capturedLocation
                                )
                            }
                            stampedBitmap.recycle()
                            originalBitmap.recycle()
                            Toast.makeText(context, "Foto Timemark & Asli tersimpan ke Galeri", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.padding(innerPadding)
                    )
                }

                MainTab.SCHEDULE -> ScheduleGridScreen(
                    session = session,
                    listState = scheduleListState,
                    focusRowId = focusRowId,
                    onFocusConsumed = { focusRowId = null },
                    onPickWorkDate = { dateIso -> commitRows(session.rows, newWorkDateIso = dateIso) },
                    onPickGlobalStartTime = { startMin ->
                        commitRows(session.rows, globalStartMinuteOfDay = startMin)
                    },
                    onOpenAddRow = { showAddRowDialog = true },
                    onClearAllRows = {
                        // Reset Baris: hanya kosongkan daftar, semua foto tetap tersimpan.
                        focusRowId = null
                        updateSession(session.copy(rows = emptyList()))
                    },
                    onOpenRowCamera = { row, slot ->
                        activeCamera = ActiveCameraTarget(rowId = row.rowId, slot = slot)
                    },
                    onOpenCellPreview = { row, slot ->
                        previewTarget = PreviewTarget.TimedSlot(row.rowId, slot)
                    },
                    onDeleteSlotDirect = { row, slot ->
                        row.photoFor(slot)?.let { photo ->
                            deletePhotoSafe(row.rowId, photo)
                        }
                        val (updatedRow, _) = ScheduleCalculator.rollbackOnDelete(row, slot)
                        val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                        updateSession(session.copy(rows = newRows))
                        Toast.makeText(
                            context,
                            "Slot ${slot.label} dihapus & siap foto ulang pada jam slot tersebut",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onEditRow = { row -> editingRow = row },
                    onDeleteRowDirect = { target ->
                        target.photos.values.forEach { photo ->
                            deletePhotoSafe(target.rowId, photo)
                        }
                        target.allInspectionPhotos().forEach { photo ->
                            deletePhotoSafe(target.rowId, photo)
                        }
                        val remaining = session.rows.filterNot { it.rowId == target.rowId }
                        commitRows(remaining)
                        Toast.makeText(context, "Baris ${target.labelName} & fotonya dihapus", Toast.LENGTH_SHORT).show()
                    },
                    onToggleInspection = { row, enabled ->
                        val newRows = session.rows.map {
                            if (it.rowId == row.rowId) it.copy(includeInspection = enabled) else it
                        }
                        updateSession(session.copy(rows = newRows))
                    },
                    onAddInspectionPhoto = { row ->
                        activeCamera = ActiveCameraTarget(
                            rowId = row.rowId,
                            isInspection = true,
                            inspectionIndex = null
                        )
                    },
                    onOpenInspectionPreview = { row, index ->
                        previewTarget = PreviewTarget.InspectionPhoto(row.rowId, index)
                    },
                    onDeleteInspectionPhoto = { row, index ->
                        val list = row.allInspectionPhotos().toMutableList()
                        if (index in list.indices) {
                            val photo = list.removeAt(index)
                            deletePhotoSafe(row.rowId, photo)
                        }
                        val cleanedPhotos = row.photos.toMutableMap().apply {
                            remove(PhotoSlot.INSPECTION.name)
                        }
                        val updatedRow = row.copy(photos = cleanedPhotos, inspectionPhotos = list)
                        val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                        updateSession(session.copy(rows = newRows))
                        Toast.makeText(context, "Foto pemeriksaan dihapus", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.padding(innerPadding)
                )

                MainTab.SETTINGS -> SettingsScreen(
                    config = session.watermarkConfig,
                    location = session.location,
                    catalog = catalog,
                    isCustomCatalog = isCustomCatalog,
                    onConfigChange = { cfg -> updateSession(session.copy(watermarkConfig = cfg)) },
                    onOpenLocationEditor = { openTemplateEditor(TemplatePage.ADDRESS) },
                    onExportZipClick = {
                        scope.launch {
                            runCatching {
                                val zipFile = withContext(Dispatchers.IO) {
                                    storageManager.exportSessionZip(session)
                                }
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    zipFile
                                )
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/zip"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(Intent.createChooser(intent, "Bagikan ZIP Timemark"))
                            }.onFailure { err ->
                                Toast.makeText(context, "Gagal export ZIP: ${err.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onImportCatalogClick = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) },
                    onResetCatalogClick = {
                        catalog = catalogRepo.resetToBundled()
                        isCustomCatalog = false
                    },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        }
    }

    // Dialogs
    if (showAddRowDialog) {
        val visibleAssets = remember(catalog, session.watermarkConfig.onlyResorAssets) {
            ScheduleCalculator.filterOperationalAssets(
                catalog.aset,
                session.watermarkConfig.onlyResorAssets
            )
        }
        AddRowDialog(
            assets = visibleAssets,
            nextRowNumber = session.rows.size + 1,
            onDismiss = { showAddRowDialog = false },
            existingRowsOf = { id -> session.rows.count { it.assetId == id } },
            onConfirm = { spec, labelPrefix, batchCount ->
                val existing = session.rows.count { it.assetId == spec.id }
                val numbered = existing + batchCount > 1
                val newEntries = (1..batchCount).map { idx ->
                    val order = session.rows.size + idx
                    val n = existing + idx
                    val finalLabel = when {
                        labelPrefix.isNotBlank() && numbered -> "$labelPrefix #$n"
                        labelPrefix.isNotBlank() -> labelPrefix
                        numbered -> "${spec.nama} #$n"
                        else -> spec.nama
                    }
                    ScheduleRow(
                        rowId = UUID.randomUUID().toString(),
                        orderNumber = order,
                        assetId = spec.id,
                        assetName = spec.nama,
                        category = spec.kategori,
                        baseMinutes = spec.waktu_menit,
                        labelName = finalLabel,
                        startMinuteOfDay = session.globalStartMinuteOfDay
                    )
                }
                commitRows(session.rows + newEntries)
                showAddRowDialog = false
            }
        )
    }

    templateDraft?.let { draft ->
        val templateDate = when {
            camTarget != null && previewRow != null -> ScheduleCalculator.slotDateTime(
                session.workDateIso, previewRow, if (camTarget.isInspection) PhotoSlot.INSPECTION else camTarget.slot
            )
            else -> runCatching { LocalDate.parse(directDateIso) }.getOrElse { LocalDate.now() }.atStartOfDay()
        }
        val hasSlotTime = camTarget != null && !camTarget.isInspection && camTarget.slot.requiresTime
        val dateSummary = if (hasSlotTime) {
            ScheduleCalculator.formatWatermarkDateTime(templateDate, previewConfig.dateFormatStyle)
        } else {
            ScheduleCalculator.formatWatermarkDateOnly(templateDate, previewConfig.dateFormatStyle)
        }
        val pickTemplateDate: (() -> Unit)? = when {
            camTarget == null && currentTab == MainTab.DIRECT -> ({
                showAndroidDatePicker(context, directDateIso) { picked ->
                    templateDraft = templateDraft?.copy(directDate = picked)
                }
            })
            hasSlotTime && previewRow != null -> ({
                showAndroidTimePicker(context, previewRow.startMinuteOfDay) { picked ->
                    templateDraft = templateDraft?.copy(rowStartMinute = picked)
                }
            })
            else -> null
        }
        TemplateEditor(
            draft = draft,
            page = templatePage,
            location = previewLocation,
            deviceFix = lastDeviceFix,
            locationAvailability = locationAvailability,
            locationController = locationController,
            refreshing = refreshJob != null,
            onChange = { templateDraft = it },
            onNavigate = { templatePage = it },
            dateSummary = dateSummary,
            datePickerLabel = if (hasSlotTime) "Ubah jam mulai baris" else "Ubah tanggal",
            onPickDate = pickTemplateDate,
            onPickLogo = { logoPicker.launch("image/*") },
            onResetLogo = { updateDraftLogo(null) },
            loadingLogo = loadingLogo,
            onShare = {
                val settings = JSONObject()
                    .put("showLogo", previewConfig.showLogo)
                    .put("showCoordinates", previewConfig.showGpsPill)
                    .put("showDate", previewConfig.showDate)
                    .put("showAddress", previewConfig.showAddress)
                    .put("coordinateFormat", previewConfig.coordinateFormat.name)
                    .put("accuracyUnit", previewConfig.accuracyUnit.name)
                    .put("dateFormat", previewConfig.dateFormatStyle.name)
                    .put("accentColor", previewConfig.accentColor.hex)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Setelan Template Timemark")
                    putExtra(Intent.EXTRA_TEXT, settings.toString(2))
                }
                context.startActivity(Intent.createChooser(share, "Bagikan setelan template"))
            },
            onRefreshGps = { refreshLocationFromGps() },
            onDismiss = ::closeTemplateEditor,
            onSave = {
                val previousLocation = session.location
                val address = draft.address
                val cleaned = address.copy(value = SavedAddress(address.value.line1.trim(), address.value.line2.trim()))
                val updatedLocation = draft.copy(address = cleaned).applyTo(previousLocation)
                updateSession(session.copy(
                    location = updatedLocation,
                    watermarkConfig = draft.applyTo(session.watermarkConfig),
                    manualDateIso = draft.directDate ?: session.manualDateIso
                ))
                templateDraft = null
                if (editedRows != null) commitRows(editedRows)
                val switchedToAutomatic = previousLocation.isAddressManual && !address.isManual
                if (address.isManual) addressJob?.cancel()
                if (switchedToAutomatic) {
                    val lat = updatedLocation.latitude
                    val lng = updatedLocation.longitude
                    if (lat != null && lng != null && updatedLocation.hasCoordinates) {
                        resolveAddress(lat, lng)
                    } else {
                        refreshLocationFromGps()
                    }
                }
            }
        )
    }

    if (showBrandDialog) {
        BrandEditDialog(
            initial = session.watermarkConfig,
            onDismiss = { showBrandDialog = false },
            onSave = { updatedConfig ->
                updateSession(session.copy(watermarkConfig = updatedConfig))
                showBrandDialog = false
            }
        )
    }

    editingRow?.let { target ->
        RowEditDialog(
            row = target,
            onDismiss = { editingRow = null },
            onSave = { label, startMinute, locked, cores ->
                val updated = session.rows.map {
                    if (it.rowId == target.rowId) {
                        it.copy(
                            labelName = label,
                            startMinuteOfDay = startMinute,
                            startTimeLocked = locked,
                            coreCount = cores
                        )
                    } else it
                }
                commitRows(updated)
                editingRow = null
            },
            onDeleteRow = {
                target.photos.values.forEach { photo ->
                    deletePhotoSafe(target.rowId, photo)
                }
                target.allInspectionPhotos().forEach { photo ->
                    deletePhotoSafe(target.rowId, photo)
                }
                val remaining = session.rows.filterNot { it.rowId == target.rowId }
                commitRows(remaining)
                editingRow = null
            }
        )
    }

    previewTarget?.let { target ->
        when (target) {
            is PreviewTarget.TimedSlot -> {
                val row = session.rows.firstOrNull { it.rowId == target.rowId }
                val photo = row?.photoFor(target.slot)
                if (row != null && photo != null) {
                    val slotTimeLabel = ScheduleCalculator.formatTimeHHmm(
                        ScheduleCalculator.slotDateTime(session.workDateIso, row, target.slot)
                    )
                    PhotoPreviewDialog(
                        title = "${row.orderNumber}. ${row.labelName} — Slot ${target.slot.label} ($slotTimeLabel)",
                        photo = photo,
                        deleteButtonLabel = "Hapus & Rollback",
                        onDismiss = { previewTarget = null },
                        onDeleteAndRollback = {
                            deletePhotoSafe(row.rowId, photo)
                            val (updatedRow, rolledBackSlot) = ScheduleCalculator.rollbackOnDelete(row, target.slot)
                            val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                            updateSession(session.copy(rows = newRows))
                            previewTarget = null
                            activeCamera = ActiveCameraTarget(
                                rowId = updatedRow.rowId,
                                slot = rolledBackSlot
                            )
                        },
                        onRetake = {
                            previewTarget = null
                            activeCamera = ActiveCameraTarget(
                                rowId = row.rowId,
                                slot = target.slot
                            )
                        }
                    )
                } else {
                    previewTarget = null
                }
            }
            is PreviewTarget.InspectionPhoto -> {
                val row = session.rows.firstOrNull { it.rowId == target.rowId }
                val list = row?.allInspectionPhotos().orEmpty()
                val photo = list.getOrNull(target.index)
                if (row != null && photo != null) {
                    PhotoPreviewDialog(
                        title = "${row.orderNumber}. ${row.labelName} — Pemeriksaan #${target.index + 1} (Tanpa Jam)",
                        photo = photo,
                        deleteButtonLabel = "Hapus Foto",
                        onDismiss = { previewTarget = null },
                        onDeleteAndRollback = {
                            deletePhotoSafe(row.rowId, photo)
                            val updatedList = list.toMutableList().apply { removeAt(target.index) }
                            val cleanedPhotos = row.photos.toMutableMap().apply {
                                remove(PhotoSlot.INSPECTION.name)
                            }
                            val updatedRow = row.copy(photos = cleanedPhotos, inspectionPhotos = updatedList)
                            val newRows = session.rows.map { if (it.rowId == updatedRow.rowId) updatedRow else it }
                            updateSession(session.copy(rows = newRows))
                            previewTarget = null
                        },
                        onRetake = {
                            previewTarget = null
                            activeCamera = ActiveCameraTarget(
                                rowId = row.rowId,
                                isInspection = true,
                                inspectionIndex = target.index
                            )
                        }
                    )
                } else {
                    previewTarget = null
                }
            }
        }
    }
}
