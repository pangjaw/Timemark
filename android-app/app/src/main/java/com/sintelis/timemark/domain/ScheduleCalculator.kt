package com.sintelis.timemark.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

object ScheduleCalculator {

    private val indonesianDays = mapOf(
        DayOfWeek.MONDAY to "Senin",
        DayOfWeek.TUESDAY to "Selasa",
        DayOfWeek.WEDNESDAY to "Rabu",
        DayOfWeek.THURSDAY to "Kamis",
        DayOfWeek.FRIDAY to "Jumat",
        DayOfWeek.SATURDAY to "Sabtu",
        DayOfWeek.SUNDAY to "Minggu"
    )

    private val indonesianShortMonths = listOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    private data class ResorAssetPreset(val id: Int, val displayName: String)

    private val resorAssetPresets = listOf(
        ResorAssetPreset(8, "Axle Counter Siemens"),
        ResorAssetPreset(10, "Axle Counter Fraucher"),
        ResorAssetPreset(6, "Peraga Sinyal Elektrik"),
        ResorAssetPreset(5, "Peralatan Dalam Sinyal Elektrik"),
        ResorAssetPreset(7, "CTC-CTS"),
        ResorAssetPreset(16, "Pintu Perlintasan"),
        ResorAssetPreset(18, "Penggerak Wesel Elektrik"),
        ResorAssetPreset(15, "Point Lock"),
        ResorAssetPreset(17, "Catu Daya"),
        ResorAssetPreset(34, "PTDS (Telekomunikasi Di Stasiun)"),
        ResorAssetPreset(35, "PTLS (Telekomunikasi Di Luar Stasiun)"),
        ResorAssetPreset(36, "PTPP (Telekomunikasi Di Pintu Perlintasan)"),
        ResorAssetPreset(37, "Serat Optik")
    )

    fun filterOperationalAssets(allAssets: List<AssetSpec>, onlyResor: Boolean): List<AssetSpec> {
        if (!onlyResor) return allAssets
        val byId = allAssets.associateBy { it.id }
        return resorAssetPresets.mapNotNull { preset ->
            byId[preset.id]?.copy(nama = preset.displayName)
        }
    }

    fun effectiveDurationMinutes(asset: AssetSpec, coreCount: Int = 1): Int {
        return if (asset.isPerCore) {
            coreCount.coerceAtLeast(1) * asset.waktu_menit.coerceAtLeast(1)
        } else {
            asset.waktu_menit.coerceAtLeast(1)
        }
    }

    const val WORK_START_MINUTE = 6 * 60
    const val CUTOFF_MINUTE = 18 * 60
    /** 100% maksimal 23:59 (sesi satu tanggal). */
    const val DAY_END_MINUTE = 23 * 60 + 59

    /** Aset yang durasinya tetap per baris (tidak dibagi jumlah baris). */
    private val perRowAssetIds = setOf(6, 8, 10, 15, 18, 37)

    /**
     * Aset yang foto 0%/100%-nya selalu per baris. Terpisah dari [perRowAssetIds]
     * (durasi) agar perubahan kategori foto tidak mengubah jadwal.
     */
    private val perRowPhotoAssetIds = setOf(2, 3, 6, 8, 9, 10, 11, 12, 15, 16, 18, 36)

    fun isDurationSplit(assetId: Int): Boolean = assetId !in perRowAssetIds

    /** Aset "1 foto untuk semua": 0%/100% boleh disebar ke baris lain yang masih kosong. */
    fun usesSharedPhotos(assetId: Int): Boolean = assetId !in perRowPhotoAssetIds

    /** Slot yang bisa disebar (0% dan 100%). Slot 50% selalu per baris. */
    fun isSharedSlot(slot: PhotoSlot): Boolean =
        slot == PhotoSlot.ZERO || slot == PhotoSlot.HUNDRED

    /** total dibagi n (bulat ke bawah), sisa ke baris terakhir. */
    fun splitDuration(total: Int, n: Int, index: Int): Int {
        val count = n.coerceAtLeast(1)
        val base = total / count
        return if (index == count - 1) base + total % count else base
    }

