package com.jbncode.angelitord.utils

import com.jbncode.angelitord.models.AngelitoGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminTransferTest {

    @Test
    fun `el primer candidato es el miembro mas antiguo que no es el admin`() {
        val group = AngelitoGroup(adminId = "luis", members = listOf("ana", "luis", "eva"))
        assertEquals(listOf("ana", "eva"), group.adminCandidates())
    }

    @Test
    fun `un usuario eliminado no puede recibir la administracion`() {
        val group = AngelitoGroup(
            adminId = "luis",
            members = listOf("luis", "ana", "eva"),
            memberNames = mapOf("luis" to "Luis", "ana" to "", "eva" to "Eva")
        )
        assertEquals(listOf("eva"), group.adminCandidates())
    }

    @Test
    fun `avisa solo de los grupos recien recibidos`() {
        val result = findNewAdminGroups(
            previousAdmin = setOf("g1"),
            knownGroups = setOf("g1", "g2"),
            currentAdmin = setOf("g1", "g2", "recien_creado")
        )
        assertEquals(setOf("g2"), result)
    }

    @Test
    fun `la primera vez no avisa`() {
        assertTrue(findNewAdminGroups(null, setOf("g1"), setOf("g1")).isEmpty())
    }
}
