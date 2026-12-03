package com.athif.dozzie

import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStageTest {

    @Test fun `below 8 s is stage 0`() {
        assertEquals(0, readingStage(7_999L))
        assertEquals(0, readingStage(0L))
    }

    @Test fun `at 8 s is stage 1`() {
        assertEquals(1, readingStage(8_000L))
        assertEquals(1, readingStage(14_999L))
    }

    @Test fun `at 15 s is stage 2`() {
        assertEquals(2, readingStage(15_000L))
        assertEquals(2, readingStage(60_000L))
    }
}
