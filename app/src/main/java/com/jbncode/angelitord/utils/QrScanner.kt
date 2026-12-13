package com.jbncode.angelitord.utils

import android.content.Context
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/** Qué pasó al escanear. */
sealed interface QrScanResult {
    /** Código de invitación de 6 caracteres, sacado del enlace o del texto. */
    data class Code(val code: String) : QrScanResult

    /** Se leyó un QR, pero no es una invitación de Angelito KLK. */
    data object NotAnInvite : QrScanResult

    /** La persona cerró el escáner. */
    data object Cancelled : QrScanResult

    /** No se pudo abrir (por ejemplo, Google Play services sin el módulo del escáner). */
    data class Failed(val message: String?) : QrScanResult
}

/**
 * Escanear el QR de invitación con Google Code Scanner [R-10]: no pide permiso de cámara
 * (la cámara la maneja Google Play services) y procesa en el teléfono. Acepta el enlace
 * (https://…/j/K7PQX4) o el código solo (K7P-QX4 o K7PQX4).
 */
suspend fun scanInviteQr(context: Context): QrScanResult {
    val options = GmsBarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        .enableAutoZoom()
        .build()
    return try {
        val barcode = GmsBarcodeScanning.getClient(context, options).startScan().await()
        barcode.rawValue?.let { InviteCodes.findIn(it) }
            ?.let { QrScanResult.Code(it) }
            ?: QrScanResult.NotAnInvite
    } catch (e: CancellationException) {
        // startScan() cancelado = la persona cerró el escáner
        QrScanResult.Cancelled
    } catch (e: Exception) {
        QrScanResult.Failed(e.message)
    }
}
