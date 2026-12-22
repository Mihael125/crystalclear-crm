package com.crystalclear.crm.data

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters
import java.util.UUID

/**
 * Organizador sin IA para el cliente rápido: saca los datos de lo que se escribe o se dicta.
 *
 * Los patrones corren en dos motores: ICU en el teléfono y el de Java en las pruebas. En ICU `\b`, `\w` y `\s`
 * entienden acentos y espacios raros; en Java no. Por eso, donde puede haber acentos se usan [INI], [FIN] y [ESPACIO].
 * No usar (?u) ni (?U): en el teléfono cierran la app.
 */
object Organizador {
    private const val INI = """(?<![\p{L}\p{N}_])"""
    private const val FIN = """(?![\p{L}\p{N}_])"""
    /** Va dentro de corchetes: también cuenta el espacio que no se parte. */
    private const val ESPACIO = """\s\p{Z}"""

    private val marcas = Regex("""\p{M}+""")
    private val separadores = Regex("""[^\p{L}\p{M}\p{N}]+""")

    /** Sin acentos y en minúsculas. */
    fun normalizar(t: String): String =
        marcas.replace(Normalizer.normalize(t, Normalizer.Form.NFD), "").lowercase()

    fun palabras(t: String): List<String> = normalizar(t).split(separadores).filter { it.isNotEmpty() }

    // ----- Cliente rápido -----

    val ciudadesZona: List<String> = listOf("The Woodlands", "Sugar Land", "League City", "Missouri City", "Jersey Village", "Deer Park", "La Porte",
        "New Caney", "Houston", "Tomball", "Cypress", "Spring", "Katy", "Humble", "Kingwood", "Conroe", "Magnolia", "Pearland",
        "Pasadena", "Baytown", "Friendswood", "Richmond", "Rosenberg", "Atascocita", "Klein", "Montgomery", "Waller", "Hockley",
        "Porter", "Fulshear", "Bellaire", "Stafford", "Channelview", "Crosby", "Huffman", "Willis", "Galveston", "Webster",
        "Seabrook", "Hempstead", "Brookshire", "Manvel", "Alvin", "Splendora", "Pinehurst", "Prairie View", "Aldine", "Copperfield",
        "Bridgeland", "Cinco Ranch", "Shenandoah", "Oak Ridge North", "Dickinson", "Texas City", "Santa Fe", "Kemah", "Sealy",
        "Navasota", "Cleveland", "Dayton", "Mont Belvieu", "South Houston", "Galena Park", "Meadows Place", "West University Place",
        "Hedwig Village", "Spring Valley", "Bunker Hill Village", "Piney Point Village", "Hunters Creek Village", "Nassau Bay",
        "Clear Lake", "Rosharon", "Needville", "Sienna")

    private const val SUFIJOS_CALLE = "(?:Street|St|Road|Rd|Drive|Dr|Lane|Ln|Avenue|Ave|Av|Boulevard|Blvd|Court|Ct|Way|Parkway|Pkwy|Circle|Cir|Trail|Trl|Highway|Hwy|Freeway|Fwy|Loop|Place|Pl|Terrace|Ter|Crossing|Xing|Bend|Cove|Cv|Run|Path|Pass|Point|Pt|Ridge|Square|Sq|Hollow|Holw|Landing|Ldg|Manor|Walk|Row|Alley|Aly|Expressway|Expy|Trace|Trce|Plaza|Plz)"
    private val patronCiudades = ciudadesZona.sortedByDescending { it.length }.joinToString("|")
    // Palabras que no van dentro del nombre de una calle: "2 filtros para el Dr. Ruiz" no es una dirección.
    private const val NO_CALLE = """(?!(?:para|por|con|que|quiere|quieren|vive|viven|en|es|su|sus|tiene|tienen|y|sistemas?|filtros?|suavizador(?:es)?|hijos?|personas?|a[ñn]os?|llamar[\p{L}\p{N}_]*|tel|telefono|teléfono|cel|celular|casas?|am|pm|a|p)$FIN)"""
    private const val PALABRA_CALLE = """[A-Za-zÀ-ÿ0-9'’.-]+"""
    private const val ESP = """[ \t\u00A0]+"""
    private const val NUMERO_CASA = """(?<![\d.,:$-])$INI\d{1,6}"""
    private const val RUMBO = """(?:(?:[NSEW]\.?|North|South|East|West)[ \t\u00A0]+)?"""
    private const val RUMBO_FINAL = """(?:[ \t\u00A0]+(?-i:NE|NW|SE|SW|N|S|E|W)$FIN)?"""
    private const val UNIDAD = """(?:,?[ \t]*(?:(?:Apt|Apartment|Apartamento|Departamento|Depto|Unit|Suite|Ste)$FIN\.?[ \t]*#?|#)[ \t]*[A-Za-z0-9-]+)?"""

