package com.jbncode.angelitord.ui.components

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter

/** Código QR de un texto, generado en el teléfono. Siempre negro sobre blanco, para que se pueda leer. [E-04] */
@Composable
fun QrCode(text: String, contentDescription: String, modifier: Modifier = Modifier) {
    val image = remember(text) { qrBitmap(text).asImageBitmap() }
    Image(
        bitmap = image,
        contentDescription = contentDescription,
        modifier = modifier,
        filterQuality = FilterQuality.None // un pixel por cuadro: se amplía sin borrones
    )
}

private fun qrBitmap(text: String): Bitmap {
    // Tamaño 0 = el mínimo, con 4 cuadros de margen (lo que pide el estándar)
    val matrix = QRCodeWriter().encode(
        text, BarcodeFormat.QR_CODE, 0, 0, mapOf(EncodeHintType.MARGIN to 4)
    )
    val pixels = IntArray(matrix.width * matrix.height) { index ->
        if (matrix[index % matrix.width, index / matrix.width]) Color.BLACK else Color.WHITE
    }
    return Bitmap.createBitmap(pixels, matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
}