    /** Jumlah baris maksimum agar tiap baris tetap minimal 1 menit. */
    fun maxRowsFor(asset: AssetSpec): Int =
        if (isDurationSplit(asset.id)) asset.waktu_menit.coerceAtLeast(1) else Int.MAX_VALUE

    /**
     * Baris target penyebaran: aset sama, slot masih kosong, bukan baris sumber.
     * Kosong untuk aset per-baris, slot 50%, maupun saat replace (slot sudah terisi).
     */
    fun spreadTargetRowIds(session: SessionState, rowId: String, slot: PhotoSlot): List<String> {
        val source = session.rows.firstOrNull { it.rowId == rowId } ?: return emptyList()
        if (!usesSharedPhotos(source.assetId) || !isSharedSlot(slot)) return emptyList()
        if (source.photoFor(slot) != null) return emptyList()
        return session.rows.filter {
            it.rowId != rowId && it.assetId == source.assetId && it.photoFor(slot) == null
        }.map { it.rowId }
    }

    /**
     * Simpan hasil capture ke baris [rowId] / [slot]. [spreadPhotos] berisi salinan
     * per baris target (sudah berstempel jam baris tersebut) dari [spreadTargetRowIds].
     * Baris sumber selalu memakai [photo]; replace tidak menyebar.
     */
    fun applySlotCapture(
        session: SessionState,
        rowId: String,
        slot: PhotoSlot,
        photo: CapturedSlotPhoto,
        spreadPhotos: Map<String, CapturedSlotPhoto> = emptyMap()
    ): SessionState {
        val targets = spreadTargetRowIds(session, rowId, slot).toSet()
        val rows = session.rows.map { row ->
            when (row.rowId) {
                rowId -> row.copy(photos = row.photos + (slot.name to photo))
                in targets -> spreadPhotos[row.rowId]?.let { spread ->
                    row.copy(photos = row.photos + (slot.name to spread))
                } ?: row
                else -> row
            }
        }
        return session.copy(rows = rows)
    }

    /**
     * True bila file [photo] masih dirujuk baris lain. Hanya `localPath` yang dicek:
     * salinan hasil sebar punya `localPath` berbeda, jadi boleh dihapus. Foto Asli
     * dilindungi terpisah oleh [isOriginalUsedElsewhere].
     */
    fun isPhotoUsedElsewhere(
        session: SessionState,
        rowId: String,
        photo: CapturedSlotPhoto
    ): Boolean = session.rows.any { row ->
        row.rowId != rowId && usesPhotoPath(row, photo.localPath)
    }

    /** True bila foto Asli [photo] masih dipakai baris lain. */
    fun isOriginalUsedElsewhere(
        session: SessionState,
        rowId: String,
        photo: CapturedSlotPhoto
    ): Boolean {
        val uri = photo.originalUri ?: return false
        return session.rows.any { row -> row.rowId != rowId && usesPhotoUri(row, uri) }
    }

    /** Jumlah baris berbeda yang merujuk path foto ini. */
    fun photoRowUsageCount(rows: List<ScheduleRow>, localPath: String): Int =
        rows.count { usesPhotoPath(it, localPath) }

    private fun usesPhotoPath(row: ScheduleRow, localPath: String): Boolean =
        row.photos.values.any { it.localPath == localPath } ||
            row.inspectionPhotos.any { it.localPath == localPath }

    private fun usesPhotoUri(row: ScheduleRow, originalUri: String): Boolean =
        row.photos.values.any { it.originalUri == originalUri } ||
            row.inspectionPhotos.any { it.originalUri == originalUri }

    private fun plannedDuration(row: ScheduleRow, rows: List<ScheduleRow>): Int {
        if (row.isPerCore) return row.coreCount.coerceAtLeast(1) * row.baseMinutes // sesi lama
        if (!isDurationSplit(row.assetId)) return row.baseMinutes.coerceAtLeast(1)
        val group = rows.filter { it.assetId == row.assetId }
        return splitDuration(row.baseMinutes, group.size, group.indexOfFirst { it.rowId == row.rowId })
            .coerceAtLeast(1)
    }