    /** IGNORE_CASE de Kotlin también cuenta los acentos (agrega UNICODE_CASE). */
    private fun expresion(patron: String) = Regex(patron, RegexOption.IGNORE_CASE)

    private val reTelefono = Regex("""(?<!\d)(?:\+?1[$ESPACIO.–-]{0,3})?\(?([2-9]\d{2})\)?[$ESPACIO.–-]{0,3}(\d{3})[$ESPACIO.–-]{0,3}(\d{4})(?!\d)""")
    private val reCorreo = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val reTitulo = expresion("""$INI(sra?|srta|dra?|ing|lic)\.""")
    /** "28000 FM 2978 Rd", "21500 State Highway 249": el número de la carretera es parte de la calle. */
    private val reCarretera = expresion(NUMERO_CASA + ESP + RUMBO +
        """(?:F\.?[ ]?M\.?|State[ ]+(?:Highway|Hwy|Loop)|SH|US|Highway|Hwy|County[ ]+(?:Road|Rd)|CR|Interstate|IH?|Loop)[ -]*\d{1,4}$FIN(?:[ ]+(?:Road|Rd)$FIN\.?)?""" +
        RUMBO_FINAL + UNIDAD)
    private val reDireccion = expresion("$NUMERO_CASA$ESP$RUMBO(?:$NO_CALLE$PALABRA_CALLE$ESP){1,5}$SUFIJOS_CALLE$FIN" + """\.?""" + RUMBO_FINAL + UNIDAD)
    /** Sin "St" ni "Dr", pero con la ciudad después: "12345 Oak Hill, Tomball". */
    private val reAntesDeCiudad = expresion("""(?<![\d.,:$-])$INI\d{3,6}""" + "(?:$ESP$NO_CALLE$PALABRA_CALLE){1,4}" +
        """(?=[ \t]*[,\n]?[ \t]*(?:(?:en|in)[ \t]+)?(?:$patronCiudades)$FIN)""")
    /** Sin "St" ni ciudad, pero dicho como dirección: "vive en 12345 Oak Hill". */
    private val reViveEn = expresion("""(?:${INI}viven? en(?: el| la)?|${INI}direcci[oó]n(?: es)?:?|${INI}domicilio:?)[ \t]+(\d{2,6}(?:""" +
        ESP + NO_CALLE + PALABRA_CALLE + """){1,4})(?=[ \t]*(?:[,.;|\n]|$))""")
    private val reCalle = expresion("""$INI(?:calle|avenida)(?:$ESP$NO_CALLE$PALABRA_CALLE){1,4}?$ESP(?:(?:n[uú]mero|no\.?)[ ]+|#[ ]*)?\d{1,6}$FIN""")
    /** Lo que sigue a la calle: ciudad (de la zona, o cualquiera si después dice TX), estado y código postal. */
    private val reCola = expresion("""^[$ESPACIO,.]*(?:(?:en|in)[$ESPACIO]+)?(?:($patronCiudades)$FIN|((?:$NO_CALLE[A-Za-zÀ-ÿ'’-]+[ ]+){0,2}$NO_CALLE""" +
        """(?!(?:TX|Texas|Tejas)$FIN)[A-Za-zÀ-ÿ'’-]+)(?=[$ESPACIO,]+(?:TX|Texas|Tejas)$FIN))?[$ESPACIO,]*(?:(?:TX|Texas|Tejas)$FIN\.?)?[$ESPACIO,]*(?:(\d{5})(?!\d)(?:-\d{4})?)?""")
    private val reEnCiudad = expresion("""$INI(?:en|in|ciudad:?|city:?)[$ESPACIO]+($patronCiudades)$FIN""")
    private val reCiudad = expresion("""$INI($patronCiudades)$FIN""")
    private val reSeLlama = expresion("""$INI(?:se llama|me llamo|nombre(?: es)?[$ESPACIO]*:?|soy)[$ESPACIO]+([^,.;|\n\d]+)""")
    private val reReferido = Regex("""(?:[Rr]efiri[oó]|[Rr]eferid[oa] (?:por|de)|[Rr]ecomend[oó]|[Rr]ecomendad[oa] (?:por|de))[$ESPACIO]+((?:mi |su |el |la )?[A-ZÁÉÍÓÚÑ][\p{L}\p{N}_]+(?:[$ESPACIO]+[A-ZÁÉÍÓÚÑ][\p{L}\p{N}_]+)?)""")

