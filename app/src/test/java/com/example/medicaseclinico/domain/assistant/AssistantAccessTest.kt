package com.example.medicaseclinico.domain.assistant

import com.example.medicaseclinico.domain.model.CaseAccess
import com.example.medicaseclinico.domain.model.UserPermissions
import com.example.medicaseclinico.domain.model.UserRole
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantAccessTest {

    private fun guest(permissions: UserPermissions) = CaseAccess.Guest(
        ownerId = "dueno",
        userId = "registro1",
        role = UserRole.CAREGIVER,
        permissions = permissions
    )

    @Test
    fun `la duena puede usar el asistente`() {
        assertTrue(CaseAccess.Owner(uid = "yo").canUseAssistant())
    }

    @Test
    fun `un invitado con temperatura, ubicacion y alertas puede usarlo`() {
        val access = guest(
            UserPermissions(monitorTemperature = true, viewLocation = true, receiveCriticalAlerts = true)
        )

        assertTrue(access.canUseAssistant())
    }

    @Test
    fun `a un invitado al que le falta un permiso no se le ofrece`() {
        val withoutLocation = guest(UserPermissions(monitorTemperature = true, receiveCriticalAlerts = true))
        val withoutAlerts = guest(UserPermissions(monitorTemperature = true, viewLocation = true))
        val withoutTemperature = guest(UserPermissions(viewLocation = true, receiveCriticalAlerts = true))

        assertFalse(withoutLocation.canUseAssistant())
        assertFalse(withoutAlerts.canUseAssistant())
        assertFalse(withoutTemperature.canUseAssistant())
    }

    @Test
    fun `un acceso revocado no puede usarlo`() {
        assertFalse(CaseAccess.Revoked.canUseAssistant())
    }
}
