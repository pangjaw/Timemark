package com.sintelis.timemark.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CoordinateFormat(val label: String) {
    DEGREES("Derajat + arah"),
    DMS("Derajat, menit, detik"),
    DECIMAL_MINUTES("Derajat, menit desimal"),
    DECIMAL_6("Desimal (6 digit)"),
    DECIMAL_4("Desimal (4 digit)"),
    UTM("UTM"),
    MGRS("MGRS"),
    UTM_BAND("UTM band")
}

enum class AccuracyUnit(val label: String) { OFF("Off"), FEET("ft"), METERS("m") }

enum class WatermarkAccent(val label: String, val argb: Int) {
    ORANGE("Oranye", 0xFFFF7A00.toInt()),
    GOLD("Kuning", 0xFFFFC233.toInt()),
    BLUE("Biru", 0xFF199AFF.toInt()),
    WHITE("Putih", 0xFFFFFFFF.toInt());

    val hex: String get() = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
}

const val WatermarkLogoSizeFraction = 0.20f
const val WatermarkLogoGapFraction = 0.02f

fun LocationState.watermarkCoordinates(format: CoordinateFormat, accuracyUnit: AccuracyUnit): String {
    if (!hasCoordinates) return ""
    val lat = checkNotNull(latitude)
    val lng = checkNotNull(longitude)
    val coordinates = when (format) {
        CoordinateFormat.DECIMAL_6 -> formattedCoordinates()
        CoordinateFormat.DECIMAL_4 -> String.format(Locale.US, "%.4f, %.4f", lat, lng)
        CoordinateFormat.DEGREES, CoordinateFormat.DMS, CoordinateFormat.DECIMAL_MINUTES ->
            "${formatAngle(lat, if (lat < 0) 'S' else 'N', format)}, ${formatAngle(lng, if (lng < 0) 'W' else 'E', format)}"
        CoordinateFormat.UTM, CoordinateFormat.MGRS, CoordinateFormat.UTM_BAND ->
            GridCoordinates.format(lat, lng, format.name) ?: "${formattedCoordinates()} (desimal)"
    }
    val accuracy = accuracyMeters?.takeIf { !isManualLocked && it.isFinite() && it >= 0 } ?: return coordinates
    return when (accuracyUnit) {
        AccuracyUnit.OFF -> coordinates
        AccuracyUnit.FEET -> "$coordinates ±${(accuracy * 3.28084).roundToInt()} ft"
        AccuracyUnit.METERS -> "$coordinates ±${accuracy.roundToInt()} m"
    }
}

private fun formatAngle(value: Double, direction: Char, format: CoordinateFormat): String {
    val angle = abs(value)
    return when (format) {
        CoordinateFormat.DEGREES -> String.format(Locale.US, "%.6f°%c", angle, direction)
        CoordinateFormat.DMS -> {
            val seconds = (angle * 3600).roundToInt()
            "${seconds / 3600}°${seconds / 60 % 60}'${seconds % 60}\"$direction"
        }
        else -> {
            val tenThousandths = (angle * 600_000).roundToInt()
            String.format(Locale.US, "%d°%07.4f'%c", tenThousandths / 600_000, tenThousandths % 600_000 / 10_000.0, direction)
        }
    }
}
