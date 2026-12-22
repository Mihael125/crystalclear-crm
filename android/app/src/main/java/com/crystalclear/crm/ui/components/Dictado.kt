package com.crystalclear.crm.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Dictado por voz con el reconocimiento de Google del teléfono (español, con inglés mezclado
 * para nombres de productos). No pide permiso de micrófono: lo maneja la ventana de Google.
 * Devuelve una función que abre el dictado; [onTexto] recibe lo que se dijo.
 */
@Composable
fun rememberDictado(onTexto: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.takeIf { it.isNotBlank() }?.let(onTexto)
        }
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-US")
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Habla ahora…")
        try {
            lanzador.launch(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Este teléfono no tiene dictado por voz de Google.", Toast.LENGTH_LONG).show()
        }
    }
}

/** Botón ancho "Dictar" que agrega lo dictado al final del texto. */
@Composable
fun BotonDictar(onTexto: (String) -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    val dictar = rememberDictado(onTexto)
    FilledTonalButton(
        onClick = dictar,
        enabled = habilitado,
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = MaterialTheme.shapes.medium,
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Icon(Icons.Outlined.Mic, null)
        Spacer(Modifier.size(8.dp))
        Text("Dictar", style = MaterialTheme.typography.titleMedium)
    }
}

/** Micrófono pequeño para ponerlo dentro de un campo de texto. */
@Composable
fun IconoDictar(onTexto: (String) -> Unit) {
    val dictar = rememberDictado(onTexto)
    IconButton(onClick = dictar) { Icon(Icons.Outlined.Mic, contentDescription = "Dictar") }
}

/** Une lo que ya estaba escrito con lo nuevo dictado. */
fun unirDictado(actual: String, nuevo: String): String =
    if (actual.isBlank()) nuevo.trim() else actual.trimEnd() + " " + nuevo.trim()
