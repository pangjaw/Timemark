package com.sintelis.timemark.domain

import com.sintelis.timemark.ui.AddressDraft
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationStateTest {
    @Test
    fun legacyFallbackAndOldLockedCoordinatesAreDiscarded() {
        val oldLocation = LocationState(-6.597147, 106.806039, "Area Stasiun / Jalur KA", "Bogor")

        assertFalse(oldLocation.hasCoordinates)
        assertEquals(LocationState(), oldLocation.withoutDeviceFix())
        val locked = oldLocation.copy(isManualLocked = true, hasGpsFix = true, accuracyMeters = 8f)
        assertEquals(LocationState(), locked.withoutDeviceFix())

        val manualAddress = locked.copy(
            addressLine1 = "Alamat manual",
            addressLine2 = "Baris dua",
            isAddressManual = true
        )
        val cleaned = manualAddress.withoutDeviceFix()
        assertNull(cleaned.latitude)
        assertNull(cleaned.longitude)
        assertFalse(cleaned.hasGpsFix)
        assertFalse(cleaned.isManualLocked)
        assertNull(cleaned.accuracyMeters)
        assertEquals("Alamat manual", cleaned.addressLine1)
        assertEquals("Baris dua", cleaned.addressLine2)
        assertTrue(cleaned.isAddressManual)
    }

    @Test
    fun manualAddressDoesNotReplaceDeviceCoordinates() {
        val location = LocationState(-7.0, 110.0, "GPS", hasGpsFix = true)
        val draft = AddressDraft(true, SavedAddress("Alamat pilihan", "Baris dua"), true, emptyList())
        val updated = draft.applyTo(location)

        assertEquals(location.formattedCoordinates(), updated.formattedCoordinates())
        assertFalse(updated.isManualLocked)
        assertEquals("Alamat pilihan", updated.withoutDeviceFix().addressLine1)
        assertNull(updated.withoutDeviceFix().latitude)
        assertEquals("", draft.copy(isManual = false).applyTo(updated).addressLine1)
    }

    @Test
    fun coordinateFormattingCarriesRoundedAnglesAndOmitsManualAccuracy() {
        val point = LocationState(-12.999999999, 179.999999999, hasGpsFix = true, accuracyMeters = 3f)
        assertEquals("13°0'0\"S, 180°0'0\"E ±10 ft", point.watermarkCoordinates(CoordinateFormat.DMS, AccuracyUnit.FEET))
        assertEquals("13°00.0000'S, 180°00.0000'E", point.copy(isManualLocked = true).watermarkCoordinates(CoordinateFormat.DECIMAL_MINUTES, AccuracyUnit.METERS))
        assertEquals("", LocationState().watermarkCoordinates(CoordinateFormat.UTM, AccuracyUnit.OFF))
    }

    @Test
    fun freshFixMustStartAfterCameraOpenAndExpireAfterTenSeconds() {
        val opened = 1_000_000_000L
        val maxAge = CameraLocationPolicy.MAX_FIX_AGE_MS * 1_000_000L
        assertFalse(CameraLocationPolicy.isFresh(opened - 1L, opened, opened))
        assertTrue(CameraLocationPolicy.isFresh(opened, opened, opened))
        assertTrue(CameraLocationPolicy.isFresh(opened, opened, opened + maxAge))
        assertFalse(CameraLocationPolicy.isFresh(opened, opened, opened + maxAge + 1L))
        assertFalse(CameraLocationPolicy.isFresh(null, opened, opened))
        assertFalse(CameraLocationPolicy.isFresh(opened, null, opened))

        val gps = LocationState(-7.0, 110.0, "Alamat", hasGpsFix = true)
        val stale = opened + maxAge + 1L
        assertNull(CameraLocationPolicy.readySnapshot(gps, opened, opened, stale))
        assertEquals(gps, CameraLocationPolicy.readySnapshot(gps, opened, opened, opened + 1L))
        val legacyLocked = LocationState(-7.0, 110.0, "Alamat", isManualLocked = true)
        assertNull(CameraLocationPolicy.readySnapshot(legacyLocked, null, opened, opened + 1L))
        assertNull(CameraLocationPolicy.readySnapshot(legacyLocked.copy(hasGpsFix = true), null, opened, opened + 1L))
    }

    @Test
    fun shutterRequiresFreshGpsAndNoGpsSnapshotKeepsOnlyManualAddress() {
        val legacyLocked = LocationState(-7.0, 110.0, "Alamat GPS", isManualLocked = true)
        assertNull(CameraLocationPolicy.readySnapshot(legacyLocked, null, 1L, 2L))
        assertNull(CameraLocationPolicy.readySnapshot(legacyLocked.copy(isManualLocked = false), null, 1L, 2L))

        val manualAddress = LocationState(
            -7.0, 110.0, "Alamat manual", "Baris dua",
            isManualLocked = true, hasGpsFix = false, isAddressManual = true
        )
        val noGps = CameraLocationPolicy.snapshotWithoutGps(manualAddress)
        assertFalse(noGps.hasCoordinates)
        assertEquals("Alamat manual", noGps.addressLine1)
        assertEquals("Baris dua", noGps.addressLine2)
        assertTrue(noGps.isAddressManual)
        val automatic = CameraLocationPolicy.snapshotWithoutGps(
            manualAddress.copy(isAddressManual = false, addressLine1 = "Alamat lama")
        )
        assertEquals("", automatic.addressLine1)
        assertEquals("", automatic.addressLine2)
    }

    @Test
    fun deviceFixRefreshesSamePointAndOnlyDistanceControlsAddressLookup() {
        val current = LocationState(-7.0, 110.0, "Alamat lama", hasGpsFix = true, accuracyMeters = 20f)
        val addressPoint = -7.0 to 110.0
        val samePoint = CameraLocationPolicy.applyFix(current, -7.00001, 110.00001, 5f, addressPoint, canRetryAddress = false)
        assertEquals(-7.00001, samePoint.location.latitude!!, 1e-9)
        assertEquals(5f, samePoint.location.accuracyMeters)
        assertEquals("Alamat lama", samePoint.location.addressLine1)
        assertFalse(samePoint.resolveAddress)

        val nearbyStep = samePoint.location.copy(latitude = -7.0002, longitude = 110.0)
        val farPoint = CameraLocationPolicy.applyFix(nearbyStep, -7.0003, 110.0, 4f, addressPoint, canRetryAddress = false)
        assertEquals("", farPoint.location.addressLine1)
        assertTrue(farPoint.resolveAddress)

        val blankRetry = CameraLocationPolicy.applyFix(current.copy(addressLine1 = ""), -7.00001, 110.0, 3f, null, canRetryAddress = true)
        assertTrue(blankRetry.resolveAddress)
        assertEquals("", blankRetry.location.addressLine1)

        val manualAddress = CameraLocationPolicy.applyFix(current.copy(isAddressManual = true), -7.02, 110.02, 4f, null, canRetryAddress = true)
        assertEquals("Alamat lama", manualAddress.location.addressLine1)
        assertEquals(-7.02, manualAddress.location.latitude!!, 1e-9)
        assertFalse(manualAddress.resolveAddress)

        val legacyLocked = current.copy(isManualLocked = true, latitude = -8.0, longitude = 111.0)
        val replaced = CameraLocationPolicy.applyFix(legacyLocked, -7.0, 110.0, 2f, null, canRetryAddress = true, force = true)
        assertEquals(-7.0, replaced.location.latitude!!, 1e-9)
        assertEquals(110.0, replaced.location.longitude!!, 1e-9)
        assertFalse(replaced.location.isManualLocked)
        assertTrue(replaced.location.hasGpsFix)
        assertTrue(replaced.resolveAddress)
    }

    @Test
    fun historicalLockedSnapshotStillRendersCoordinatesAndAddress() {
        val historical = LocationState(
            -7.0, 110.0, "Alamat historis", "Baris dua",
            isManualLocked = true, hasGpsFix = false, isAddressManual = true, accuracyMeters = 4f
        )
        assertTrue(historical.hasCoordinates)
        assertEquals("-7.000000, 110.000000", historical.formattedCoordinates())
        assertEquals(
            "-7.000000, 110.000000",
            historical.watermarkCoordinates(CoordinateFormat.DECIMAL_6, AccuracyUnit.METERS)
        )
        assertEquals("Alamat historis", historical.addressLine1)
    }
}