    /** Tapa sin mover de lugar lo demás: las posiciones siguen siendo las del texto original. */
    private fun tapar(r: IntRange, t: String): String = t.replaceRange(r, "|".repeat(r.last - r.first + 1))
    private fun tapar(re: Regex, t: String): String = re.replace(t) { "|".repeat(it.value.length) }

    private fun direccion(t: String): IntRange? {
        for (re in listOf(reCarretera, reDireccion, reAntesDeCiudad)) re.find(t)?.let { return it.range }
        reViveEn.find(t)?.let { return it.groups[1]!!.range }
        return reCalle.find(t)?.range
    }

    /** Cliente rápido: saca teléfono, dirección, ciudad, correo, nombre y "lo refirió X". */
    fun cliente(texto: String): Cliente {
        val t = Normalizer.normalize(texto, Normalizer.Form.NFC)
        // Primero el correo: "juan8325550187@gmail.com" no trae un teléfono.
        val correo = reCorreo.find(t)?.value ?: ""
        var resto = tapar(reCorreo, t)
        // "Sr. Roberto": el punto no termina la frase.
        resto = reTitulo.replace(resto) { it.value.dropLast(1) + " " }
        val telefono = reTelefono.find(resto)?.let { "(${it.groupValues[1]}) ${it.groupValues[2]}-${it.groupValues[3]}" } ?: ""
        resto = tapar(reTelefono, resto)

        var calle = ""
        var ciudad = ""
        var zip = ""
        fun leerCola(desde: Int) {
            val c = reCola.find(resto.substring(desde)) ?: return
            ciudad = c.groupValues[1].ifEmpty { c.groupValues[2] }
            zip = c.groupValues[3]
            if (c.value.isNotEmpty() && (ciudad + zip).isNotEmpty()) resto = tapar(desde until desde + c.value.length, resto)
        }
        direccion(resto)?.let { r ->
            calle = resto.substring(r).trim(' ', ',', '.')
            leerCola(r.last + 1)
            resto = tapar(r, resto)
        }

        val referido = reReferido.find(resto)?.groupValues?.get(1) ?: ""
        var nombre = sacarNombre(resto)
        if (ciudad.isEmpty()) {
            // "Roberto Salinas Tomball": la ciudad quedó pegada al nombre. "Katy López" sí es un nombre.
            for (c in ciudadesZona) {
                if (!nombre.endsWith(" $c", ignoreCase = true)) continue
                val antes = nombre.dropLast(c.length + 1)
                if (antes.contains(' ')) { nombre = antes; break }
            }
            var busca = resto
            for (n in listOf(nombre, referido)) {
                val i = if (n.isEmpty()) -1 else busca.indexOf(n, ignoreCase = true)
                if (i >= 0) busca = tapar(i until i + n.length, busca)
            }
            (reEnCiudad.find(busca) ?: reCiudad.find(busca))?.let { leerCola(it.groups[1]!!.range.first) }
        }
        ciudad = ciudadesZona.firstOrNull { it.equals(ciudad, ignoreCase = true) } ?: ciudad
        if (zip.isNotEmpty()) ciudad = if (ciudad.isEmpty()) "TX $zip" else "$ciudad, TX $zip"

        return Cliente(
            id = UUID.randomUUID().toString(), nombre = nombre, telefono = telefono, correo = correo,
            direccion = calle, ciudad = ciudad,
            origen = if (referido.isEmpty()) origen(t) else "Referido", referidoPor = referido,
            sistemaInteres = interes(t),
            notas = t.trim(),
        )
    }

