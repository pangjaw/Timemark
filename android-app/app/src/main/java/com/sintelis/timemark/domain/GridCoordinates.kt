package com.sintelis.timemark.domain

import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * WGS84 UTM/MGRS formatting for the supported UTM latitude range [-80, 84).
 * UTM: "<zone><N|S> <easting> <northing>" (metres rounded to nearest metre)
 * UTM_BAND: "<zone><latitude band> <easting> <northing>"
 * MGRS: "<zone><latitude band><100k column><100k row><5-digit easting><5-digit northing>" (1 m)
 */
internal object GridCoordinates {
    private const val SEMI_MAJOR = 6378137.0
    private const val FLATTENING = 1.0 / 298.257223563
    private const val SCALE = 0.9996
    private val E2 = FLATTENING * (2.0 - FLATTENING)
    private val EP2 = E2 / (1.0 - E2)

    private const val MGRS_COLUMNS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val MGRS_ROWS = "ABCDEFGHJKLMNPQRSTUV"
    private const val LATITUDE_BANDS = "CDEFGHJKLMNPQRSTUVWX"

    fun format(latitude: Double, longitude: Double, style: String): String? {
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude < -80.0 || latitude >= 84.0) return null
        if (longitude < -180.0 || longitude > 180.0) return null
        if (style != "UTM" && style != "UTM_BAND" && style != "MGRS") return null

        val normalizedLongitude = if (longitude == 180.0) -180.0 else longitude
        val zone = zoneFor(latitude, normalizedLongitude)
        val band = latitudeBand(latitude)
        val (easting, northing) = utm(latitude, normalizedLongitude, zone)

        return when (style) {
            "UTM" -> {
                val hemisphere = if (latitude < 0.0) "S" else "N"
                "$zone$hemisphere ${easting.roundMetre()} ${northing.roundMetre()}"
            }
            "UTM_BAND" -> "$zone$band ${easting.roundMetre()} ${northing.roundMetre()}"
            else -> mgrs(zone, band, easting, northing)
        }
    }

    private fun zoneFor(latitude: Double, longitude: Double): Int {
        val zone = (floor((longitude + 180.0) / 6.0).toInt() + 1).coerceIn(1, 60)
        if (latitude >= 56.0 && latitude < 64.0 && longitude >= 3.0 && longitude < 12.0) {
            return 32
        }
        if (latitude >= 72.0 && latitude < 84.0) {
            when {
                longitude >= 0.0 && longitude < 9.0 -> return 31
                longitude >= 9.0 && longitude < 21.0 -> return 33
                longitude >= 21.0 && longitude < 33.0 -> return 35
                longitude >= 33.0 && longitude < 42.0 -> return 37
            }
        }
        return zone
    }

    private fun latitudeBand(latitude: Double): Char {
        val index = (floor((latitude + 80.0) / 8.0).toInt()).coerceIn(0, 19)
        return LATITUDE_BANDS[index]
    }

    private fun utm(latitude: Double, longitude: Double, zone: Int): Pair<Double, Double> {
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude)
        val lambda0 = Math.toRadians(zone * 6.0 - 183.0)
        val sinPhi = sin(phi)
        val cosPhi = cos(phi)
        val tanPhi = tan(phi)
        val n = SEMI_MAJOR / sqrt(1.0 - E2 * sinPhi * sinPhi)
        val t = tanPhi * tanPhi
        val c = EP2 * cosPhi * cosPhi
        val a = cosPhi * (lambda - lambda0)
        val a2 = a * a
        val a3 = a2 * a
        val a4 = a2 * a2
        val a5 = a4 * a
        val a6 = a3 * a3
        val e4 = E2 * E2
        val e6 = e4 * E2
        val m = SEMI_MAJOR * (
            (1.0 - E2 / 4.0 - 3.0 * e4 / 64.0 - 5.0 * e6 / 256.0) * phi -
                (3.0 * E2 / 8.0 + 3.0 * e4 / 32.0 + 45.0 * e6 / 1024.0) * sin(2.0 * phi) +
                (15.0 * e4 / 256.0 + 45.0 * e6 / 1024.0) * sin(4.0 * phi) -
                (35.0 * e6 / 3072.0) * sin(6.0 * phi)
            )
        val x = SCALE * n * (
            a + (1.0 - t + c) * a3 / 6.0 +
                (5.0 - 18.0 * t + t * t + 72.0 * c - 58.0 * EP2) * a5 / 120.0
            )
        val y = SCALE * (
            m + n * tanPhi * (
                a2 / 2.0 +
                    (5.0 - t + 9.0 * c + 4.0 * c * c) * a4 / 24.0 +
                    (61.0 - 58.0 * t + t * t + 600.0 * c - 330.0 * EP2) * a6 / 720.0
                )
            )
        val easting = 500000.0 + x
        val northing = if (latitude < 0.0) y + 10000000.0 else y
        return easting to northing
    }

    private fun mgrs(zone: Int, band: Char, easting: Double, northing: Double): String {
        val column = floor(easting / 100000.0).toInt()
        val row = floor(northing / 100000.0).toInt() % 20
        val columnLetter = MGRS_COLUMNS[((zone - 1) % 3) * 8 + column - 1]
        val rowOffset = if (zone % 2 == 0) 5 else 0
        val rowLetter = MGRS_ROWS[(row + rowOffset) % 20]
        val eastingDigits = (floor(easting).toLong() % 100000L).toString().padStart(5, '0')
        val northingDigits = (floor(northing).toLong() % 100000L).toString().padStart(5, '0')
        return "${zone.toString().padStart(2, '0')}$band$columnLetter$rowLetter$eastingDigits$northingDigits"
    }

    private fun Double.roundMetre(): Long = Math.round(this)
}
