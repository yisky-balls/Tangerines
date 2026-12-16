package com.yifeng.tangerines

import com.yifeng.tangerines.data.local.TangerinesDatabase
import com.yifeng.tangerines.data.remote.TrackerAction
import com.yifeng.tangerines.domain.LocalOfflineParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TrackerQueueAndFastPathTest {

    private val foods = TangerinesDatabase.STARTER_FOODS

    @Test
    fun fastPathResolvesUnambiguousDatabaseMealsInstantly() {
        val single = LocalOfflineParser.tryInstantDatabaseAdd("2 mandarini", foods)
        assertNotNull(single)
        assertEquals(TrackerAction.ADD, single!!.action)
        assertEquals("Mandarino", single.items.first().name)
        assertEquals(160.0, single.items.first().grams, 0.01)

        val multi = LocalOfflineParser.tryInstantDatabaseAdd("200g pollo e 100g riso basmati", foods)
        assertNotNull(multi)
        assertEquals(2, multi!!.items.size)
        assertEquals("Petto di pollo", multi.items[0].name)
        assertEquals("Riso basmati", multi.items[1].name)
    }

    @Test
    fun fastPathSafelyBypassesUnknownCompositeEditsQuestionsAndWeight() {
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("37g tonno con olio", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("150g carbonara", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("togli un mandarino", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("il pollo era 200g", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("no hai usato olio EVO", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("quante calorie mi mancano?", foods))
        assertNull(LocalOfflineParser.tryInstantDatabaseAdd("peso 64,4 e 2 mandarini", foods))
    }
}
