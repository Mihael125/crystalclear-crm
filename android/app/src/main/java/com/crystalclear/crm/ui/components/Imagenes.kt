package com.crystalclear.crm.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Fotos guardadas dentro de la app (perfil y proyectos). Se copian al almacenamiento
 * privado de la app para que no se pierdan si el usuario borra la original.
 * Con Firebase, además se suben a Storage para que el equipo las vea.
 */
object Imagenes {
    /** Copia la imagen elegida a la carpeta de la app, reducida a máx. 1600 px. Devuelve la ruta. */
    fun guardar(context: Context, uri: Uri, carpeta: String, nombre: String): String? = try {
        val dir = File(context.filesDir, carpeta).apply { mkdirs() }
        val destino = File(dir, "$nombre.jpg")
        val opciones = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
        var muestra = 1
        while (maxOf(opciones.outWidth, opciones.outHeight) / muestra > 1600) muestra *= 2
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
        }
        if (bitmap == null) null else {
            destino.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }
            destino.absolutePath
        }
    } catch (e: Exception) {
        null
    }
}

/** Muestra una foto guardada por [Imagenes.guardar]. Mientras carga no dibuja nada. */
@Composable
fun ImagenArchivo(ruta: String, descripcion: String?, modifier: Modifier = Modifier) {
    val imagen by produceState<ImageBitmap?>(null, ruta, File(ruta).lastModified()) {
        value = withContext(Dispatchers.IO) {
            try {
                val op = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(ruta, op)
                var muestra = 1
                while (maxOf(op.outWidth, op.outHeight) / muestra > 800) muestra *= 2
                BitmapFactory.decodeFile(ruta, BitmapFactory.Options().apply { inSampleSize = muestra })?.asImageBitmap()
            } catch (e: Exception) {
                null
            }
        }
    }
    imagen?.let { Image(it, contentDescription = descripcion, modifier = modifier, contentScale = ContentScale.Crop) }
}