    /** `t` ya trae tapados con "|" el correo, los teléfonos y la dirección. */
    private fun sacarNombre(t: String): String {
        fun partes(s: String) = s.split(',', '.', ';', '|', '\n').filter { it.isNotEmpty() }
        // Normalmente son las primeras palabras, antes de cualquier dato.
        for (p in partes(t.takeWhile { it != '|' && it !in '0'..'9' })) {
            nombreLimpio(p).let { if (it.isNotEmpty()) return it }
        }
        reSeLlama.find(t)?.let { m -> nombreLimpio(m.groupValues[1]).let { if (it.isNotEmpty()) return it } }
        // Empezó por el teléfono: "832 555 0187 Roberto Salinas". Solo cuenta si viene con mayúsculas.
        val sinNumeros = t.map { if (it in '0'..'9') '|' else it }.joinToString("")
        partes(sinNumeros).filter { it.isNotBlank() }.forEachIndexed { i, p ->
            val n = nombreLimpio(p)
            val fuertes = n.split(' ').filter { it.isNotEmpty() && normalizar(it) !in particulas }
            if (fuertes.isNotEmpty() && (i == 0 || fuertes.size >= 2) && fuertes.all { p.contains(it) } &&
                origen(p).isEmpty() && interes(p).isEmpty() && ciudadesZona.none { normalizar(it) == normalizar(n) }
            ) return n
        }
        return ""
    }

    private val palabrasRelleno = setOf("cliente", "nuevo", "nueva", "nombre", "se", "llama", "llamo", "es", "el", "la", "senor", "senora", "sr", "sra", "srta",
        "agrega", "agregar", "apunta", "anota", "hola", "soy", "mi", "buenas", "buenos", "dias", "tardes", "noches", "hable", "con", "llamar", "llamarle", "a", "al", "prospecto", "contacto")
    private val palabrasCorte = setOf("vive", "viven", "tel", "telefono", "cel", "celular", "movil", "numero", "direccion", "domicilio", "calle", "correo", "email", "whatsapp",
        "quiere", "quieren", "necesita", "necesitan", "esta", "en", "lo", "le", "me", "con", "su", "que", "referido", "referida", "recomendado", "recomendada", "interesado", "interesada",
        "interesados", "busca", "cita", "tiene", "tienen", "pidio", "pide", "dice", "llego", "por", "para", "llamo", "llamar", "llamarle", "llamarlo", "llamarla", "llamarles", "llamenle", "llamale",
        "llamen", "hablarle", "marcarle", "hoy", "manana", "pasado", "proxima", "domingo", "lunes", "martes", "miercoles", "jueves", "viernes", "sabado",
        "facebook", "instagram", "google", "tiktok")
    private val particulas = setOf("de", "del", "la", "las", "los", "y")

