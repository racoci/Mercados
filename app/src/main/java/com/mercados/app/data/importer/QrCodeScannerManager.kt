package com.mercados.app.data.importer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.InputStream
import kotlin.coroutines.resume

object QrCodeScannerManager {

    /**
     * Decodifica uma imagem de um Uri e extrai o QR Code usando ML Kit com fallback para ZXing.
     */
    suspend fun scanFromUri(context: Context, imageUri: Uri): String? = withContext(Dispatchers.IO) {
        val bitmap = decodeSampledBitmapFromUri(context, imageUri, 1600, 1600) ?: return@withContext null
        scanFromBitmap(bitmap)
    }

    /**
     * Tenta escanear o QR Code de um Bitmap usando ML Kit, com fallback automático para ZXing.
     */
    suspend fun scanFromBitmap(bitmap: Bitmap): String? {
        // 1. Tentar via ML Kit Barcode Scanning
        try {
            val mlKitResult = scanWithMlKit(bitmap)
            if (!mlKitResult.isNullOrBlank()) {
                return mlKitResult
            }
        } catch (e: Throwable) {
            // ML Kit pode não estar disponível ou falhar em Androids antigos sem Google Play Services
        }

        // 2. Fallback garantido e offline via ZXing
        return scanWithZxing(bitmap)
    }

    private suspend fun scanWithMlKit(bitmap: Bitmap): String? = suspendCancellableCoroutine { continuation ->
        try {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
            val scanner = BarcodeScanning.getClient(options)
            val image = InputImage.fromBitmap(bitmap, 0)

            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                    continuation.resume(found)
                }
                .addOnFailureListener {
                    continuation.resume(null)
                }
        } catch (e: Throwable) {
            continuation.resume(null)
        }
    }

    private fun scanWithZxing(bitmap: Bitmap): String? {
        return try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader()
            val result = reader.decodeWithState(binaryBitmap)
            result?.text
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Decodifica a imagem com sample size para evitar OOM em dispositivos de baixo custo ou antigos.
     */
    private fun decodeSampledBitmapFromUri(context: Context, uri: Uri, reqWidth: Int, reqHeight: Int): Bitmap? {
        var inputStream: InputStream? = null
        return try {
            inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeStream(inputStream, null, options)
            inputStream.close()

            options.inSampleSize = calculateInSampleSize(options, reqWidth, reqHeight)
            options.inJustDecodeBounds = false

            inputStream = context.contentResolver.openInputStream(uri) ?: return null
            BitmapFactory.decodeStream(inputStream, null, options)
        } catch (e: Exception) {
            null
        } finally {
            inputStream?.close()
        }
    }

    private fun calculateInSampleSize(options: BitmapFactory.Options, reqWidth: Int, reqHeight: Int): Int {
        val (height: Int, width: Int) = options.outHeight to options.outWidth
        var inSampleSize = 1

        if (height > reqHeight || width > reqWidth) {
            val halfHeight: Int = height / 2
            val halfWidth: Int = width / 2

            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
