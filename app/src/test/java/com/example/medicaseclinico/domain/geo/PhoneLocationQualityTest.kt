package com.example.medicaseclinico.domain.geo

import com.example.medicaseclinico.domain.model.PhoneLocation
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneLocationQualityTest {

    private fun location(timestamp: Long, accuracy: Float? = null) =
        PhoneLocation(latitude = -16.43, longitude = -71.52, accuracyMeters = accuracy, timestamp = timestamp)

    @Test
    fun `la primera lectura siempre se acepta`() {
        assertTrue(location(timestamp = 1_000L).isBetterThan(null))
    }

    @Test
    fun `una lectura mucho mas nueva reemplaza a la anterior aunque sea menos precisa`() {
        val current = location(timestamp = 0L, accuracy = 5f)

        assertTrue(location(timestamp = 20_000L, accuracy = 80f).isBetterThan(current))
    }

    @Test
    fun `una lectura mucho mas vieja no reemplaza a la actual`() {
        val current = location(timestamp = 60_000L, accuracy = 80f)

        assertFalse(location(timestamp = 0L, accuracy = 5f).isBetterThan(current))
    }

    @Test
    fun `de la misma epoca gana la mas precisa`() {
        val gps = location(timestamp = 1_000L, accuracy = 6f)
        val network = location(timestamp = 2_000L, accuracy = 60f)

        assertFalse(network.isBetterThan(gps))
        assertTrue(gps.isBetterThan(network))
    }

    @Test
    fun `sin precision informada se considera la menos precisa`() {
        val withAccuracy = location(timestamp = 1_000L, accuracy = 30f)
        val without = location(timestamp = 2_000L, accuracy = null)

        assertFalse(without.isBetterThan(withAccuracy))
    }
}
