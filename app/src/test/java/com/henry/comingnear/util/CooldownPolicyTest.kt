package com.henry.comingnear.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CooldownPolicyTest {

    @Test
    fun canSend_whenCooldownHasNotElapsed_returnsFalse() {
        assertFalse(CooldownPolicy.canSend(1_000L, 1_800_999L, 1_800_000L))
    }

    @Test
    fun canSend_whenCooldownExactlyElapsed_returnsTrue() {
        assertTrue(CooldownPolicy.canSend(1_000L, 1_801_000L, 1_800_000L))
    }

    @Test
    fun canSend_whenClockMovesBackwards_returnsFalse() {
        assertFalse(CooldownPolicy.canSend(2_000L, 1_000L, 1L))
    }
}
