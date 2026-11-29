package com.competra.domain.models.diary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SportTypeTest {

    @Test
    fun `known names are parsed`() {
        SportType.entries.forEach { assertEquals(it, SportType.fromName(it.name)) }
    }

    @Test
    fun `unknown or missing name gives null instead of throwing`() {
        assertNull(SportType.fromName("SWIMMING"))
        assertNull(SportType.fromName("running"))
        assertNull(SportType.fromName(""))
        assertNull(SportType.fromName(null))
    }
}
