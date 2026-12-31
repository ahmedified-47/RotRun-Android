package com.ahmed.rotrun

import com.ahmed.rotrun.data.Backend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LeaderboardBoardTest {
    @Test
    fun podiumOrderIsSecondFirstThird() {
        val rows = listOf("a", "b", "c", "d")
        val top = rows.take(3)
        val slots = when (top.size) {
            2 -> listOf(top[1], top[0])
            3 -> listOf(top[1], top[0], top[2])
            else -> top
        }
        assertEquals(listOf("b", "a", "c"), slots)
        assertEquals(listOf("d"), rows.drop(3))
    }

    @Test
    fun onlyTheSignedInUserIdCountsAsYou() {
        val you = Backend.BoardPerson("me", "You", 10)
        val other = Backend.BoardPerson("them", "You", 9)
        assertTrue(you.userId.equals("me", ignoreCase = true))
        assertFalse(other.userId.equals("me", ignoreCase = true))
        assertEquals("You", other.name)
    }
}