    fun slotDateTime(
        workDateIso: String,
        startMinuteOfDay: Int,
        durationMinutes: Int,
        slot: PhotoSlot
    ): LocalDateTime {
        val baseDate = LocalDate.parse(workDateIso)
        val minuteInDay = ((startMinuteOfDay % 1440) + 1440) % 1440
        val startDateTime = LocalDateTime.of(baseDate, LocalTime.of(minuteInDay / 60, minuteInDay % 60))
        val offsetSeconds = when (slot) {
            PhotoSlot.ZERO -> 0L
            PhotoSlot.FIFTY -> (durationMinutes * 30.0).roundToLong()
            PhotoSlot.HUNDRED -> durationMinutes * 60L
            PhotoSlot.INSPECTION -> 0L
        }
        // Sesi selalu satu tanggal: 24:00 tampil 00:00 di tanggal sesi.
        return baseDate.atTime(startDateTime.plusSeconds(offsetSeconds).toLocalTime())
    }

    fun slotDateTime(workDateIso: String, row: ScheduleRow, slot: PhotoSlot): LocalDateTime {
        return slotDateTime(
            workDateIso = workDateIso,
            startMinuteOfDay = row.startMinuteOfDay,
            durationMinutes = row.effectiveDurationMinutes(),
            slot = slot
        )
    }

    fun endMinuteOfDay(row: ScheduleRow): Int {
        return row.startMinuteOfDay + row.effectiveDurationMinutes()
    }

    /**
     * Rantai jam berurutan dengan aturan sesi satu tanggal:
     * - durasi aset terbagi = total ÷ jumlah baris grup (assetId sama);
     * - aset baru yang akan mulai >= 18:00 diulang dari 06:00 (tanggal sama);
     * - grup yang sudah berjalan boleh lewat 18:00;
     * - 100% tidak pernah lewat 24:00 (durasi dipotong).
     * Baris terkunci manual dihormati.
     */
    fun rechainRows(rows: List<ScheduleRow>, globalStartMinuteOfDay: Int): List<ScheduleRow> {
        if (rows.isEmpty()) return emptyList()
        val result = ArrayList<ScheduleRow>(rows.size)
        var cursorMinute = globalStartMinuteOfDay
        var prevAssetId: Int? = null
        rows.forEachIndexed { index, row ->
            var startMin = if (row.startTimeLocked) row.startMinuteOfDay else cursorMinute
            if (!row.startTimeLocked && startMin >= CUTOFF_MINUTE && row.assetId != prevAssetId) {
                startMin = WORK_START_MINUTE
            }
            startMin = startMin.coerceIn(0, DAY_END_MINUTE - 1)
            val duration = plannedDuration(row, rows).coerceAtMost(DAY_END_MINUTE - startMin)
            val updated = row.copy(
                orderNumber = index + 1,
                startMinuteOfDay = startMin,
                durationMinutes = duration
            )
            result.add(updated)
            cursorMinute = startMin + duration
            prevAssetId = row.assetId
        }
        return result
    }

    fun firstEmptySlot(row: ScheduleRow): PhotoSlot {
        return PhotoSlot.ordered().firstOrNull { !row.photos.containsKey(it.name) } ?: PhotoSlot.ZERO
    }

    /**
     * Advances to the next empty slot after [justCaptured], or wraps to an earlier empty slot.
     * Returns null when all 3 timed slots are complete.
     */
    fun nextSlotAfterCapture(row: ScheduleRow, justCaptured: PhotoSlot): PhotoSlot? {
        val ordered = PhotoSlot.ordered()
        val currentIdx = ordered.indexOf(justCaptured)
        for (i in (currentIdx + 1) until ordered.size) {
            if (!row.photos.containsKey(ordered[i].name)) {
                return ordered[i]
            }
        }
        return ordered.firstOrNull { !row.photos.containsKey(it.name) }
    }

