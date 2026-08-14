package com.henry.comingnear.util

/** Pure business rule for deciding whether another notification may be sent. */
object CooldownPolicy {
    fun canSend(lastSentAt: Long, now: Long, cooldownMillis: Long): Boolean =
        now >= lastSentAt && now - lastSentAt >= cooldownMillis
}