    /** Quita "cliente nuevo", "se llama"… y se detiene en palabras como "vive" o "teléfono". */
    fun nombreLimpio(t: String): String {
        val salida = mutableListOf<String>()
        for (p in t.split(' ', ':').filter { it.isNotEmpty() }) {
            val n = sinPuntuacion(normalizar(p))
            if (n.none { it.isLetter() } || (salida.isEmpty() && n in palabrasRelleno)) continue
            if (n in palabrasCorte || salida.size == 5) break
            if (salida.isNotEmpty() && n !in particulas && salida.count { normalizar(it) !in particulas } == 3) break
            salida += if (n in particulas && salida.isNotEmpty()) p.lowercase() else if (p == p.lowercase()) p.replaceFirstChar { it.uppercase() } else p
        }
        while (salida.isNotEmpty() && normalizar(salida.last()) in particulas) salida.removeAt(salida.lastIndex)
        return salida.joinToString(" ")
    }

    /** Quita comas, comillas, puntos… de las orillas. */
    internal fun sinPuntuacion(t: String): String = t.trim { it.category.code.startsWith("P") }

    fun interes(t: String): String {
        val p = " " + palabras(t).joinToString(" ") + " "
        fun dice(vararg claves: String) = claves.any { it in p }
        return listOfNotNull(
            if (dice("toda la casa", "casa completa", "casa entera", "whole home", "whole house", "purificacion")) "Purificación de toda la casa" else null,
            if (dice("osmosis", "alcalin", " ro ")) (if (dice("alcalin")) "Ósmosis inversa alcalina" else "Ósmosis inversa") else null,
            if (dice("suavizador", "ablandador", "softener")) "Suavizador" else null,
        ).joinToString(" + ")
    }

    private val origenes = listOf("facebook" to "Facebook", "instagram" to "Instagram", "tiktok" to "TikTok", "tik tok" to "TikTok", "google" to "Google",
        " pagina web " to "Página web", "puerta en puerta" to "Puerta en puerta", " feria " to "Evento", " evento " to "Evento")

    fun origen(t: String): String {
        val p = " " + palabras(t).joinToString(" ") + " "
        return origenes.firstOrNull { it.first in p }?.second ?: ""
    }

    // ----- Cuándo llamar (desde aquí el texto ya va normalizado, sin acentos) -----

    internal val numeros = mapOf("un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5, "seis" to 6,
        "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "once" to 11, "doce" to 12,
        "trece" to 13, "catorce" to 14, "quince" to 15, "dieciseis" to 16, "diecisiete" to 17, "dieciocho" to 18, "diecinueve" to 19, "veinte" to 20)
    internal val diasSemana = mapOf("domingo" to DayOfWeek.SUNDAY, "lunes" to DayOfWeek.MONDAY, "martes" to DayOfWeek.TUESDAY,
        "miercoles" to DayOfWeek.WEDNESDAY, "jueves" to DayOfWeek.THURSDAY, "viernes" to DayOfWeek.FRIDAY, "sabado" to DayOfWeek.SATURDAY)
    internal val partesDelDia = Regex("""\b(?:de|por|en) la (manana|tarde|noche)\b""")

    private val reAmPm = Regex("""(\d)\s*([ap])\s?\.?\s?m\b\.?""")
    private val reHoraConPunto = Regex("""\b(a las? \d{1,2})\.(\d{2})\b""")
    private val reHoraEnPalabra = Regex("""\b(a las?) (${numeros.filterValues { it <= 12 }.keys.joinToString("|")})\b""")
    private val reLlamar = Regex("""\b(llamar(le|lo|la|les)?|llamenle|llamale|llamen|hablarle|marcarle)\b[^.]*""")
    private val reHoras = listOf(
        Regex("""\ba las? (\d{1,2})(?::(\d{2}))?(?:\s*y (media|cuarto))?\s*((?:de|por|en) la (?:manana|tarde|noche)|am\b|pm\b)?"""),
        Regex("""\b(\d{1,2})(?::(\d{2}))?(?:\s*y (media|cuarto))?\s*(am|pm)\b"""),
    )

