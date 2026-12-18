package com.sintelis.timemark.data

import com.google.gson.Gson
import com.sintelis.timemark.domain.AccuracyUnit
import com.sintelis.timemark.domain.CoordinateFormat
import com.sintelis.timemark.domain.SessionState
import com.sintelis.timemark.domain.watermarkCoordinates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionMigrationTest {
    private val gson = Gson()
    private val today = "2026-12-15"

    private fun migrate(json: String): SessionState =
        normalizeLoadedSession(gson.fromJson(json, SessionState::class.java), today)

    private fun legacySession(isAddressManual: Boolean): String = """
        {
          "workDateIso": "$today",
          "globalStartMinuteOfDay": 360,
          "lastOpenedIso": "$today",
          "watermarkSchemaVersion": 2,
          "location": {
            "latitude": -6.597147,
            "longitude": 106.806039,
            "addressLine1": "Alamat lama",
            "addressLine2": "Bogor",
            "isManualLocked": true,
            "hasGpsFix": true,
            "isAddressManual": $isAddressManual,
            "accuracyMeters": 8.0
          },
          "rows": [
            {
              "rowId": "row-1",
              "orderNumber": 1,
              "assetId": 1,
              "assetName": "Rel",
              "category": "Jalur",
              "baseMinutes": 10,
              "labelName": "Rel",
              "startMinuteOfDay": 360,
              "photos": {
                "ZERO": {
                  "localPath": "photo.jpg",
                  "capturedAtTimestamp": "2026:12:15 06:00:00",
                  "stampedLocationText": "-7.000000, 110.000000",
                  "captureLocation": {
                    "latitude": -7.0,
                    "longitude": 110.0,
                    "addressLine1": "Alamat historis",
                    "addressLine2": "Jawa Tengah",
                    "isManualLocked": true,
                    "hasGpsFix": false,
                    "isAddressManual": false,
                    "accuracyMeters": null
                  }
                }
              }
            }
          ]
        }
    """.trimIndent()

    @Test
    fun lockedSessionMigrationClearsActivePointAndAutoAddressButKeepsHistory() {
        val migrated = migrate(legacySession(isAddressManual = false))
        val active = migrated.location

        assertNull(active.latitude)
        assertNull(active.longitude)
        assertFalse(active.hasCoordinates)
        assertFalse(active.hasGpsFix)
        assertFalse(active.isManualLocked)
        assertNull(active.accuracyMeters)
        assertEquals("", active.addressLine1)
        assertEquals("", active.addressLine2)

        val history = migrated.rows.single().photos.getValue("ZERO").captureLocation!!
        assertTrue(history.hasCoordinates)
        assertEquals("-7.000000, 110.000000", history.formattedCoordinates())
        assertEquals(
            "-7.000000, 110.000000",
            history.watermarkCoordinates(CoordinateFormat.DECIMAL_6, AccuracyUnit.OFF)
        )
        assertEquals("Alamat historis", history.addressLine1)
        assertEquals("Jawa Tengah", history.addressLine2)
    }

    @Test
    fun lockedSessionMigrationKeepsManualAddressWithoutOldPoint() {
        val migrated = migrate(legacySession(isAddressManual = true))
        val active = migrated.location

        assertNull(active.latitude)
        assertNull(active.longitude)
        assertFalse(active.hasGpsFix)
        assertFalse(active.isManualLocked)
        assertNull(active.accuracyMeters)
        assertEquals("Alamat lama", active.addressLine1)
        assertEquals("Bogor", active.addressLine2)
        assertTrue(active.isAddressManual)

        val history = migrated.rows.single().photos.getValue("ZERO").captureLocation!!
        assertTrue(history.hasCoordinates)
    }
}
