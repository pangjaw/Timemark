package com.sintelis.timemark.domain

data class AssetCatalog(
    val dokumen: String = "",
    val keterangan: String = "",
    val aset: List<AssetSpec> = emptyList()
)

data class AssetSpec(
    val id: Int,
    val nama: String,
    val pelaksana: Int = 1,
    val pelaksana_lanjutan: Int = 0,
    val kategori: String,
    val waktu_menit: Int,
    val satuan: String? = null,
    val catatan: String? = null
) {
    val isPerCore: Boolean
        get() = satuan?.contains("core", ignoreCase = true) == true
}

enum class PhotoSlot(val percent: Int?, val label: String, val fileName: String) {
    ZERO(0, "0%", "0.jpg"),
    FIFTY(50, "50%", "50.jpg"),
    HUNDRED(100, "100%", "100.jpg"),
    INSPECTION(null, "Periksa", "pemeriksaan.jpg");

    val requiresTime: Boolean
        get() = this != INSPECTION

    companion object {
        fun ordered(): List<PhotoSlot> = listOf(ZERO, FIFTY, HUNDRED)
        fun allWithInspection(): List<PhotoSlot> = listOf(ZERO, FIFTY, HUNDRED, INSPECTION)
    }
}

data class CapturedSlotPhoto(
    val localPath: String,
    val mediaStoreUri: String? = null,
    val capturedAtTimestamp: String,
    val stampedLocationText: String,
    /** URI berkas asli tanpa watermark (untuk stamp ulang). Null = foto lama/tidak tertaut. */
    val originalUri: String? = null,
    /**
     * Versi isi file (berubah setiap capture/restamp). 0 = data lama: cache thumbnail
     * memakai fallback `File.lastModified()`.
     */
    val captureVersion: Long = 0L,
    /** Lokasi historis saat foto diambil (untuk restamp); null = data lama. */
    val captureLocation: LocationState? = null
)

/** Kunci cache thumbnail. `version` = [CapturedSlotPhoto.captureVersion] atau lastModified. */
fun thumbnailCacheKey(path: String, version: Long, maxDimensionPx: Int): String =
    "$path:$version:$maxDimensionPx"

data class ScheduleRow(
    val rowId: String,
    val orderNumber: Int,
    val assetId: Int,
    val assetName: String,
    val category: String,
    val baseMinutes: Int,
    val isPerCore: Boolean = false,
    val coreCount: Int = 1,
    val labelName: String,
    val startMinuteOfDay: Int,
    /** Durasi final hasil rechainRows (pembagian grup + potong 24:00). 0 = sesi lama, pakai rumus lama. */
    val durationMinutes: Int = 0,
    val startTimeLocked: Boolean = false,
    val includeInspection: Boolean = false,
    val photos: Map<String, CapturedSlotPhoto> = emptyMap(),
    val inspectionPhotos: List<CapturedSlotPhoto> = emptyList()
) {
    fun effectiveDurationMinutes(): Int = when {
        durationMinutes > 0 -> durationMinutes
        isPerCore -> coreCount.coerceAtLeast(1) * baseMinutes
        else -> baseMinutes
    }

    fun activeSlots(): List<PhotoSlot> = PhotoSlot.ordered()

    fun totalSlotsCount(): Int = activeSlots().size

    @Suppress("USELESS_ELVIS")
    fun safePhotos(): Map<String, CapturedSlotPhoto> = photos ?: emptyMap()

    fun photoFor(slot: PhotoSlot): CapturedSlotPhoto? = safePhotos()[slot.name]

    fun capturedCount(): Int = activeSlots().count { safePhotos().containsKey(it.name) }

    @Suppress("USELESS_ELVIS")
    fun allInspectionPhotos(): List<CapturedSlotPhoto> {
        val list = inspectionPhotos ?: emptyList()
        val legacy = safePhotos()[PhotoSlot.INSPECTION.name]
        return if (legacy != null && list.none { it.localPath == legacy.localPath }) {
            listOf(legacy) + list
        } else {
            list
        }
    }
}

data class LocationState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val addressLine1: String = "",
    val addressLine2: String = "",
    /** Legacy read-only flag for historical photo snapshots; active sessions never set it. */
    val isManualLocked: Boolean = false,
    val hasGpsFix: Boolean = false,
    val isAddressManual: Boolean = false,
    val accuracyMeters: Float? = null
) {
    val hasCoordinates: Boolean
        get() = (hasGpsFix || isManualLocked) &&
            latitude?.let { it in -90.0..90.0 } == true &&
            longitude?.let { it in -180.0..180.0 } == true

    fun formattedCoordinates(): String =
        if (hasCoordinates) String.format(java.util.Locale.US, "%.6f, %.6f", latitude, longitude) else ""

    /** Clears active device coordinates and automatic address; keeps manual address text. */
    fun withoutDeviceFix(): LocationState = copy(
        latitude = null,
        longitude = null,
        isManualLocked = false,
        hasGpsFix = false,
        accuracyMeters = null,
        addressLine1 = if (isAddressManual) addressLine1 else "",
        addressLine2 = if (isAddressManual) addressLine2 else ""
    )
}

enum class DateFormatStyle {
    PILL_SHORT_MONTH,   // Senin, Nov 09 2026 22:02
    DAY_COMMA_MONTH     // Senin, 09 Nov, 2026 22:02
}

data class SavedAddress(val line1: String, val line2: String)

data class WatermarkConfig(
    val showGpsPill: Boolean = true,
    val brandTopText: String = "Timemark",
    val brandSubText: String = "",
    val dateFormatStyle: DateFormatStyle = DateFormatStyle.PILL_SHORT_MONTH,
    val onlyResorAssets: Boolean = true,
    val showAddress: Boolean = true,
    val favoriteAddresses: List<SavedAddress> = emptyList(),
    val showLogo: Boolean = true,
    val logoFileName: String? = null,
    val showDate: Boolean = true,
    val coordinateFormat: CoordinateFormat = CoordinateFormat.DECIMAL_6,
    val accuracyUnit: AccuracyUnit = AccuracyUnit.OFF,
    val accentColor: WatermarkAccent = WatermarkAccent.ORANGE
)

data class SessionState(
    val workDateIso: String,
    val globalStartMinuteOfDay: Int = 6 * 60,
    val rows: List<ScheduleRow> = emptyList(),
    val location: LocationState = LocationState(),
    val watermarkConfig: WatermarkConfig = WatermarkConfig(),
    val manualDateIso: String = workDateIso,
    val manualMinuteOfDay: Int = 8 * 60,
    val manualFollowRealtime: Boolean = false,
    val watermarkSchemaVersion: Int = 2,
    /** Tanggal HP saat sesi terakhir dibuka; beda hari = tanggal sesi ikut tanggal HP. */
    val lastOpenedIso: String? = null
)
