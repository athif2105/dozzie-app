package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileUtilsTest {

    @Test
    fun `single name returns that name`() {
        assertEquals("John", firstNameFrom("John"))
    }

    @Test
    fun `two names returns first name only`() {
        assertEquals("John", firstNameFrom("John Smith"))
    }

    @Test
    fun `leading and trailing spaces are trimmed`() {
        assertEquals("John", firstNameFrom("  John  "))
    }

    @Test
    fun `extra spaces between names still returns first name`() {
        assertEquals("John", firstNameFrom("John  Smith"))
    }

    @Test
    fun `empty string returns empty string`() {
        assertEquals("", firstNameFrom(""))
    }
}
