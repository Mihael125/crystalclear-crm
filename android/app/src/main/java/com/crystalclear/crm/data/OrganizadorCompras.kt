package com.crystalclear.crm.data

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Una línea que el organizador sacó del texto, lista para revisar antes de guardar. */
data class LineaCompraBorrador(
    val textoOriginal: String,
    val cantidad: Int,
    val sistema: Sistema?, // null = no encontró cuál es
    val cliente: Cliente?,
    val paraInventario: Boolean,
    val fechaLimite: LocalDate,
)

/**
 * Organizador de compras sin IA: entiende frases como
 * "3 osmosis sin tanque para María, 6 filtros para inventario, todo para el viernes".
 * Busca los sistemas en el catálogo por nombre o código. Cuando el catálogo tenga los
 * nombres y códigos de las facturas, acierta mucho más. Con Firebase AI Logic se puede
 * cambiar por una versión con IA sin tocar la pantalla.
 */
object OrganizadorCompras {

    private val numerosEnPalabras = mapOf(
        "un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5,
        "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12,
    )

    private val dias = mapOf(
        "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY, "miercoles" to DayOfWeek.WEDNESDAY,
        "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY,
        "domingo" to DayOfWeek.SUNDAY,
    )

    private val palabrasVacias = setOf(
        "de", "del", "la", "el", "los", "las", "para", "con", "sin", "y", "a", "en", "un", "una", "por",
        "sistema", "sistemas", "todo", "favor", "comprar", "pedir", "necesito",
    )

    fun normalizar(t: String): String =
        Normalizer.normalize(t.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    private fun palabras(t: String): List<String> =
        normalizar(t).split(Regex("[^a-z0-9]+")).filter { it.isNotBlank() }

    /** Fecha mencionada en todo el texto ("para el viernes", "mañana"); si no hay, en 7 días. */
    fun fechaDelTexto(texto: String, hoy: LocalDate): LocalDate {
        val t = normalizar(texto)
        if (Regex("\\bpasado manana\\b").containsMatchIn(t)) return hoy.plusDays(2)
        if (Regex("\\bmanana\\b").containsMatchIn(t)) return hoy.plusDays(1)
        if (Regex("\\bhoy\\b").containsMatchIn(t)) return hoy
        dias.forEach { (nombre, dia) ->
            if (Regex("\\b$nombre\\b").containsMatchIn(t)) return hoy.with(TemporalAdjusters.next(dia))
        }
        if (Regex("\\bproxima semana\\b|\\bsemana que viene\\b").containsMatchIn(t)) return hoy.plusWeeks(1)
        return hoy.plusDays(7)
    }

    private fun cantidad(segmento: String): Int {
        Regex("\\b(\\d{1,3})\\b").find(segmento)?.let { return it.groupValues[1].toInt().coerceAtLeast(1) }
        palabras(segmento).forEach { p -> numerosEnPalabras[p]?.let { return it } }
        return 1
    }

    /** El sistema del catálogo que más palabras comparte con el texto (o con su código). */
    fun buscarSistema(segmento: String, catalogo: List<Sistema>): Sistema? {
        val norm = normalizar(segmento)
        catalogo.firstOrNull { it.codigo.isNotBlank() && norm.contains(normalizar(it.codigo)) }?.let { return it }
        val del = palabras(segmento).filter { it !in palabrasVacias && it.toIntOrNull() == null }.toSet()
        if (del.isEmpty()) return null
        var mejor: Sistema? = null
        var mejorPuntos = 0.0
        catalogo.filter { it.activo }.forEach { s ->
            val suyas = palabras(s.nombre + " " + s.modelo).filter { it !in palabrasVacias }.toSet()
            if (suyas.isEmpty()) return@forEach
            // Cuenta coincidencias exactas y por raíz (filtro/filtros, osmosis/osmosi).
            val puntos = del.sumOf { p ->
                when {
                    p in suyas -> 1.0
                    suyas.any { it.length >= 4 && p.length >= 4 && (it.startsWith(p.take(5)) || p.startsWith(it.take(5))) } -> 0.8
                    else -> 0.0
                }
            } / suyas.size
            if (puntos > mejorPuntos) { mejorPuntos = puntos; mejor = s }
        }
        return if (mejorPuntos >= 0.25) mejor else null
    }

    private fun buscarCliente(segmento: String, clientes: List<Cliente>): Cliente? {
        val m = Regex("\\bpara\\s+(?:el\\s+|la\\s+)?(.+)$").find(normalizar(segmento)) ?: return null
        val despues = m.groupValues[1]
        if (despues.startsWith("inventario")) return null
        val dichas = palabras(despues).filter { it !in palabrasVacias && it !in dias.keys }
        if (dichas.isEmpty()) return null
        return clientes
            .map { c -> c to palabras(c.nombre).count { it in dichas } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first
    }

    fun organizar(
        texto: String,
        catalogo: List<Sistema>,
        clientes: List<Cliente>,
        hoy: LocalDate = LocalDate.now(),
    ): List<LineaCompraBorrador> {
        val fecha = fechaDelTexto(texto, hoy)
        return texto
            .split(Regex("[,;\\n]+|\\s+y\\s+(?=\\d|un |una |dos |tres |cuatro |cinco |seis )"))
            .map { it.trim() }
            .filter { seg -> seg.isNotBlank() && palabras(seg).any { it !in palabrasVacias && it !in dias.keys && it != "manana" && it != "hoy" } }
            .map { seg ->
                val inventario = normalizar(seg).contains("inventario")
                LineaCompraBorrador(
                    textoOriginal = seg,
                    cantidad = cantidad(seg),
                    sistema = buscarSistema(seg, catalogo),
                    cliente = if (inventario) null else buscarCliente(seg, clientes),
                    paraInventario = inventario,
                    fechaLimite = fecha,
                )
            }
    }
}
