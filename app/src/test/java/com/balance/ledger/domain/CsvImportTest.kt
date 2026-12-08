package com.balance.ledger.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CsvImportTest {
    @Test
    fun readsTheRealExport() {
        val csv = """
            date,person,type,amount,currency,note
            2026-11-28,Devendra Hamal,gave,15500,NPR,Internet 10000+5000+500
            2026-12-01,Devendra Hamal,got,15500,NPR,Given by devendra
        """.trimIndent() + "\n"
        assertTrue(CsvImport.looksLikeExport(csv))
        val p = CsvImport.parse(csv)
        assertEquals(0, p.badLines)
        assertEquals(CsvRow(LocalDate.of(2026, 11, 28), "Devendra Hamal", true, 1_550_000, "NPR", "Internet 10000+5000+500"), p.rows[0])
        assertFalse(p.rows[1].gave)
    }

    @Test
    fun quotedFieldsAndBadRows() {
        val csv = "date,person,type,amount,currency,note\r\n" +
            "2026-12-02,\"Ram, Jr\",gave,10.5,USD,\"said \"\"soon\"\"\"\r\n" +
            "nonsense,row\r\n" +
            "2026-12-02,Hari,lent,5,NPR,\r\n"
        val p = CsvImport.parse(csv)
        assertEquals(1, p.rows.size)
        assertEquals(2, p.badLines)
        assertEquals("Ram, Jr", p.rows[0].person)
        assertEquals(1050L, p.rows[0].amountMinor)
        assertEquals("said \"soon\"", p.rows[0].note)
    }

    @Test
    fun rejectsOtherFiles() {
        assertFalse(CsvImport.looksLikeExport("SQLite format 3"))
        assertFalse(CsvImport.looksLikeExport(""))
    }
}