    /**
     * Setiap capture Scheduled kembali ke baris sumber, apa pun slot/jenis asetnya.
     */
    fun focusRowAfterCapture(row: ScheduleRow): String? = row.rowId

    /**
     * Removes [deletedSlot] from [row] and returns the updated row paired with the
     * rolled-back slot that the camera preset should revert to.
     */
    fun rollbackOnDelete(row: ScheduleRow, deletedSlot: PhotoSlot): Pair<ScheduleRow, PhotoSlot> {
        val updatedPhotos = row.photos.toMutableMap()
        updatedPhotos.remove(deletedSlot.name)
        return row.copy(photos = updatedPhotos) to deletedSlot
    }

    fun formatTimeHHmm(dateTime: LocalDateTime): String {
        return String.format(Locale.US, "%02d:%02d", dateTime.hour, dateTime.minute)
    }

    fun formatExifTimestamp(dateTime: LocalDateTime): String {
        return dateTime.format(DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss", Locale.US))
    }

    /** Ambil "HH:mm" dari timestamp EXIF "yyyy:MM:dd HH:mm:ss". */
    fun exifTimeHHmm(timestamp: String): String? =
        if (timestamp.length >= 16 && timestamp[4] == ':' && timestamp[10] == ' ') {
            timestamp.substring(11, 16)
        } else {
            null
        }

    fun formatWatermarkDateTime(dateTime: LocalDateTime, style: DateFormatStyle): String {
        val datePart = formatWatermarkDateOnly(dateTime, style)
        val time = formatTimeHHmm(dateTime)
        return "$datePart $time"
    }

    fun formatWatermarkDateOnly(dateTime: LocalDateTime, style: DateFormatStyle): String {
        val dayName = indonesianDays[dateTime.dayOfWeek] ?: "Senin"
        val monthShort = indonesianShortMonths[dateTime.monthValue - 1]
        val day = String.format(Locale.US, "%02d", dateTime.dayOfMonth)
        return when (style) {
            DateFormatStyle.PILL_SHORT_MONTH ->
                "$dayName, $monthShort $day ${dateTime.year}"
            DateFormatStyle.DAY_COMMA_MONTH ->
                "$dayName, $day $monthShort, ${dateTime.year}"
        }
    }

    fun formatIndonesianDateOnly(dateIso: String): String {
        val date = LocalDate.parse(dateIso)
        val dayName = indonesianDays[date.dayOfWeek] ?: "Senin"
        val monthShort = indonesianShortMonths[date.monthValue - 1]
        return "$dayName, ${date.dayOfMonth} $monthShort ${date.year}"
    }

    fun sanitizeFolderName(raw: String): String {
        return raw.trim()
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .replace(Regex("\\s+"), " ")
            .ifBlank { "Aset" }
    }

    /** Delta scroll piksel untuk drag rail: proporsional terhadap rentang konten/track. */
    fun railScrollDeltaPx(
        dragPx: Float,
        maxScrollPx: Float,
        trackHeightPx: Float
    ): Float {
        if (trackHeightPx <= 0f || maxScrollPx <= 0f) return 0f
        return dragPx * (maxScrollPx / trackHeightPx)
    }

    /** Posisi fraksi thumb rail dari posisi scroll aktual (kontinu, bukan per index). */
    fun railScrollFraction(
        firstIndex: Int,
        scrollOffsetPx: Int,
        averageItemHeightPx: Float,
        maxScrollPx: Float
    ): Float {
        if (maxScrollPx <= 0f || averageItemHeightPx <= 0f) return 0f
        val scrolledPx = firstIndex * averageItemHeightPx + scrollOffsetPx
        return (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
    }

    /** Ukuran thumb relatif terhadap viewport; clamp ke minimum yang masih bisa disentuh. */
    fun railThumbFraction(
        viewportPx: Int,
        contentHeightPx: Float
    ): Float {
        if (contentHeightPx <= 0f) return 1f
        return (viewportPx.toFloat() / contentHeightPx).coerceIn(0.05f, 1f)
    }
}
