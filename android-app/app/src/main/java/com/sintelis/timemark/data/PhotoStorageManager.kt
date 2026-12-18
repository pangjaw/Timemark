package com.sintelis.timemark.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.google.gson.GsonBuilder
import com.sintelis.timemark.domain.CapturedSlotPhoto
import com.sintelis.timemark.domain.LocationState
import com.sintelis.timemark.domain.PhotoSlot
import com.sintelis.timemark.domain.ScheduleCalculator
import com.sintelis.timemark.domain.ScheduleRow
import com.sintelis.timemark.domain.SessionState
import com.sintelis.timemark.domain.WatermarkConfig
import com.sintelis.timemark.camera.WatermarkRenderer
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDateTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class PhotoStorageManager(private val context: Context) {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun saveScheduledPhoto(
        bitmap: Bitmap,
        workDateIso: String,
        row: ScheduleRow,
        slot: PhotoSlot,
        presetDateTime: LocalDateTime,
        location: LocationState,
        deletePrevious: Boolean = true,
        deleteOriginalPrevious: Boolean = true
    ): CapturedSlotPhoto {
        val rowFolderName = buildRowFolderName(row)
        val relativeDir = "Pictures/Timemark/$workDateIso/$rowFolderName"
        val internalDir = File(context.filesDir, "photos/$workDateIso/$rowFolderName")
        internalDir.mkdirs()

        val previous = row.photoFor(slot)
        if (deletePrevious && previous != null) {
            deleteCapturedPhoto(previous, deleteOriginal = deleteOriginalPrevious)
        }

        // File lama yang masih dipakai baris lain tidak boleh dihapus maupun ditimpa.
        // Replace memakai nama unik agar baris lain tetap menunjuk file lama yang utuh.
        val fileName = if (!deletePrevious && previous != null) {
            nextAvailableSlotFileName(internalDir, slot.fileName)
        } else {
            slot.fileName
        }
        val internalFile = File(internalDir, fileName)
        writeJpegWithExif(bitmap, internalFile, presetDateTime, location)

        val mediaUri = publishToMediaStore(
            sourceFile = internalFile,
            relativePath = relativeDir,
            displayName = fileName
        )

        return CapturedSlotPhoto(
            localPath = internalFile.absolutePath,
            mediaStoreUri = mediaUri?.toString(),
            capturedAtTimestamp = ScheduleCalculator.formatExifTimestamp(presetDateTime),
            stampedLocationText = location.formattedCoordinates(),
            captureVersion = System.currentTimeMillis(),
            captureLocation = location
        )
    }

    /** "0.jpg" → "0_2.jpg", "0_3.jpg", ... (dipakai saat replace foto yang masih shared). */
    private fun nextAvailableSlotFileName(dir: File, base: String): String {
        val name = base.substringBeforeLast('.', base)
        val ext = base.substringAfterLast('.', "jpg")
        var idx = 2
        while (File(dir, "${name}_$idx.$ext").exists() ||
            mediaStoreEntryExists(dir, "${name}_$idx.$ext")
        ) idx++
        return "${name}_$idx.$ext"
    }

    /** Cek entri MediaStore yang sudah memakai nama file di folder ini (anti ` (1)`). */
    private fun mediaStoreEntryExists(dir: File, displayName: String): Boolean = runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID),
            "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.DATA} LIKE ?",
            arrayOf(displayName, "%/${dir.name}/$displayName"),
            null
        )?.use { it.count > 0 } == true
    }.getOrDefault(false)

    /**
     * Buat salinan foto Asli per baris target dengan stempel jam slot masing-masing.
     * Bitmap Asli di-decode sekali lalu dipakai untuk semua baris. Baris yang gagal
     * di-render tidak dimasukkan dalam hasil (slot tetap kosong).
     * @return peta rowId → foto hasil stempel baris itu.
     */
    fun stampForRows(
        originalUri: String,
        workDateIso: String,
        slot: PhotoSlot,
        targets: List<ScheduleRow>,
        location: LocationState,
        config: WatermarkConfig
    ): Map<String, CapturedSlotPhoto> {
        val bitmap = readBitmap(originalUri) ?: return emptyMap()
        val result = LinkedHashMap<String, CapturedSlotPhoto>()
        try {
            for (row in targets) {
                val preset = ScheduleCalculator.slotDateTime(workDateIso, row, slot)
                val renderStartedAt = SystemClock.elapsedRealtimeNanos()
                val stamped = runCatching {
                    WatermarkRenderer.stampExisting(context, bitmap, preset, location, config)
                }.getOrNull() ?: continue
                if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                    Log.d("CaptureTiming", "spread_render_ms=${(SystemClock.elapsedRealtimeNanos() - renderStartedAt) / 1_000_000}")
                }
                try {
                    val folderName = buildRowFolderName(row)
                    val internalDir = File(context.filesDir, "photos/$workDateIso/$folderName")
                    internalDir.mkdirs()
                    val internalFile = File(internalDir, slot.fileName)
                    writeJpegWithExif(stamped, internalFile, preset, location)
                    val mediaUri = publishToMediaStore(
                        sourceFile = internalFile,
                        relativePath = "Pictures/Timemark/$workDateIso/$folderName",
                        displayName = slot.fileName
                    )
                    result[row.rowId] = CapturedSlotPhoto(
                        localPath = internalFile.absolutePath,
                        mediaStoreUri = mediaUri?.toString(),
                        capturedAtTimestamp = ScheduleCalculator.formatExifTimestamp(preset),
                        stampedLocationText = location.formattedCoordinates(),
                        originalUri = originalUri,
                        captureVersion = System.currentTimeMillis(),
                        captureLocation = location
                    )
                } finally {
                    stamped.recycle()
                }
            }
        } finally {
            bitmap.recycle()
        }
        return result
    }

    fun saveInspectionPhoto(
        bitmap: Bitmap,
        workDateIso: String,
        row: ScheduleRow,
        existingToReplace: CapturedSlotPhoto?,
        presetDateTime: LocalDateTime,
        location: LocationState
    ): CapturedSlotPhoto {
        val rowFolderName = buildRowFolderName(row)
        val relativeDir = "Pictures/Timemark/$workDateIso/$rowFolderName"
        val internalDir = File(context.filesDir, "photos/$workDateIso/$rowFolderName")
        internalDir.mkdirs()

        val fileName = if (existingToReplace != null) {
            deleteCapturedPhoto(existingToReplace)
            File(existingToReplace.localPath).name
        } else {
            nextAvailableInspectionFileName(internalDir)
        }

        val internalFile = File(internalDir, fileName)
        writeJpegWithExif(bitmap, internalFile, presetDateTime, location)

        val mediaUri = publishToMediaStore(
            sourceFile = internalFile,
            relativePath = relativeDir,
            displayName = fileName
        )

        return CapturedSlotPhoto(
            localPath = internalFile.absolutePath,
            mediaStoreUri = mediaUri?.toString(),
            capturedAtTimestamp = workDateIso,
            stampedLocationText = location.formattedCoordinates(),
            captureVersion = System.currentTimeMillis(),
            captureLocation = location
        )
    }

    private fun nextAvailableInspectionFileName(dir: File): String {
        var idx = 1
        while (File(dir, "pemeriksaan_$idx.jpg").exists() ||
            mediaStoreEntryExists(dir, "pemeriksaan_$idx.jpg")
        ) idx++
        return "pemeriksaan_$idx.jpg"
    }

    fun saveManualPhoto(
        bitmap: Bitmap,
        presetDateTime: LocalDateTime,
        location: LocationState
    ): Pair<File, Uri?> {
        val dateStr = presetDateTime.toLocalDate().toString()
        val fileName = "TIMEMARK_${dateStr.replace("-", "")}_${uniqueTimestampSuffix()}.jpg"
        val relativeDir = "Pictures/Timemark/FotoLangsung/$dateStr"
        val internalDir = File(context.filesDir, "photos/FotoLangsung/$dateStr")
        internalDir.mkdirs()

        val internalFile = File(internalDir, fileName)
        writeJpegWithExif(bitmap, internalFile, presetDateTime, location)
        val mediaUri = publishToMediaStore(internalFile, relativeDir, fileName)
        return internalFile to mediaUri
    }

    fun saveOriginalPhoto(
        bitmap: Bitmap,
        presetDateTime: LocalDateTime,
        location: LocationState
    ): Uri? {
        val dateStr = presetDateTime.toLocalDate().toString()
        val fileName = "ASLI_${dateStr.replace("-", "")}_${uniqueTimestampSuffix()}.jpg"
        val relativeDir = "Pictures/Timemark/Asli/$dateStr"
        val tempFile = File(context.cacheDir, "orig_${System.nanoTime()}.jpg")
        return try {
            writeJpegWithExif(bitmap, tempFile, presetDateTime, location)
            publishToMediaStore(tempFile, relativeDir, fileName)
        } finally {
            tempFile.delete()
        }
    }

    private fun uniqueTimestampSuffix(): String {
        val now = LocalDateTime.now()
        return String.format(
            java.util.Locale.US,
            "%02d%02d%02d_%03d",
            now.hour,
            now.minute,
            now.second,
            (System.currentTimeMillis() % 1000).toInt()
        )
    }

    /**
     * Menyesuaikan ulang watermark foto yang sudah diambil bila jam jadwalnya berubah.
     * Hanya foto yang punya [CapturedSlotPhoto.originalUri] yang bisa diproses.
     * @return baris terbaru + jumlah foto yang berhasil di-stamp ulang.
     */
    fun restampPhotosForSchedule(
        workDateIso: String,
        rows: List<ScheduleRow>,
        config: WatermarkConfig
    ): Pair<List<ScheduleRow>, Int> {
        // Foto yang dirujuk lebih dari satu baris tidak di-restamp: perubahan jam
        // akan mengubah tampilan semua baris yang memakai file fisik yang sama.
        val pathRowCounts = HashMap<String, Int>()
        rows.forEach { row ->
            (row.photos.values.map { it.localPath } + row.inspectionPhotos.map { it.localPath })
                .distinct()
                .forEach { path -> pathRowCounts[path] = (pathRowCounts[path] ?: 0) + 1 }
        }
        var count = 0
        val updated = rows.map { row ->
            val photos = row.photos.toMutableMap()
            var changed = false
            PhotoSlot.ordered().forEach { slot ->
                val photo = photos[slot.name] ?: return@forEach
                if ((pathRowCounts[photo.localPath] ?: 0) > 1) return@forEach
                val preset = ScheduleCalculator.slotDateTime(workDateIso, row, slot)
                if (photo.capturedAtTimestamp == ScheduleCalculator.formatExifTimestamp(preset)) {
                    return@forEach
                }
                val originalUri = photo.originalUri ?: return@forEach
                val captureLocation = photo.captureLocation ?: recoverLegacyCaptureLocation(photo) ?: return@forEach
                val restamped = runCatching {
                    restampOne(workDateIso, row, slot, photo, originalUri, preset, captureLocation, config)
                }.getOrNull() ?: return@forEach
                photos[slot.name] = restamped
                changed = true
                count++
            }
            if (changed) row.copy(photos = photos) else row
        }
        return updated to count
    }

    private fun restampOne(
        workDateIso: String,
        row: ScheduleRow,
        slot: PhotoSlot,
        photo: CapturedSlotPhoto,
        originalUri: String,
        presetDateTime: LocalDateTime,
        captureLocation: LocationState,
        config: WatermarkConfig
    ): CapturedSlotPhoto? {
        val bitmap = readBitmap(originalUri) ?: return null
        return try {
            val stamped = WatermarkRenderer.stampExisting(context, bitmap, presetDateTime, captureLocation, config)
            try {
                // Timpa file yang sama (internal + galeri) agar tidak ada foto dobel.
                val internalFile = File(photo.localPath)
                internalFile.parentFile?.mkdirs()
                writeJpegWithExif(stamped, internalFile, presetDateTime, captureLocation)
                val overwritten = photo.mediaStoreUri?.let { uriStr ->
                    runCatching {
                        context.contentResolver.openOutputStream(Uri.parse(uriStr), "wt")?.use { out ->
                            internalFile.inputStream().use { it.copyTo(out) }
                        } != null
                    }.getOrDefault(false)
                } == true
                val mediaUri = if (overwritten) {
                    photo.mediaStoreUri
                } else {
                    photo.mediaStoreUri?.let { runCatching { context.contentResolver.delete(Uri.parse(it), null, null) } }
                    publishToMediaStore(
                        internalFile,
                        "Pictures/Timemark/$workDateIso/${buildRowFolderName(row)}",
                        File(photo.localPath).name
                    )?.toString()
                }
                photo.copy(
                    mediaStoreUri = mediaUri,
                    capturedAtTimestamp = ScheduleCalculator.formatExifTimestamp(presetDateTime),
                    stampedLocationText = captureLocation.formattedCoordinates(),
                    captureVersion = System.currentTimeMillis(),
                    captureLocation = captureLocation
                )
            } finally {
                stamped.recycle()
            }
        } finally {
            bitmap.recycle()
        }
    }

    /**
     * Foto lama tanpa [CapturedSlotPhoto.captureLocation]: pulihkan titik historis dari
     * EXIF Asli (lebih dahulu, tidak ikut tertimpa restamp lama), lalu file tersimpan.
     * Null berarti metadata tidak terbaca: lewati restamp agar metadata lama utuh.
     */
    private fun recoverLegacyCaptureLocation(photo: CapturedSlotPhoto): LocationState? {
        photo.originalUri?.let { uri ->
            val fromOriginal = readLocationFromUri(uri)
            if (fromOriginal != null) return fromOriginal
        }
        val localFile = File(photo.localPath)
        if (!localFile.exists()) return null
        return runCatching {
            extractLocationFromExif(ExifInterface(localFile.absolutePath))
        }.getOrNull()
    }

    private fun readLocationFromUri(uriString: String): LocationState? = runCatching {
        val uri = Uri.parse(uriString)
        val stream = if (uri.scheme == "content") {
            context.contentResolver.openInputStream(uri)
        } else {
            File(uri.path ?: uriString).takeIf { it.exists() }?.inputStream()
        }
        stream?.use { extractLocationFromExif(ExifInterface(it)) }
    }.getOrNull()

    private fun extractLocationFromExif(exif: ExifInterface): LocationState? {
        val latLong = exif.latLong
        val description = exif.getAttribute(ExifInterface.TAG_IMAGE_DESCRIPTION)?.trim().orEmpty()
        if (latLong == null) {
            if (exif.getAttribute(ExifInterface.TAG_MAKE) != "Timemark Sintelis") return null
            return LocationState(addressLine1 = description)
        }
        val (latitude, longitude) = latLong
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return LocationState(latitude, longitude, addressLine1 = description, hasGpsFix = true)
    }

    private fun readBitmap(uriString: String): Bitmap? = runCatching {
        val uri = Uri.parse(uriString)
        val stream = if (uri.scheme == "content") {
            context.contentResolver.openInputStream(uri)
        } else {
            File(uri.path ?: uriString).inputStream()
        }
        stream?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    /**
     * Pindahkan file foto dari folder lama ke folder baru saat label/urutan baris
     * berubah (edit/renumber). Mengembalikan baris dengan `localPath` & `mediaStoreUri`
     * yang diperbarui. Aman untuk data lama: setiap operasi dibungkus runCatching.
     */
    fun relocateRowsIfFolderChanged(
        workDateIso: String,
        oldRows: List<ScheduleRow>,
        newRows: List<ScheduleRow>
    ): List<ScheduleRow> {
        val oldById = oldRows.associateBy { it.rowId }
        return newRows.map { newRow ->
            val oldRow = oldById[newRow.rowId] ?: return@map newRow
            val oldFolder = buildRowFolderName(oldRow)
            val newFolder = buildRowFolderName(newRow)
            if (oldFolder == newFolder) return@map newRow

            val oldDir = File(context.filesDir, "photos/$workDateIso/$oldFolder")
            val newDir = File(context.filesDir, "photos/$workDateIso/$newFolder").apply { mkdirs() }
            val photos = newRow.photos.mapValues { (slotName, photo) ->
                val fileName = File(photo.localPath).name
                val source = File(oldDir, fileName).takeIf { it.exists() } ?: File(photo.localPath)
                val dest = File(newDir, fileName)
                runCatching {
                    if (source.exists() && source.absolutePath != dest.absolutePath) {
                        source.copyTo(dest, overwrite = true)
                        source.delete()
                    }
                    photo.mediaStoreUri?.let { uriStr ->
                        runCatching {
                            val values = ContentValues().apply {
                                put(
                                    MediaStore.Images.Media.RELATIVE_PATH,
                                    "Pictures/Timemark/$workDateIso/$newFolder"
                                )
                            }
                            context.contentResolver.update(
                                Uri.parse(uriStr), values, null, null
                            )
                        }
                    }
                }
                photo.copy(localPath = dest.absolutePath)
            }
            val inspections = newRow.inspectionPhotos.map { photo ->
                val fileName = File(photo.localPath).name
                val source = File(oldDir, fileName).takeIf { it.exists() } ?: File(photo.localPath)
                val dest = File(newDir, fileName)
                runCatching {
                    if (source.exists() && source.absolutePath != dest.absolutePath) {
                        source.copyTo(dest, overwrite = true)
                        source.delete()
                    }
                    photo.mediaStoreUri?.let { uriStr ->
                        runCatching {
                            val values = ContentValues().apply {
                                put(
                                    MediaStore.Images.Media.RELATIVE_PATH,
                                    "Pictures/Timemark/$workDateIso/$newFolder"
                                )
                            }
                            context.contentResolver.update(
                                Uri.parse(uriStr), values, null, null
                            )
                        }
                    }
                }
                photo.copy(localPath = dest.absolutePath)
            }
            runCatching { deleteIfEmpty(oldDir) }
            newRow.copy(photos = photos, inspectionPhotos = inspections)
        }
    }

    fun deleteCapturedPhoto(
        photo: CapturedSlotPhoto,
        deleteFromGallery: Boolean = true,
        deleteOriginal: Boolean = true
    ) {
        runCatching {
            val file = File(photo.localPath)
            if (file.exists()) {
                file.delete()
            }
            if (deleteFromGallery) deleteIfEmpty(file.parentFile)
        }
        if (deleteFromGallery) {
            buildList {
                photo.mediaStoreUri?.let { add(it) }
                if (deleteOriginal) photo.originalUri?.let { add(it) }
            }.forEach { uriStr ->
                val galleryDir = galleryDirOf(uriStr)
                runCatching {
                    context.contentResolver.delete(Uri.parse(uriStr), null, null)
                }
                deleteIfEmpty(galleryDir)
            }
        }
    }

    /** Folder fisik foto galeri (untuk dibersihkan bila kosong). */
    private fun galleryDirOf(uriStr: String): File? = runCatching {
        context.contentResolver.query(
            Uri.parse(uriStr),
            arrayOf(MediaStore.Images.Media.DATA),
            null, null, null
        )?.use { c -> if (c.moveToFirst()) c.getString(0)?.let { File(it).parentFile } else null }
    }.getOrNull()

    /** Hapus folder kosong naik sampai folder tanggal (berhenti di "Timemark"/"photos"). */
    private fun deleteIfEmpty(dir: File?) {
        var d = dir
        while (d != null && d.name != "Timemark" && d.name != "photos" && d.name != "Asli") {
            val empty = d.listFiles()?.isEmpty() == true
            if (!empty || !runCatching { d.delete() }.getOrDefault(false)) return
            d = d.parentFile
        }
    }

    fun exportSessionZip(session: SessionState): File {
        val exportDir = File(context.cacheDir, "exports")
        exportDir.mkdirs()
        val zipFile = File(exportDir, "Timemark_${session.workDateIso}.zip")
        if (zipFile.exists()) zipFile.delete()

        ZipOutputStream(FileOutputStream(zipFile)).use { zos ->
            val summary = mapOf(
                "workDateIso" to session.workDateIso,
                "exportedAt" to LocalDateTime.now().toString(),
                "rows" to session.rows.map { row ->
                    mapOf(
                        "order" to row.orderNumber,
                        "labelName" to row.labelName,
                        "assetName" to row.assetName,
                        "category" to row.category,
                        "durationMinutes" to row.effectiveDurationMinutes(),
                        "includeInspection" to row.includeInspection,
                        "photos" to PhotoSlot.ordered().associate { slot ->
                            slot.fileName to ScheduleCalculator
                                .slotDateTime(session.workDateIso, row, slot)
                                .toString()
                        },
                        "inspectionPhotos" to row.allInspectionPhotos().map { photo ->
                            mapOf(
                                "file" to File(photo.localPath).name,
                                "date" to session.workDateIso
                            )
                        }
                    )
                }
            )
            zos.putNextEntry(ZipEntry("schedule_export.json"))
            zos.write(gson.toJson(summary).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            for (row in session.rows) {
                val folder = buildRowFolderName(row)
                for (slot in PhotoSlot.ordered()) {
                    val photo = row.photoFor(slot) ?: continue
                    val file = File(photo.localPath)
                    if (!file.exists()) continue
                    zos.putNextEntry(ZipEntry("$folder/${slot.fileName}"))
                    file.inputStream().use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
                for (photo in row.allInspectionPhotos()) {
                    val file = File(photo.localPath)
                    if (!file.exists()) continue
                    zos.putNextEntry(ZipEntry("$folder/${file.name}"))
                    file.inputStream().use { input -> input.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        return zipFile
    }

    private fun buildRowFolderName(row: ScheduleRow): String {
        val prefix = String.format(java.util.Locale.US, "%02d", row.orderNumber)
        val safeLabel = ScheduleCalculator.sanitizeFolderName(row.labelName)
        return "${prefix}_$safeLabel"
    }

    private fun writeJpegWithExif(
        bitmap: Bitmap,
        destFile: File,
        presetDateTime: LocalDateTime,
        location: LocationState
    ) {
        val startedAt = SystemClock.elapsedRealtimeNanos()
        FileOutputStream(destFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, fos)
        }
        val exif = ExifInterface(destFile.absolutePath)
        val exifDate = ScheduleCalculator.formatExifTimestamp(presetDateTime)
        exif.setAttribute(ExifInterface.TAG_DATETIME, exifDate)
        exif.setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, exifDate)
        exif.setAttribute(ExifInterface.TAG_DATETIME_DIGITIZED, exifDate)
        exif.setAttribute(ExifInterface.TAG_MAKE, "Timemark Sintelis")
        exif.setAttribute(
            ExifInterface.TAG_IMAGE_DESCRIPTION,
            listOf(location.addressLine1, location.addressLine2).filter { it.isNotBlank() }.joinToString(", ")
        )
        if (location.hasCoordinates) {
            exif.setLatLong(checkNotNull(location.latitude), checkNotNull(location.longitude))
        }
        exif.saveAttributes()
        if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d("CaptureTiming", "jpeg_exif_ms=${(SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000}")
        }
    }

    private fun publishToMediaStore(
        sourceFile: File,
        relativePath: String,
        displayName: String
    ): Uri? {
        val startedAt = SystemClock.elapsedRealtimeNanos()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            // Bersihkan sisa entri lama (mis. dari Reset Baris) agar MediaStore tidak
            // membuat nama duplikat "0 (1).jpg" saat insert dengan DISPLAY_NAME sama.
            runCatching {
                resolver.delete(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    "${MediaStore.Images.Media.DISPLAY_NAME} = ? AND ${MediaStore.Images.Media.RELATIVE_PATH} = ?",
                    arrayOf(displayName, relativePath)
                )
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return null
            resolver.openOutputStream(uri)?.use { out ->
                sourceFile.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                Log.d("CaptureTiming", "media_publish_ms=${(SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000}")
            }
            uri
        } else {
            @Suppress("DEPRECATION")
            val publicRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val sub = relativePath.removePrefix("Pictures/")
            val targetDir = File(publicRoot, sub).apply { mkdirs() }
            val targetFile = File(targetDir, displayName)
            sourceFile.copyTo(targetFile, overwrite = true)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                @Suppress("DEPRECATION")
                put(MediaStore.Images.Media.DATA, targetFile.absolutePath)
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0) {
                Log.d("CaptureTiming", "media_publish_ms=${(SystemClock.elapsedRealtimeNanos() - startedAt) / 1_000_000}")
            }
            uri
        }
    }
}
