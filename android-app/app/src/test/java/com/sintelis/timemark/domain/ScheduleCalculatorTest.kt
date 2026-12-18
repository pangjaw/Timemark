package com.sintelis.timemark.domain

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ScheduleCalculatorTest {

    @Test
    fun `thirty minute asset produces exact 0, 50, 100 timestamps`() {
        val dt0 = ScheduleCalculator.slotDateTime("2026-11-12", 8 * 60, 30, PhotoSlot.ZERO)
        val dt50 = ScheduleCalculator.slotDateTime("2026-11-12", 8 * 60, 30, PhotoSlot.FIFTY)
        val dt100 = ScheduleCalculator.slotDateTime("2026-11-12", 8 * 60, 30, PhotoSlot.HUNDRED)

        assertEquals("08:00", ScheduleCalculator.formatTimeHHmm(dt0))
        assertEquals("08:15", ScheduleCalculator.formatTimeHHmm(dt50))
        assertEquals("08:30", ScheduleCalculator.formatTimeHHmm(dt100))
    }

    @Test
    fun `odd 45 minute asset splits fifty percent to exact 22m30s`() {
        val dt50 = ScheduleCalculator.slotDateTime("2026-11-12", 8 * 60, 45, PhotoSlot.FIFTY)
        assertEquals("08:22", ScheduleCalculator.formatTimeHHmm(dt50))
        assertEquals("2026:11:12 08:22:30", ScheduleCalculator.formatExifTimestamp(dt50))
    }

    @Test
    fun `split duration floors and gives remainder to last row`() {
        assertEquals(listOf(11, 11, 11, 12), (0..3).map { ScheduleCalculator.splitDuration(45, 4, it) })
        assertEquals(listOf(84, 84, 84, 84, 84), (0..4).map { ScheduleCalculator.splitDuration(420, 5, it) })
    }

    private fun row(id: String, assetId: Int, base: Int, locked: Int? = null) = ScheduleRow(
        id, 0, assetId, "A$assetId", "Sinyal", base, labelName = id,
        startMinuteOfDay = locked ?: 0, startTimeLocked = locked != null
    )

    @Test
    fun `pdse four rows share 420 minutes from 06_00`() {
        val c = ScheduleCalculator.rechainRows((1..4).map { row("p$it", 5, 420) }, 6 * 60)
        assertEquals(listOf(360, 465, 570, 675), c.map { it.startMinuteOfDay })
        assertEquals(780, ScheduleCalculator.endMinuteOfDay(c.last())) // 13:00
    }

    @Test
    fun `group may pass 18_00, capped at 24_00, next asset wraps to 06_00 same date`() {
        // PDSE 2 baris (210 mnt) mulai 17:00, lalu Axle Counter 45 mnt
        val rows = listOf(row("p1", 5, 420), row("p2", 5, 420), row("ac", 8, 45))
        val c = ScheduleCalculator.rechainRows(rows, 17 * 60)
        assertEquals(17 * 60, c[0].startMinuteOfDay)
        assertEquals(20 * 60 + 30, c[1].startMinuteOfDay)
        assertEquals(1439, ScheduleCalculator.endMinuteOfDay(c[1]))           // dipotong 23:59
        assertEquals(6 * 60, c[2].startMinuteOfDay)                          // wrap 06:00
        val end = ScheduleCalculator.slotDateTime("2026-11-15", c[1], PhotoSlot.HUNDRED)
        assertEquals("2026-11-15T23:59", end.toString())                     // tanggal tetap
    }

    @Test
    fun `next asset starting before 18_00 is not wrapped`() {
        val c = ScheduleCalculator.rechainRows(listOf(row("a", 8, 45), row("b", 6, 30)), 17 * 60)
        assertEquals(17 * 60 + 45, c[1].startMinuteOfDay)
    }

    @Test
    fun `serat optik is 30 minutes per row`() {
        val c = ScheduleCalculator.rechainRows((1..4).map { row("s$it", 37, 30) }, 6 * 60)
        assertEquals(listOf(30, 30, 30, 30), c.map { it.effectiveDurationMinutes() })
    }

    @Test
    fun `rechainRows chains sequential rows and respects locked manual rows`() {
        val r1 = ScheduleRow("1", 1, 8, "Axle Counter Siemens", "Sinyal", 45, labelName = "ZP 101A", startMinuteOfDay = 0)
        val r2 = ScheduleRow("2", 2, 37, "Serat Optik", "Telekomunikasi", 30, labelName = "OTB 1", startMinuteOfDay = 0)
        val r3Locked = ScheduleRow("3", 3, 18, "Penggerak Wesel Elektrik", "Sinyal", 45, labelName = "W12", startMinuteOfDay = 13 * 60, startTimeLocked = true)
        val r4 = ScheduleRow("4", 4, 14, "Location Case", "Sinyal", 30, labelName = "LC 1", startMinuteOfDay = 0)

        val chained = ScheduleCalculator.rechainRows(listOf(r1, r2, r3Locked, r4), 8 * 60)

        assertEquals(8 * 60, chained[0].startMinuteOfDay)          // 08:00
        assertEquals(8 * 60 + 45, chained[1].startMinuteOfDay)     // 08:45
        assertEquals(13 * 60, chained[2].startMinuteOfDay)         // 13:00 (locked)
        assertEquals(13 * 60 + 45, chained[3].startMinuteOfDay)    // 13:45 (chains after r3)
    }

    @Test
    fun `capture advances slot and delete rolls back preset slot`() {
        val dummy = CapturedSlotPhoto("a.jpg", null, "2026:11:12 08:00:00", "0,0")
        val row0 = ScheduleRow("1", 1, 8, "Axle Counter Siemens", "Sinyal", 45, labelName = "ZP", startMinuteOfDay = 8 * 60)

        val rowAfter0 = row0.copy(photos = mapOf(PhotoSlot.ZERO.name to dummy))
        assertEquals(PhotoSlot.FIFTY, ScheduleCalculator.nextSlotAfterCapture(rowAfter0, PhotoSlot.ZERO))

        val rowAfter50 = rowAfter0.copy(photos = rowAfter0.photos + (PhotoSlot.FIFTY.name to dummy))
        assertEquals(PhotoSlot.HUNDRED, ScheduleCalculator.nextSlotAfterCapture(rowAfter50, PhotoSlot.FIFTY))

        val rowAll = rowAfter50.copy(photos = rowAfter50.photos + (PhotoSlot.HUNDRED.name to dummy))
        assertNull(ScheduleCalculator.nextSlotAfterCapture(rowAll, PhotoSlot.HUNDRED))

        // Delete slot 50% -> rolls back preset to 50%
        val (rolledBackRow, activeSlot) = ScheduleCalculator.rollbackOnDelete(rowAll, PhotoSlot.FIFTY)
        assertEquals(PhotoSlot.FIFTY, activeSlot)
        assertNull(rolledBackRow.photoFor(PhotoSlot.FIFTY))
        assertTrue(rolledBackRow.photoFor(PhotoSlot.ZERO) != null)
        assertTrue(rolledBackRow.photoFor(PhotoSlot.HUNDRED) != null)
    }

    @Test
    fun `bundled data_acuan_tenaga_gabungan json loads all 38 assets`() {
        val jsonFile = File("src/main/assets/data_acuan_tenaga_gabungan.json")
        assertTrue("Missing asset JSON at ${jsonFile.absolutePath}", jsonFile.exists())
        val catalog = Gson().fromJson(jsonFile.readText(Charsets.UTF_8), AssetCatalog::class.java)
        assertEquals(38, catalog.aset.size)
        val seratOptik = catalog.aset.first { it.id == 37 }
        assertTrue(!seratOptik.isPerCore)
        assertEquals(30, seratOptik.waktu_menit)

        val resorOnly = ScheduleCalculator.filterOperationalAssets(catalog.aset, onlyResor = true)
        assertEquals(13, resorOnly.size)
        assertEquals(
            listOf(
                "Axle Counter Siemens",
                "Axle Counter Fraucher",
                "Peraga Sinyal Elektrik",
                "Peralatan Dalam Sinyal Elektrik",
                "CTC-CTS",
                "Pintu Perlintasan",
                "Penggerak Wesel Elektrik",
                "Point Lock",
                "Catu Daya",
                "PTDS (Telekomunikasi Di Stasiun)",
                "PTLS (Telekomunikasi Di Luar Stasiun)",
                "PTPP (Telekomunikasi Di Pintu Perlintasan)",
                "Serat Optik"
            ),
            resorOnly.map { it.nama }
        )
    }

    @Test
    fun `inspection mode formats date without time and supports multiple inspection photos`() {
        val dt = ScheduleCalculator.slotDateTime("2026-11-12", 8 * 60, 45, PhotoSlot.INSPECTION)
        assertEquals("Kamis, Nov 12 2026", ScheduleCalculator.formatWatermarkDateOnly(dt, DateFormatStyle.PILL_SHORT_MONTH))
        assertEquals("Kamis, 12 Nov, 2026", ScheduleCalculator.formatWatermarkDateOnly(dt, DateFormatStyle.DAY_COMMA_MONTH))

        val p1 = CapturedSlotPhoto("pemeriksaan_1.jpg", null, "2026-11-12", "0,0")
        val p2 = CapturedSlotPhoto("pemeriksaan_2.jpg", null, "2026-11-12", "0,0")
        val row = ScheduleRow(
            rowId = "1",
            orderNumber = 1,
            assetId = 8,
            assetName = "Axle Counter Siemens",
            category = "Sinyal",
            baseMinutes = 45,
            labelName = "ZP 211",
            startMinuteOfDay = 8 * 60,
            includeInspection = true,
            inspectionPhotos = listOf(p1, p2)
        )
        assertEquals(listOf(PhotoSlot.ZERO, PhotoSlot.FIFTY, PhotoSlot.HUNDRED), row.activeSlots())
        assertEquals(3, row.totalSlotsCount())
        assertEquals(2, row.allInspectionPhotos().size)
        assertEquals(8 * 60 + 45, ScheduleCalculator.endMinuteOfDay(row))
    }

    @Test
    fun `legacy session json missing inspectionPhotos deserializes safely without NPE`() {
        val legacyJson = """
            {
              "workDateIso": "2026-11-12",
              "globalStartMinuteOfDay": 480,
              "rows": [
                {
                  "rowId": "r1",
                  "orderNumber": 1,
                  "assetId": 8,
                  "assetName": "Axle Counter Siemens",
                  "category": "Sinyal",
                  "baseMinutes": 45,
                  "labelName": "Axle Counter Siemens",
                  "startMinuteOfDay": 480,
                  "photos": {}
                }
              ]
            }
        """.trimIndent()
        val parsed = Gson().fromJson(legacyJson, SessionState::class.java)
        val row = parsed.rows.first()
        assertEquals(0, row.allInspectionPhotos().size)
        assertEquals(0, row.capturedCount())
    }

    private fun sharedPhoto(tag: String) = CapturedSlotPhoto(
        localPath = "$tag.jpg", null, "2026:11:12 06:00:00", "0,0"
    )

    private fun stampedPhoto(
        tag: String,
        timestamp: String = "2026:11:12 06:00:00",
        originalUri: String? = null
    ) = CapturedSlotPhoto(
        localPath = "$tag.jpg", null, timestamp, "0,0", originalUri = originalUri
    )

    @Test
    fun `photo categories follow final shared versus per-row rule`() {
        listOf(5, 7, 17, 34, 35, 37).forEach {
            assertTrue("asset $it harus shared", ScheduleCalculator.usesSharedPhotos(it))
        }
        listOf(2, 3, 6, 8, 9, 10, 11, 12, 15, 16, 18, 36).forEach {
            assertTrue("asset $it harus per baris", !ScheduleCalculator.usesSharedPhotos(it))
        }
        assertTrue(ScheduleCalculator.isSharedSlot(PhotoSlot.ZERO))
        assertTrue(ScheduleCalculator.isSharedSlot(PhotoSlot.HUNDRED))
        assertTrue(!ScheduleCalculator.isSharedSlot(PhotoSlot.FIFTY))
    }

    @Test
    fun `spread targets are empty slots of same asset excluding source`() {
        val rows = (1..5).map { row("p$it", 5, 420) } + row("ac1", 8, 45)
        var session = SessionState("2026-11-12", rows = rows)
        assertEquals(
            listOf("p1", "p2", "p4", "p5"),
            ScheduleCalculator.spreadTargetRowIds(session, "p3", PhotoSlot.ZERO)
        )
        assertTrue(ScheduleCalculator.spreadTargetRowIds(session, "p3", PhotoSlot.FIFTY).isEmpty())
        assertTrue(ScheduleCalculator.spreadTargetRowIds(session, "ac1", PhotoSlot.ZERO).isEmpty())

        // Slot terisi tidak boleh jadi target; replace (slot sumber terisi) tidak menyebar.
        session = session.copy(
            rows = session.rows.map {
                if (it.rowId == "p2") it.copy(
                    photos = mapOf(PhotoSlot.ZERO.name to stampedPhoto("existing-p2"))
                ) else it
            }
        )
        assertEquals(
            listOf("p1", "p4", "p5"),
            ScheduleCalculator.spreadTargetRowIds(session, "p3", PhotoSlot.ZERO)
        )
        val occupied = session.copy(
            rows = session.rows.map {
                if (it.rowId == "p3") it.copy(
                    photos = mapOf(PhotoSlot.ZERO.name to stampedPhoto("existing-p3"))
                ) else it
            }
        )
        assertTrue(ScheduleCalculator.spreadTargetRowIds(occupied, "p3", PhotoSlot.ZERO).isEmpty())
    }

    @Test
    fun `capture 0 writes source plus distinct per-row stamped copies`() {
        val session = SessionState("2026-11-12", rows = (1..5).map { row("p$it", 5, 420) })
        val source = stampedPhoto("zero-p3", "2026:11:12 06:30:00", "asli-1")
        val spread = mapOf(
            "p1" to stampedPhoto("zero-p1", "2026:11:12 06:00:00", "asli-1"),
            "p2" to stampedPhoto("zero-p2", "2026:11:12 06:15:00", "asli-1"),
            "p4" to stampedPhoto("zero-p4", "2026:11:12 06:45:00", "asli-1"),
            "p5" to stampedPhoto("zero-p5", "2026:11:12 07:00:00", "asli-1")
        )
        val after = ScheduleCalculator.applySlotCapture(
            session, "p3", PhotoSlot.ZERO, source, spread
        )
        assertEquals(source, after.rows.first { it.rowId == "p3" }.photoFor(PhotoSlot.ZERO))
        assertEquals(spread["p1"], after.rows.first { it.rowId == "p1" }.photoFor(PhotoSlot.ZERO))
        assertEquals("2026:11:12 07:00:00", after.rows.first { it.rowId == "p5" }
            .photoFor(PhotoSlot.ZERO)?.capturedAtTimestamp)
        assertEquals(5, after.rows.count { it.photoFor(PhotoSlot.ZERO) != null })
        assertEquals(5, after.rows.map { it.photoFor(PhotoSlot.ZERO) }.distinct().size)
        assertTrue(after.rows.all { it.photoFor(PhotoSlot.HUNDRED) == null })
        assertTrue(after.rows.all { it.photoFor(PhotoSlot.FIFTY) == null })
    }

    @Test
    fun `capture 100 spreads independently without touching zero`() {
        val session0 = SessionState("2026-11-12", rows = (1..5).map { row("p$it", 5, 420) })
        val zeros = mapOf(
            "p1" to stampedPhoto("z1"), "p2" to stampedPhoto("z2"), "p3" to stampedPhoto("z3"),
            "p4" to stampedPhoto("z4"), "p5" to stampedPhoto("z5")
        )
        var session = ScheduleCalculator.applySlotCapture(
            session0, "p3", PhotoSlot.ZERO, zeros.getValue("p3"),
            zeros.filterKeys { it != "p3" }
        )
        val targets100 = ScheduleCalculator.spreadTargetRowIds(session, "p2", PhotoSlot.HUNDRED)
        assertEquals(listOf("p1", "p3", "p4", "p5"), targets100)
        val source100 = stampedPhoto("hundred-p2", "2026:11:12 06:15:00")
        val spread100 = targets100.associateWith { stampedPhoto("hundred-$it") }
        session = ScheduleCalculator.applySlotCapture(
            session, "p2", PhotoSlot.HUNDRED, source100, spread100
        )
        assertTrue(session.rows.all { it.photoFor(PhotoSlot.ZERO) == zeros.getValue(it.rowId) })
        assertEquals(5, session.rows.count { it.photoFor(PhotoSlot.HUNDRED) != null })
    }

    @Test
    fun `replace changes only chosen row and slot`() {
        var session = SessionState("2026-11-12", rows = (1..5).map { row("p$it", 5, 420) })
        val zeros = (1..5).associate { "p$it" to stampedPhoto("z$it") }
        session = ScheduleCalculator.applySlotCapture(
            session, "p3", PhotoSlot.ZERO, zeros.getValue("p3"), zeros.filterKeys { it != "p3" }
        )
        val hundreds = (1..5).associate { "p$it" to stampedPhoto("h$it") }
        session = ScheduleCalculator.applySlotCapture(
            session, "p2", PhotoSlot.HUNDRED, hundreds.getValue("p2"), hundreds.filterKeys { it != "p2" }
        )
        val before = session.rows.first { it.rowId == "p4" }.photoFor(PhotoSlot.ZERO)
        val newZero = stampedPhoto("newzero", "2026:11:12 06:45:00")
        // Replace: slot sumber terisi → spreadTargetRowIds kosong, spreadPhotos diabaikan.
        val targets = ScheduleCalculator.spreadTargetRowIds(session, "p4", PhotoSlot.ZERO)
        assertTrue(targets.isEmpty())
        session = ScheduleCalculator.applySlotCapture(
            session, "p4", PhotoSlot.ZERO, newZero, mapOf("p1" to newZero)
        )
        assertEquals(newZero, session.rows.first { it.rowId == "p4" }.photoFor(PhotoSlot.ZERO))
        assertTrue(before != session.rows.first { it.rowId == "p4" }.photoFor(PhotoSlot.ZERO))
        assertEquals(4, session.rows.count { it.photoFor(PhotoSlot.ZERO) == zeros.getValue(it.rowId) })
        assertTrue(session.rows.all { it.photoFor(PhotoSlot.HUNDRED) == hundreds.getValue(it.rowId) })
    }

    @Test
    fun `fifty slot always stays per row`() {
        val fifty = sharedPhoto("fifty")
        val session = SessionState("2026-11-12", rows = (1..3).map { row("p$it", 5, 420) })
        val after = ScheduleCalculator.applySlotCapture(session, "p1", PhotoSlot.FIFTY, fifty)
        assertEquals(fifty, after.rows.first { it.rowId == "p1" }.photoFor(PhotoSlot.FIFTY))
        assertEquals(2, after.rows.count { it.photoFor(PhotoSlot.FIFTY) == null })
    }

    @Test
    fun `per row assets never spread`() {
        val zero = sharedPhoto("zero")
        val rows = (1..2).map { row("ac$it", 8, 45) } + listOf(row("w1", 3, 45), row("pl1", 15, 45))
        val session = SessionState("2026-11-12", rows = rows)
        val after = ScheduleCalculator.applySlotCapture(session, "ac1", PhotoSlot.ZERO, zero)
        assertEquals(zero, after.rows.first { it.rowId == "ac1" }.photoFor(PhotoSlot.ZERO))
        assertNull(after.rows.first { it.rowId == "ac2" }.photoFor(PhotoSlot.ZERO))
        assertNull(after.rows.first { it.rowId == "w1" }.photoFor(PhotoSlot.ZERO))
        assertNull(after.rows.first { it.rowId == "pl1" }.photoFor(PhotoSlot.ZERO))
    }

    @Test
    fun `isPhotoUsedElsewhere detects references from other rows only`() {
        val shared = sharedPhoto("shared")
        val unique = sharedPhoto("unique")
        val r1 = row("p1", 5, 420).copy(
            photos = mapOf(PhotoSlot.ZERO.name to shared, PhotoSlot.FIFTY.name to unique)
        )
        val r2 = row("p2", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to shared))
        val session = SessionState("2026-11-12", rows = listOf(r1, r2))
        assertTrue(ScheduleCalculator.isPhotoUsedElsewhere(session, "p1", shared))
        assertTrue(!ScheduleCalculator.isPhotoUsedElsewhere(session, "p1", unique))
    }

    @Test
    fun `original uri is detected across rows so the shared Asli file is preserved`() {
        val a = stampedPhoto("a", "2026:11:12 06:00:00", "asli-1")
        val b = stampedPhoto("b", "2026:11:12 06:15:00", "asli-1")
        val c = stampedPhoto("c", "2026:11:12 06:30:00", "asli-2")
        val rows = listOf(
            row("p1", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to a)),
            row("p2", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to b)),
            row("p3", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to c))
        )
        val session = SessionState("2026-11-12", rows = rows)
        // Salinan sebar punya localPath berbeda → file boleh dihapus; Asli tetap dilindungi.
        assertTrue(!ScheduleCalculator.isPhotoUsedElsewhere(session, "p1", a))
        assertTrue(ScheduleCalculator.isOriginalUsedElsewhere(session, "p1", a))
        assertTrue(ScheduleCalculator.isOriginalUsedElsewhere(session, "p2", b))
        assertTrue(!ScheduleCalculator.isOriginalUsedElsewhere(session, "p3", c))
        assertTrue(!ScheduleCalculator.isPhotoUsedElsewhere(session, "p3", c))
    }

    @Test
    fun `retaking one spread row keeps the shared Asli used by other rows`() {
        val oldA = stampedPhoto("a", "2026:11:12 06:00:00", "asli-1")
        val oldB = stampedPhoto("b", "2026:11:12 06:15:00", "asli-1")
        var session = SessionState(
            "2026-11-12",
            rows = listOf(
                row("p1", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to oldA)),
                row("p2", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to oldB))
            )
        )
        // Keputusan retake diambil sebelum state diganti: Asli masih dipakai p2.
        assertTrue(ScheduleCalculator.isOriginalUsedElsewhere(session, "p1", oldA))
        val newA = stampedPhoto("new", "2026:11:12 06:00:00", "asli-2")
        session = ScheduleCalculator.applySlotCapture(session, "p1", PhotoSlot.ZERO, newA)
        assertEquals(
            "asli-1",
            session.rows.first { it.rowId == "p2" }.photoFor(PhotoSlot.ZERO)?.originalUri
        )
        assertEquals(newA, session.rows.first { it.rowId == "p1" }.photoFor(PhotoSlot.ZERO))
        assertTrue(!ScheduleCalculator.isOriginalUsedElsewhere(session, "p1", newA))
    }

    @Test
    fun `retake at same path and slot time gets a new thumbnail cache key`() {
        val path = "photos/2026-11-12/01_zp/0.jpg"
        val before = CapturedSlotPhoto(path, null, "2026:11:12 06:00:00", "0,0", captureVersion = 100L)
        val after = before.copy(captureVersion = 200L)
        assertEquals(before.localPath, after.localPath)
        assertEquals(before.capturedAtTimestamp, after.capturedAtTimestamp)
        assertNotEquals(
            thumbnailCacheKey(before.localPath, before.captureVersion, 160),
            thumbnailCacheKey(after.localPath, after.captureVersion, 160)
        )
    }

    @Test
    fun `legacy photo without capture version falls back to zero hint`() {
        val legacyJson = """
            {
              "workDateIso": "2026-11-12",
              "rows": [
                {
                  "rowId": "r1",
                  "orderNumber": 1,
                  "assetId": 8,
                  "assetName": "Axle Counter Siemens",
                  "category": "Sinyal",
                  "baseMinutes": 45,
                  "labelName": "Axle Counter Siemens",
                  "startMinuteOfDay": 480,
                  "photos": {
                    "ZERO": {
                      "localPath": "legacy/0.jpg",
                      "capturedAtTimestamp": "2026:11:12 08:00:00",
                      "stampedLocationText": "0,0"
                    }
                  }
                }
              ]
            }
        """.trimIndent()
        val photo = Gson().fromJson(legacyJson, SessionState::class.java)
            .rows.first().photoFor(PhotoSlot.ZERO)!!
        assertEquals(0L, photo.captureVersion)
    }

    @Test
    fun `serat optik spreads while pintu perlintasan and PTPP stay per row`() {
        val zero = stampedPhoto("zero")
        val serat = SessionState("2026-11-12", rows = (1..2).map { row("s$it", 37, 30) })
        assertEquals(
            listOf("s2"),
            ScheduleCalculator.spreadTargetRowIds(serat, "s1", PhotoSlot.ZERO)
        )
        val after = ScheduleCalculator.applySlotCapture(
            serat, "s1", PhotoSlot.ZERO, zero, mapOf("s2" to stampedPhoto("zero-s2"))
        )
        assertEquals(2, after.rows.count { it.photoFor(PhotoSlot.ZERO) != null })

        listOf(16, 36).forEach { assetId ->
            val rows = (1..2).map { idx -> row("a$assetId-$idx", assetId, 45) }
            val session = SessionState("2026-11-12", rows = rows)
            assertTrue(
                "asset $assetId harus per baris",
                ScheduleCalculator.spreadTargetRowIds(session, rows.first().rowId, PhotoSlot.ZERO).isEmpty()
            )
        }
    }

    @Test
    fun `photoRowUsageCount counts distinct rows not slot occurrences`() {
        val shared = sharedPhoto("shared")
        val rows = listOf(
            row("p1", 5, 420).copy(
                photos = mapOf(PhotoSlot.ZERO.name to shared, PhotoSlot.HUNDRED.name to shared)
            ),
            row("p2", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to shared)),
            row("p3", 5, 420)
        )
        assertEquals(2, ScheduleCalculator.photoRowUsageCount(rows, shared.localPath))
    }

    @Test
    fun `deleting one row slot keeps photo intact for other rows`() {
        val shared = sharedPhoto("shared")
        val r1 = row("p1", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to shared))
        val r2 = row("p2", 5, 420).copy(photos = mapOf(PhotoSlot.ZERO.name to shared))
        val session = SessionState("2026-11-12", rows = listOf(r1, r2))
        // File tidak dihapus karena masih dipakai p2; cukup hapus slot di p1.
        val (updatedRow, slot) = ScheduleCalculator.rollbackOnDelete(r1, PhotoSlot.ZERO)
        assertEquals(PhotoSlot.ZERO, slot)
        assertNull(updatedRow.photoFor(PhotoSlot.ZERO))
        val after = session.copy(rows = session.rows.map { if (it.rowId == "p1") updatedRow else it })
        assertEquals(shared, after.rows.first { it.rowId == "p2" }.photoFor(PhotoSlot.ZERO))
        assertTrue(!ScheduleCalculator.isPhotoUsedElsewhere(after, "p2", shared))
    }

    @Test
    fun `focus always returns captured row and next slot ignores spread state`() {
        assertEquals("p1", ScheduleCalculator.focusRowAfterCapture(row("p1", 5, 420)))
        assertEquals("ac2", ScheduleCalculator.focusRowAfterCapture(row("ac2", 8, 45)))
        val zero = sharedPhoto("zero")
        var session = SessionState("2026-11-12", rows = (1..3).map { row("p$it", 5, 420) })
        session = ScheduleCalculator.applySlotCapture(session, "p2", PhotoSlot.ZERO, zero)
        val display = session.rows.first { it.rowId == "p2" }
        assertEquals(PhotoSlot.FIFTY, ScheduleCalculator.nextSlotAfterCapture(display, PhotoSlot.ZERO))
    }

    @Test
    fun `legacy sharedPhotoMap field in old session json is ignored`() {
        val legacyJson = """
            {
              "workDateIso": "2026-11-12",
              "sharedPhotoMap": {
                "5": {"localPath": "old.jpg", "capturedAtTimestamp": "x", "stampedLocationText": "0,0"}
              },
              "rows": []
            }
        """.trimIndent()
        val parsed = Gson().fromJson(legacyJson, SessionState::class.java)
        assertTrue(parsed.rows.isEmpty())
    }

    @Test
    fun `rail drag maps pointer delta proportionally to content scroll`() {
        assertEquals(-300f, ScheduleCalculator.railScrollDeltaPx(-60f, 1000f, 200f))
        assertEquals(300f, ScheduleCalculator.railScrollDeltaPx(60f, 1000f, 200f))
        assertEquals(0f, ScheduleCalculator.railScrollDeltaPx(60f, 0f, 200f))
        assertEquals(0f, ScheduleCalculator.railScrollDeltaPx(60f, 1000f, 0f))
    }

    @Test
    fun `rail thumb tracks scroll offset continuously and stays clamped`() {
        assertEquals(0.35f, ScheduleCalculator.railScrollFraction(1, 50, 300f, 1000f))
        assertEquals(1f, ScheduleCalculator.railScrollFraction(20, 0, 300f, 1000f))
        assertEquals(0f, ScheduleCalculator.railScrollFraction(0, 0, 300f, 0f))
        assertEquals(0.2f, ScheduleCalculator.railThumbFraction(200, 1000f))
        assertEquals(1f, ScheduleCalculator.railThumbFraction(200, 100f))
    }
}
