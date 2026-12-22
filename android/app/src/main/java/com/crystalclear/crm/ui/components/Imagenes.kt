package com.crystalclear.crm.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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
    /** Las fotos verticales de la cámara vienen acostadas con una nota de cómo girarlas (EXIF). */
    internal fun derecha(context: Context, uri: Uri, foto: Bitmap): Bitmap {
        val nota = context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
        val grados = when (nota) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return foto
        }
        return Bitmap.createBitmap(foto, 0, 0, foto.width, foto.height, Matrix().apply { postRotate(grados) }, true)
    }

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
        }?.let { derecha(context, uri, it) }
        if (bitmap == null) null else {
            destino.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            destino.absolutePath
        }
    } catch (e: Exception) {
        null
    }
}

/** Versión chica de una imagen elegida, solo para mostrarla. Llamar fuera del hilo principal. */
fun miniaturaDe(context: Context, uri: Uri, maximo: Int = 480): ImageBitmap? = try {
    val medida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medida) }
    var muestra = 1
    while (maxOf(medida.outWidth, medida.outHeight) / muestra > maximo) muestra *= 2
    context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
    }?.let { Imagenes.derecha(context, uri, it) }?.asImageBitmap()
} catch (e: Exception) {
    null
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
