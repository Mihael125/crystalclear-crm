package com.crystalclear.crm.data

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/** Lee el texto de una imagen con ML Kit, dentro del teléfono y sin internet. Va aparte para que las pruebas no lo necesiten. */
internal object LectorImagen {
    suspend fun leer(context: Context, uri: Uri): List<Pieza> = withContext(Dispatchers.Default) {
        val imagen = withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
        // Las cajas vienen con la imagen ya derecha: si está girada, el ancho y el alto se intercambian.
        val girada = imagen.rotationDegrees % 180 != 0
        val ancho = (if (girada) imagen.height else imagen.width).toDouble()
        val alto = (if (girada) imagen.width else imagen.height).toDouble()
        val lector = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            lector.process(imagen).await().textBlocks.flatMap { it.lines }.mapNotNull { l ->
                val caja = l.boundingBox ?: return@mapNotNull null
                Pieza(l.text, x = caja.left / ancho, y = (caja.top + caja.bottom) / 2.0 / alto, alto = (caja.bottom - caja.top) / alto)
            }
        } finally {
            lector.close()
        }
    }
}
