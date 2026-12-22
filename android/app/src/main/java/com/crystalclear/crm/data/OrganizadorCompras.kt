package com.crystalclear.crm.data

import com.crystalclear.crm.data.Organizador.diasSemana
import com.crystalclear.crm.data.Organizador.normalizar
import com.crystalclear.crm.data.Organizador.numeros
import com.crystalclear.crm.data.Organizador.palabras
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
 * "3 ósmosis sin tanque para María, 6 filtros para inventario, todo para el viernes".
 */
object OrganizadorCompras {
    private val vacias = setOf("de", "del", "la", "el", "los", "las", "para", "con", "sin", "y", "a", "en",
        "un", "una", "por", "sistema", "sistemas", "todo", "favor", "comprar", "pedir", "necesito")
    /** Palabras que dicen cuándo, no qué comprar. */
    private val deTiempo = setOf("hoy", "manana", "pasado", "proxima", "proximo", "semana", "que", "viene", "este", "esta", "tarde", "noche", "urgente", "gracias")
    private val deCantidad = numeros.keys + setOf("docena", "docenas", "media")

    private val rePara = Regex("""\bpara\b""", RegexOption.IGNORE_CASE)
    private val reParaQuien = Regex("""\bpara\s""")
    private val reMedidas = Regex("""\d+\s*(?:x|/)\s*\d+|\d+[.,]\d+""")
    private val reUnidades = Regex("""\b\d+\s*(?:lbs?|libras?|gpd|gpm|pulgadas?|micras?|micrones|etapas?|galones|pies|cu|kg|kilos?)\b""")
    private val reDecimales = Regex("""\d+[.,]\d+""")
    private val reComaDecimal = Regex("""(\d),(\d)""")
    private val reY = Regex("""\s+[yY]\s+""")
    private val reYConCantidad = Regex("""\s+y\s+(?=\d|(?:${numeros.keys.joinToString("|")}|media docena)\b)""", RegexOption.IGNORE_CASE)

    /** Fecha mencionada en todo el texto ("para el viernes", "mañana"); si no hay, en 7 días. */
    fun fechaDelTexto(texto: String, hoy: LocalDate = LocalDate.now()): LocalDate {
        val dichas = palabras(Organizador.partesDelDia.replace(normalizar(texto), " "))
        val t = " " + dichas.joinToString(" ") + " "
        return when {
            " pasado manana " in t -> hoy.plusDays(2)
            " manana " in t -> hoy.plusDays(1)
            " hoy " in t -> hoy
            else -> Organizador.diaSemana(dichas)?.let { hoy.with(TemporalAdjusters.next(it)) } ?: hoy.plusDays(7)
        }
    }

    /** Lo que va antes de "para": el producto. Lo de después es el cliente o la fecha. */
    private fun antesDePara(norm: String): String = rePara.find(norm)?.let { norm.substring(0, it.range.first) } ?: norm

    private fun cantidad(seg: String, sistema: Sistema?): Int {
        var s = normalizar(seg)
        // Los números del código ("CCW-150") y de las medidas ("40 libras", "3/4", "2.5") no son la cantidad.
        if (sistema != null && sistema.codigo.isNotEmpty()) s = s.replace(normalizar(sistema.codigo), " ")
        val producto = antesDePara(s)
        if (palabras(producto).any { it !in vacias }) s = producto
        s = reUnidades.replace(reMedidas.replace(s, " "), " ")
        val dichas = palabras(s)
        val docena = dichas.indexOfFirst { it == "docena" || it == "docenas" }
        if (docena >= 0) {
            val previa = dichas.getOrNull(docena - 1) ?: ""
            return if (previa == "media") 6 else 12 * (previa.toIntOrNull() ?: numeros[previa] ?: 1).coerceIn(1, 80)
        }
        val delNombre = palabras((sistema?.nombre ?: "") + " " + (sistema?.modelo ?: "")).toSet()
        dichas.forEachIndexed { i, p ->
            // "Big Blue 20" es el nombre del producto; "20 Big Blue" sí es la cantidad.
            val n = p.toIntOrNull()
            if (n != null && n in 1..999 && (i == 0 || p !in delNombre)) return n
            numeros[p]?.let { return it }
        }
        return 1
    }

    /** El sistema del catálogo que más se parece al texto, por código, nombre o tamaño. */
    fun buscarSistema(segmento: String, catalogo: List<Sistema>): Sistema? = mejorSistema(segmento, catalogo)?.sistema

    /** `parecido` dice cuánto de lo dicho coincide (0 a 1), sin contar código ni tamaño. */
    private class Hallazgo(val sistema: Sistema, val parecido: Double, val porCodigo: Boolean)

