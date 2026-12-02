package com.mercados.app.data.backup

object CsvHelper {

    /**
     * Escapa um valor para formato CSV seguro (RFC 4180).
     */
    fun escape(value: Any?): String {
        if (value == null) return ""
        val str = value.toString()
        val needsQuotes = str.contains(",") || str.contains("\"") || str.contains("\n") || str.contains("\r")
        return if (needsQuotes) {
            "\"" + str.replace("\"", "\"\"") + "\""
        } else {
            str
        }
    }

    /**
     * Converte uma lista de valores em uma linha de CSV.
     */
    fun toCsvLine(values: List<Any?>): String {
        return values.joinToString(",") { escape(it) } + "\n"
    }

    /**
     * Faz o parsing de uma linha ou texto CSV em colunas, respeitando aspas e quebras de linha.
     */
    fun parseCsv(csvContent: String): List<List<String>> {
        val result = mutableListOf<List<String>>()
        val currentRecord = mutableListOf<String>()
        val currentField = StringBuilder()
        var insideQuotes = false
        var i = 0

        while (i < csvContent.length) {
            val c = csvContent[i]

            if (insideQuotes) {
                if (c == '"') {
                    if (i + 1 < csvContent.length && csvContent[i + 1] == '"') {
                        currentField.append('"')
                        i++ // pula a aspa duplicada
                    } else {
                        insideQuotes = false
                    }
                } else {
                    currentField.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        insideQuotes = true
                    }
                    ',' -> {
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                    }
                    '\r' -> {
                        // Trata CRLF
                        if (i + 1 < csvContent.length && csvContent[i + 1] == '\n') {
                            i++
                        }
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                        result.add(ArrayList(currentRecord))
                        currentRecord.clear()
                    }
                    '\n' -> {
                        currentRecord.add(currentField.toString())
                        currentField.clear()
                        result.add(ArrayList(currentRecord))
                        currentRecord.clear()
                    }
                    else -> {
                        currentField.append(c)
                    }
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRecord.isNotEmpty()) {
            currentRecord.add(currentField.toString())
            result.add(ArrayList(currentRecord))
        }

        return result
    }
}
