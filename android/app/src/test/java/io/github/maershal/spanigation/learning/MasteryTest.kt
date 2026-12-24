package io.github.maershal.spanigation.learning

import io.github.maershal.spanigation.domain.learning.Mastery
import org.junit.Assert.assertEquals
import org.junit.Test

class MasteryTest {
    @Test
    fun formIsSureOnceItWaitsLongerThanAWeek() {
        assertEquals(Mastery.NEW, Mastery.of(null))
        assertEquals(List(4) { Mastery.LEARNING } + List(4) { Mastery.SURE }, (0..7).map(Mastery::of))
    }
}
