package com.mercados.app

import com.mercados.app.data.backup.CsvHelper
import org.junit.Assert.assertEquals
import org.junit.Test

class CsvHelperTest {

    @Test
    fun `escape handles special characters in CSV`() {
        assertEquals("normal", CsvHelper.escape("normal"))
        assertEquals("\"com, virgula\"", CsvHelper.escape("com, virgula"))
        assertEquals("\"com \"\"aspas\"\"\"", CsvHelper.escape("com \"aspas\""))
    }

    @Test
    fun `parseCsv correctly parses rows and quotes`() {
        val csv = """
            id,name,price
            1,"VITALLE EMPORIO NATURAL LTDA",18387
            2,"CAMOMILA, NACIONAL",733
        """.trimIndent()

        val parsed = CsvHelper.parseCsv(csv)
        assertEquals(3, parsed.size)

        // Header
        assertEquals(listOf("id", "name", "price"), parsed[0])

        // Row 1
        assertEquals("1", parsed[1][0])
        assertEquals("VITALLE EMPORIO NATURAL LTDA", parsed[1][1])
        assertEquals("18387", parsed[1][2])

        // Row 2
        assertEquals("2", parsed[2][0])
        assertEquals("CAMOMILA, NACIONAL", parsed[2][1])
        assertEquals("733", parsed[2][2])
    }
}
