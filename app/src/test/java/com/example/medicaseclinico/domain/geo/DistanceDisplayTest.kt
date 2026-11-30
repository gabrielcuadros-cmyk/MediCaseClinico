package com.example.medicaseclinico.domain.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class DistanceDisplayTest {

    @Test
    fun `menos de un kilometro se muestra en metros enteros`() {
        assertEquals(DistanceDisplay.Meters(0), displayDistance(0.0))
        assertEquals(DistanceDisplay.Meters(120), displayDistance(119.6))
        assertEquals(DistanceDisplay.Meters(999), displayDistance(999.4))
    }

    @Test
    fun `desde un kilometro se muestra en kilometros con un decimal`() {
        assertEquals(DistanceDisplay.Kilometers(3.4), displayDistance(3_449.0))
        assertEquals(DistanceDisplay.Kilometers(12.0), displayDistance(12_020.0))
    }

    @Test
    fun `999 coma 6 metros no se escribe como 1000 metros`() {
        assertEquals(DistanceDisplay.Kilometers(1.0), displayDistance(999.6))
    }

    @Test
    fun `valores invalidos se tratan como cero`() {
        assertEquals(DistanceDisplay.Meters(0), displayDistance(-50.0))
        assertEquals(DistanceDisplay.Meters(0), displayDistance(Double.NaN))
        assertEquals(DistanceDisplay.Meters(0), displayDistance(Double.POSITIVE_INFINITY))
    }
}
