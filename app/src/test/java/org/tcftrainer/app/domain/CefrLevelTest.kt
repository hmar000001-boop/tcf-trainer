package org.tcftrainer.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CefrLevelTest {
    @Test
    fun `rank mapping is stable for all CEFR levels`() {
        CefrLevel.entries.forEach { level ->
            assertEquals(level, CefrLevel.fromRank(level.rank))
            assertEquals(level, CefrLevel.fromName(level.name))
        }
    }

    @Test
    fun `unknown levels fall back safely`() {
        assertEquals(CefrLevel.A1, CefrLevel.fromRank(99))
        assertEquals(CefrLevel.A1, CefrLevel.fromName("UNKNOWN"))
        assertEquals(CefrLevel.A1, CefrLevel.fromName(null))
    }
}
