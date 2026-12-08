package com.balance.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ShareCodeTest {
    @Test
    fun roundTripKeepsEverything() {
        val ledger = SharedLedger(
            "Nabin", "NPR",
            listOf(
                SharedEntry(LocalDate.of(2026, 12, 1), true, 150_000, "momo\tand tea"),
                SharedEntry(LocalDate.of(2026, 12, 3), false, 50_000, ""),
            ),
        )
        val back = ShareCode.decode(ShareCode.encode(ledger))!!
        assertEquals("momo and tea", back.entries[0].note)
        assertEquals(ledger.copy(entries = listOf(ledger.entries[0].copy(note = "momo and tea"), ledger.entries[1])), back)
    }

    @Test
    fun rejectsOtherCodes() {
        assertNull(ShareCode.decode("https://example.com"))
        assertNull(ShareCode.decode("BAL1:not-valid"))
    }
}