    private fun mejorSistema(seg: String, catalogo: List<Sistema>): Hallazgo? {
        val norm = normalizar(seg)
        // El código más largo gana: "KV3007-01" también contiene "KV3007".
        catalogo.filter { it.activo && it.codigo.length >= 3 && norm.contains(normalizar(it.codigo)) }
            .maxByOrNull { it.codigo.length }?.let { return Hallazgo(it, 1.0, true) }
        val del = palabras(antesDePara(norm))
            .filter { it !in vacias && it !in deTiempo && it !in deCantidad && it.toIntOrNull() == null }.toSet()
        if (del.isEmpty()) return null
        val tamanos = decimales(seg)
        var mejor: Hallazgo? = null
        var puntos = 0.0
        for (s in catalogo) {
            if (!s.activo) continue
            val suyas = palabras(s.nombre + " " + s.modelo).filter { it !in vacias }.toSet()
            if (suyas.isEmpty()) continue
            val aciertos = del.sumOf { w ->
                when {
                    w in suyas -> 1.0
                    suyas.any { it.length >= 4 && w.length >= 4 && (it.startsWith(w.take(5)) || w.startsWith(it.take(5))) } -> 0.8
                    else -> 0.0
                }
            }
            // Pesa más cuánto de lo dicho coincide que lo largo del nombre en el catálogo.
            val parecido = 0.7 * aciertos / del.size + 0.3 * aciertos / suyas.size
            var p = parecido
            // Si se dijo un tamaño (1.5, 2.5…), gana el sistema de ese tamaño.
            if (tamanos.isNotEmpty() && p > 0) p += if (decimales(s.nombre + " " + s.modelo).any { it in tamanos }) 1.0 else -0.1
            if (p > puntos) { puntos = p; mejor = Hallazgo(s, parecido, false) }
        }
        return if (puntos >= 0.35) mejor else null
    }

    private fun decimales(t: String): Set<String> = reDecimales.findAll(t).map { it.value.replace(',', '.') }.toSet()

    private fun buscarCliente(seg: String, clientes: List<Cliente>): Cliente? {
        val n = normalizar(seg)
        val r = reParaQuien.find(n) ?: return null
        val despues = n.substring(r.range.last + 1)
        if (despues.startsWith("inventario")) return null
        val dichas = palabras(despues).filter { it !in vacias && it !in deTiempo && it !in diasSemana }.toSet()
        if (dichas.isEmpty()) return null
        // Gana el que tenga más palabras iguales; si empatan, el de nombre más corto ("María" antes que "María López").
        var mejor: Cliente? = null
        var masIguales = 0
        var menosSobran = 0
        for (c in clientes) {
            val suyas = palabras(c.nombre).filter { it !in vacias }
            val iguales = suyas.count { it in dichas }
            val sobran = suyas.size - iguales
            if (iguales > masIguales || (iguales > 0 && iguales == masIguales && sobran < menosSobran)) {
                mejor = c; masIguales = iguales; menosSobran = sobran
            }
        }
        return mejor
    }

    /** "ósmosis y suavizador para María" son dos compras. "resina y carbón catalítico" es un solo producto. */
    private fun separarPorY(seg: String, catalogo: List<Sistema>): List<String> {
        val r = reY.find(seg) ?: return listOf(seg)
        val izq = seg.substring(0, r.range.first)
        val der = seg.substring(r.range.last + 1)
        val a = mejorSistema(izq, catalogo)
        val b = mejorSistema(der, catalogo)
        if (a == null || b == null || a.sistema.id == b.sistema.id) return listOf(seg)
        val junto = mejorSistema(seg, catalogo)
        if (junto != null && !junto.porCodigo && junto.parecido >= minOf(a.parecido, b.parecido)) return listOf(seg)
        val para = if (rePara.containsMatchIn(izq)) null else rePara.find(der)
        val primera = if (para == null) izq else izq + " " + der.substring(para.range.first)
        return listOf(primera) + separarPorY(der, catalogo)
    }

    fun organizar(
        texto: String,
        catalogo: List<Sistema>,
        clientes: List<Cliente>,
        hoy: LocalDate = LocalDate.now(),
    ): List<LineaCompraBorrador> {
        val fecha = fechaDelTexto(texto, hoy)
        val separado = reYConCantidad.replace(reComaDecimal.replace(texto) { "${it.groupValues[1]}.${it.groupValues[2]}" }, ",")
        return separado.split(',', ';', '\n')
            .map { it.trim() }
            .filter { seg -> palabras(seg).any { it !in vacias && it !in deTiempo && it !in diasSemana } }
            .flatMap { separarPorY(it, catalogo) }
            .map { seg ->
                val inventario = normalizar(seg).contains("inventario")
                val sistema = buscarSistema(seg, catalogo)
                LineaCompraBorrador(
                    textoOriginal = seg,
                    cantidad = cantidad(seg, sistema),
                    sistema = sistema,
                    cliente = if (inventario) null else buscarCliente(seg, clientes),
                    paraInventario = inventario,
                    fechaLimite = fecha,
                )
            }
    }
}