    /** El día de la semana que se dijo: primero el de "para el viernes", si no, el primero que salga. */
    internal fun diaSemana(palabras: List<String>): DayOfWeek? {
        var primero: DayOfWeek? = null
        palabras.forEachIndexed { i, p ->
            val n = diasSemana[p] ?: return@forEachIndexed
            if ("para" in palabras.subList(maxOf(0, i - 3), i)) return n
            primero = primero ?: n
        }
        return primero
    }

    /** "llamarle el martes a las 3" → esa fecha. null si el texto no dice cuándo llamar. */
    fun fechaLlamada(texto: String, ahora: LocalDateTime = LocalDateTime.now()): LocalDateTime? {
        var t = normalizar(texto).replace("\n", ". ")
        // "8 p. m." y "6.30" llevan puntos que no terminan la frase.
        t = reAmPm.replace(t) { "${it.groupValues[1]} ${it.groupValues[2]}m" }
        t = reHoraConPunto.replace(t) { "${it.groupValues[1]}:${it.groupValues[2]}" }
        t = reHoraEnPalabra.replace(t) { "${it.groupValues[1]} ${numeros[it.groupValues[2]]}" }
        val r = reLlamar.find(t) ?: return null
        val despues = momento(r.value, ahora)
        if (despues.dia != null) return despues.fecha
        // "mañana llamarle a las 3": el día se dijo antes, en la misma frase.
        val antes = t.substring(0, r.range.first).split(',', '.', ';').last()
        return momento(antes + " " + r.value, ahora).fecha
    }

    private class Momento(val dia: LocalDate?, val fecha: LocalDateTime?)

    private fun momento(original: String, ahora: LocalDateTime): Momento {
        var t = original
        var hora = 10
        var minuto = 0
        var parte = ""
        var conHora = false
        for (re in reHoras) {
            val m = re.find(t) ?: continue
            val h = m.groupValues[1].toInt()
            if (h > 23) continue
            hora = h
            conHora = true
            minuto = minOf(59, m.groupValues[2].toIntOrNull() ?: 0)
            if (m.groupValues[3] == "media") minuto = 30
            if (m.groupValues[3] == "cuarto") minuto = 15
            parte = m.groupValues[4]
            t = t.replaceRange(m.range, " ")
            break
        }
        // "el martes en la mañana" habla de la hora, no del día de mañana.
        partesDelDia.find(t)?.let {
            if (parte.isEmpty()) parte = it.value
            t = partesDelDia.replace(t, " ")
        }
        val deTarde = "tarde" in parte || "noche" in parte || parte == "pm"
        val deManana = "manana" in parte || parte == "am"
        if (!conHora) hora = if ("noche" in parte) 19 else if (deTarde) 16 else 10
        else if (hora < 12 && (deTarde || (!deManana && hora < 8))) hora += 12

        val dichas = palabras(t)
        val p = " " + dichas.joinToString(" ") + " "
        val hoy = ahora.toLocalDate()
        val dia = when {
            " pasado manana " in p -> hoy.plusDays(2)
            " manana " in p -> hoy.plusDays(1)
            " hoy " in p -> hoy
            " proxima semana " in p || " semana que viene " in p -> hoy.plusDays(7)
            else -> diaSemana(dichas)?.let { hoy.with(TemporalAdjusters.next(it)) }
        } ?: return Momento(null, null)
        var f = dia.atTime(hora, minuto)
        // Son las 4 y dice "hoy a las 8": es a las 8 de la noche.
        if (dia == hoy && conHora && parte.isEmpty() && hora < 12 && !f.isAfter(ahora)) f = dia.atTime(hora + 12, minuto)
        return Momento(dia, if (f.isAfter(ahora)) f else null)
    }
}
