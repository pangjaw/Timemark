package com.sintelis.timemark.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GridCoordinatesTest {
    private fun assertFormats(
        latitude: Double,
        longitude: Double,
        utm: String,
        utmBand: String,
        mgrs: String
    ) {
        assertEquals("UTM", utm, GridCoordinates.format(latitude, longitude, "UTM"))
        assertEquals("UTM_BAND", utmBand, GridCoordinates.format(latitude, longitude, "UTM_BAND"))
        assertEquals("MGRS", mgrs, GridCoordinates.format(latitude, longitude, "MGRS"))
    }

    @Test
    fun `matches independent WGS84 references`() {
        // References: PROJ (UTM) and GeographicLib mgrs (MGRS).
        assertFormats(
            -6.597147, 106.806039,
            "48S 699677 9270423", "48M 699677 9270423", "48MXT9967770423"
        )
        assertFormats(
            38.8977, -77.0365,
            "18N 323394 4307396", "18S 323394 4307396", "18SUJ2339407395"
        )
        assertFormats(
            0.0, 0.0,
            "31N 166021 0", "31N 166021 0", "31NAA6602100000"
        )
        assertFormats(
            -33.8688, 151.2093,
            "56S 334369 6250948", "56H 334369 6250948", "56HLH3436850948"
        )
        assertFormats(
            51.4779, -0.0015,
            "30N 708213 5707236", "30U 708213 5707236", "30UYC0821307235"
        )
    }

    @Test
    fun `norway exception uses zone 32V at its inclusive west and south edges`() {
        assertFormats(
            60.3913, 5.3221,
            "32N 297354 6700648", "32V 297354 6700648", "32VKN9735300648"
        )
        assertFormats(
            56.0, 3.0,
            "32N 126050 6222336", "32V 126050 6222336", "32VJH2604922336"
        )
        assertFormats(
            63.9999, 3.0,
            "32N 206857 7110816", "32V 206857 7110816", "32VKS0685610816"
        )
    }

    @Test
    fun `norway exception stops outside 56 to 64 north and 3 to 12 east`() {
        assertFormats(
            55.9999, 3.0,
            "31N 500000 6206068", "31U 500000 6206068", "31UEC0000006068"
        )
        assertFormats(
            56.0, 2.9999,
            "31N 499994 6206080", "31V 499994 6206080", "31VDC9999306079"
        )
        assertFormats(
            64.0, 3.0,
            "31N 500000 7097014", "31W 500000 7097014", "31WEL0000097014"
        )
    }

    @Test
    fun `svalbard exceptions reassign zones 31 33 35 and 37 in band X`() {
        assertFormats(
            78.2232, 15.6469,
            "33N 514739 8683360", "33X 514739 8683360", "33XWG1473883360"
        )
        assertFormats(
            78.0, 6.0,
            "31N 569600 8660152", "31X 569600 8660152", "31XEG6960060152"
        )
        assertFormats(
            78.0, 9.0,
            "33N 360974 8665497", "33X 360974 8665497", "33XUG6097365496"
        )
        assertFormats(
            78.0, 21.0,
            "35N 360974 8665497", "35X 360974 8665497", "35XLG6097365496"
        )
        assertFormats(
            78.0, 33.0,
            "37N 360974 8665497", "37X 360974 8665497", "37XCG6097365496"
        )
        assertFormats(
            78.0, 42.0,
            "38N 430400 8660152", "38X 430400 8660152", "38XMM3039960152"
        )
    }

    @Test
    fun `svalbard exception applies only from 72 north`() {
        assertFormats(
            72.0, 8.9999,
            "31N 706633 7999233", "31X 706633 7999233", "31XGV0663399233"
        )
        assertFormats(
            71.9999, 9.0,
            "32N 500000 7988921", "32W 500000 7988921", "32WNE0000088921"
        )
    }

    @Test
    fun `equator is northern hemisphere while just south is southern band M`() {
        assertFormats(
            -0.0001, 0.0,
            "31S 166021 9999989", "31M 166021 9999989", "31MAV6602199988"
        )
        assertEquals("31N 166021 0", GridCoordinates.format(0.0, 0.0, "UTM"))
    }

    @Test
    fun `antimeridian and six degree zone boundaries normalize consistently`() {
        assertFormats(
            0.0, -180.0,
            "1N 166021 0", "1N 166021 0", "01NAA6602100000"
        )
        assertFormats(
            0.0, 180.0,
            "1N 166021 0", "1N 166021 0", "01NAA6602100000"
        )
        assertFormats(
            0.0, 6.0,
            "32N 166021 0", "32N 166021 0", "32NJF6602100000"
        )
        assertFormats(
            45.0, -179.9999,
            "1N 263562 4987329", "1T 263562 4987329", "01TBK6356187329"
        )
        assertFormats(
            -45.0, 179.9999,
            "60S 736438 5012671", "60G 736438 5012671", "60GYR3643812670"
        )
    }

    @Test
    fun `supported latitude limits are -80 inclusive and 84 exclusive`() {
        assertFormats(
            -80.0, 0.0,
            "31S 441868 1116915", "31C 441868 1116915", "31CDM4186716915"
        )
        assertFormats(
            83.999, 0.0,
            "31N 465000 9328894", "31X 465000 9328894", "31XDP6499928893"
        )
    }

    @Test
    fun `polar coordinates are unsupported for every style`() {
        listOf("UTM", "UTM_BAND", "MGRS").forEach { style ->
            assertNull(GridCoordinates.format(84.0, 0.0, style))
            assertNull(GridCoordinates.format(85.0, 0.0, style))
            assertNull(GridCoordinates.format(90.0, 0.0, style))
            assertNull(GridCoordinates.format(-80.001, 0.0, style))
            assertNull(GridCoordinates.format(-90.0, 0.0, style))
        }
    }

    @Test
    fun `invalid coordinates and unknown styles return null`() {
        assertNull(GridCoordinates.format(Double.NaN, 0.0, "UTM"))
        assertNull(GridCoordinates.format(0.0, Double.NaN, "UTM"))
        assertNull(GridCoordinates.format(Double.POSITIVE_INFINITY, 0.0, "UTM"))
        assertNull(GridCoordinates.format(0.0, Double.NEGATIVE_INFINITY, "UTM"))
        assertNull(GridCoordinates.format(0.0, 180.0001, "UTM"))
        assertNull(GridCoordinates.format(0.0, -180.0001, "UTM"))
        assertNull(GridCoordinates.format(0.0, 0.0, "utm"))
        assertNull(GridCoordinates.format(0.0, 0.0, "UNKNOWN"))
        assertNull(GridCoordinates.format(0.0, 0.0, ""))
    }
}
