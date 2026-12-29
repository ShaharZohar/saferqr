package com.saferqr.app.scanner

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.saferqr.app.domain.model.BarcodeFormatType

class BarcodeAnalyzer(
    private val isPaused: () -> Boolean,
    private val onDetected: (rawValue: String, format: BarcodeFormatType) -> Unit,
) : ImageAnalysis.Analyzer {

    private val scanner: BarcodeScanner = createScanner()

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        if (isPaused()) {
            imageProxy.close()
            return
        }

        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }

        val inputImage = InputImage.fromMediaImage(
            mediaImage,
            imageProxy.imageInfo.rotationDegrees,
        )

        scanner.process(inputImage)
            .addOnSuccessListener { barcodes ->
                val match = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                if (match != null && !isPaused()) {
                    val raw = match.rawValue.orEmpty()
                    onDetected(raw, mapFormat(match.format))
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    fun close() {
        scanner.close()
    }

    companion object {
        fun createScanner(): BarcodeScanner {
            val options = BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
                .build()
            return BarcodeScanning.getClient(options)
        }

        fun scanFromImageUri(
            context: Context,
            uri: Uri,
            onResult: (rawValue: String?, format: BarcodeFormatType) -> Unit,
        ) {
            val image = runCatching { InputImage.fromFilePath(context, uri) }.getOrNull()
            if (image == null) {
                onResult(null, BarcodeFormatType.UNKNOWN)
                return
            }
            val scanner = createScanner()
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val first = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                    onResult(first?.rawValue, first?.let { mapFormat(it.format) } ?: BarcodeFormatType.UNKNOWN)
                }
                .addOnFailureListener {
                    onResult(null, BarcodeFormatType.UNKNOWN)
                }
                .addOnCompleteListener {
                    scanner.close()
                }
        }

        fun mapFormat(mlKitFormat: Int): BarcodeFormatType = when (mlKitFormat) {
            Barcode.FORMAT_QR_CODE -> BarcodeFormatType.QR_CODE
            Barcode.FORMAT_EAN_13 -> BarcodeFormatType.EAN_13
            Barcode.FORMAT_EAN_8 -> BarcodeFormatType.EAN_8
            Barcode.FORMAT_UPC_A -> BarcodeFormatType.UPC_A
            Barcode.FORMAT_UPC_E -> BarcodeFormatType.UPC_E
            Barcode.FORMAT_CODE_128 -> BarcodeFormatType.CODE_128
            Barcode.FORMAT_CODE_39 -> BarcodeFormatType.CODE_39
            Barcode.FORMAT_CODE_93 -> BarcodeFormatType.CODE_93
            Barcode.FORMAT_ITF -> BarcodeFormatType.ITF
            Barcode.FORMAT_CODABAR -> BarcodeFormatType.CODABAR
            Barcode.FORMAT_DATA_MATRIX -> BarcodeFormatType.DATA_MATRIX
            Barcode.FORMAT_PDF417 -> BarcodeFormatType.PDF_417
            Barcode.FORMAT_AZTEC -> BarcodeFormatType.AZTEC
            else -> BarcodeFormatType.UNKNOWN
        }
    }
}
