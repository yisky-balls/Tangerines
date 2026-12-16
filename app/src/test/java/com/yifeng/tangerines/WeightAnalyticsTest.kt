package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.WeightEntryEntity
import com.yifeng.tangerines.domain.WeightAnalytics
import com.yifeng.tangerines.domain.WeightInputParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeightAnalyticsTest {

    @Test
    fun computesTrueCalendarSevenDayRollingAverage() {
        val entries = listOf(
            WeightEntryEntity(dateIso = "2026-11-16", weightKg = 62.0),
            WeightEntryEntity(dateIso = "2026-11-20", weightKg = 62.6),
            WeightEntryEntity(dateIso = "2026-11-22", weightKg = 62.8),
            WeightEntryEntity(dateIso = "2026-11-23", weightKg = 63.0)
        )

        val summary = WeightAnalytics.computeSummary(entries)

        assertEquals(63.0, summary.latestKg ?: 0.0, 0.001)
        assertEquals(1.0, summary.deltaFromStartKg ?: 0.0, 0.001)
        assertEquals(62.8, summary.sevenDayAvgKg ?: 0.0, 0.001)
        assertEquals(4, summary.points.size)
        assertEquals(0.2, summary.points.last().deltaPrevKg ?: 0.0, 0.001)
    }

    @Test
    fun parsesWeightChatAndVoiceInputsInBothOrdersWithoutFoodFalsePositives() {
        assertEquals(62.8, WeightInputParser.parseWeightKg("peso 62.8") ?: 0.0, 0.001)
        assertEquals(64.4, WeightInputParser.parseWeightKg("64,4 peso") ?: 0.0, 0.001)
        assertEquals(64.4, WeightInputParser.parseWeightKg("64.4 di peso") ?: 0.0, 0.001)
        assertEquals(64.4, WeightInputParser.parseWeightKg("64,4 kg peso") ?: 0.0, 0.001)
        assertEquals(64.4, WeightInputParser.parseWeightKg("oggi 64,4 peso") ?: 0.0, 0.001)
        assertEquals(64.4, WeightInputParser.parseWeightKg("stamattina peso: 64,4") ?: 0.0, 0.001)
        assertEquals(63.05, WeightInputParser.parseWeightKg("oggi peso 63,05 kg") ?: 0.0, 0.001)
        assertEquals(62.9, WeightInputParser.parseWeightKg("mi sono pesato 62,9") ?: 0.0, 0.001)
        assertEquals(62.5, WeightInputParser.parseWeightKg("62,5 kg") ?: 0.0, 0.001)

        // Must NOT hijack normal meal inputs or compound meal+weight messages!
        assertNull(WeightInputParser.parseWeightKg("200g pollo"))
        assertNull(WeightInputParser.parseWeightKg("0.5 kg pollo"))
        assertNull(WeightInputParser.parseWeightKg("2 mandarini"))
        assertNull(WeightInputParser.parseWeightKg("peso 5 kg"))
        assertNull(WeightInputParser.parseWeightKg("peso 64,4 e 2 mandarini"))
    }
}
