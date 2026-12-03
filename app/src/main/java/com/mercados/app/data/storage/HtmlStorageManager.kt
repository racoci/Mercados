package com.mercados.app.data.storage

import android.content.Context
import java.io.File
import java.nio.charset.StandardCharsets

object HtmlStorageManager {

    private const val HTML_DIR_NAME = "nfc_html"

    /**
     * Retorna o diretório de armazenamento para os arquivos HTML das notas fiscais.
     * Prioriza o armazenamento externo do app (visível no explorador de arquivos)
     * com fallback para o armazenamento interno.
     */
    fun getHtmlDirectory(context: Context): File {
        val dir = context.getExternalFilesDir(HTML_DIR_NAME)
            ?: File(context.filesDir, HTML_DIR_NAME)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    /**
     * Salva o conteúdo HTML como um arquivo no armazenamento do dispositivo.
     * @return O arquivo salvo no armazenamento.
     */
    fun saveHtmlToFile(
        context: Context,
        accessKey: String,
        number: String?,
        htmlContent: String
    ): File {
        val dir = getHtmlDirectory(context)
        val cleanKey = accessKey.replace(Regex("[^0-9]"), "")
        val fileName = if (cleanKey.isNotBlank()) {
            "nfce_${cleanKey}.html"
        } else {
            val numSuffix = number?.let { "_num_${it}" } ?: ""
            "nfce_${System.currentTimeMillis()}${numSuffix}.html"
        }

        val targetFile = File(dir, fileName)
        targetFile.writeText(htmlContent, StandardCharsets.UTF_8)
        return targetFile
    }

    /**
     * Lê o conteúdo HTML a partir do caminho do arquivo.
     */
    fun readHtmlFromFile(filePath: String?): String? {
        if (filePath.isNullOrBlank()) return null
        val file = File(filePath)
        return if (file.exists() && file.isFile) {
            file.readText(StandardCharsets.UTF_8)
        } else {
            null
        }
    }

    /**
     * Lista todos os arquivos HTML salvos no armazenamento.
     */
    fun listSavedHtmlFiles(context: Context): List<File> {
        val dir = getHtmlDirectory(context)
        return dir.listFiles { _, name -> name.endsWith(".html", ignoreCase = true) }
            ?.toList() ?: emptyList()
    }
}
