package com.crystalclear.crm.data

import android.content.Context
import android.net.Uri
import java.text.Normalizer
import java.util.UUID
import kotlin.math.abs

/** Un renglón leído en la captura. `y` va de 0 (arriba) a 1 (abajo); `alto` es el tamaño de la letra. */
data class LineaCaptura(val id: Int, val texto: String, val y: Double = 0.5, val alto: Double = 0.02)

/** Un pedazo de texto como lo entrega el lector, con medidas de 0 a 1 respecto a la imagen. `y` es el centro. */
internal data class Pieza(val texto: String, val x: Double, val y: Double, val alto: Double)

/**
 * Saca nombre, teléfonos, correo y dirección de una captura de pantalla.
 * Todo se lee dentro del teléfono: la imagen no se sube ni se guarda.
 */
object Captura {
    /** Lee el texto de la imagen. Lanza una excepción si no se puede abrir. */
    suspend fun leer(context: Context, uri: Uri): List<LineaCaptura> = ordenar(LectorImagen.leer(context, uri))

    /** Orden de lectura: por renglón y, dentro del renglón, de izquierda a derecha. */
    internal fun ordenar(piezas: List<Pieza>): List<LineaCaptura> {
        val renglones = mutableListOf<MutableList<Pieza>>()
        for (p in piezas.sortedBy { it.y }) {
            val primero = renglones.lastOrNull()?.first()
            if (primero != null && abs(primero.y - p.y) < minOf(primero.alto, p.alto) * 0.5) renglones.last() += p
            else renglones += mutableListOf(p)
        }
        return renglones.flatMap { r -> r.sortedBy { it.x } }.mapIndexed { i, p -> LineaCaptura(i, p.texto, p.y, p.alto) }
    }

    // ---------- Entender los datos ----------

    /** `equipo`: sus nombres, teléfonos y correos salen en las conversaciones, pero no son del cliente. */
    fun cliente(lineas: List<LineaCaptura>, equipo: List<Miembro> = emptyList()): Cliente {
        val limpias = lineas.map { it.copy(texto = limpiar(it.texto)) }.filter { it.texto.isNotEmpty() }
        val todo = limpias.joinToString(", ") { it.texto }
        val suyos = equipo.map { m -> m.telefono.filter { it.isDigit() }.takeLast(10) }.toSet()
        val correosSuyos = equipo.map { it.correo.lowercase() }.toSet()
        fun ajenos(l: List<LineaCaptura>) = telefonos(l).filter { t -> t.filter { it.isDigit() } !in suyos }
        val correo = correos(limpias).firstOrNull { it !in correosSuyos } ?: ""
        val quien = nombre(limpias, correo, equipo)
        var tels = ajenos(limpias)
        // Si salen varias personas, el teléfono bueno es el que está junto a ese nombre, no el primero de la pantalla.
        if (tels.size > 1 && quien.isNotEmpty()) {
            val buscado = Organizador.normalizar(quien)
            val i = limpias.indexOfFirst { Organizador.normalizar(it.texto).contains(buscado) }
            val t = if (i < 0) null else ajenos(limpias.drop(i)).firstOrNull()
            if (t != null) tels = listOf(t) + (tels - t)
        }
        // La dirección se busca sin teléfonos ni correos, para que sus números no confundan.
        val sinContacto = limpias.filter { Organizador.palabras(it.texto).joinToString(" ") !in etiquetas }
            .joinToString(", ") { sinTelefonosNiCorreos(it.texto) }
        val base = Organizador.cliente(sinContacto)
        return Cliente(
            id = UUID.randomUUID().toString(), nombre = quien, telefono = tels.getOrNull(0) ?: "",
            otroTelefono = tels.getOrNull(1) ?: "", correo = conGuionBajo(limpias, correo, quien), direccion = base.direccion, ciudad = base.ciudad,
            origen = Organizador.origen(todo), sistemaInteres = Organizador.interes(todo),
        )
    }

    /** Lo escrito o dictado manda; la captura llena lo que falte. */
    fun juntar(escrito: Cliente, leido: Cliente): Cliente {
        val telefono = escrito.telefono.ifEmpty { leido.telefono }
        return escrito.copy(
            nombre = escrito.nombre.ifEmpty { leido.nombre },
            telefono = telefono,
            otroTelefono = escrito.otroTelefono.ifEmpty {
                listOf(leido.telefono, leido.otroTelefono).firstOrNull { it.isNotEmpty() && it != telefono } ?: ""
            },
            correo = escrito.correo.ifEmpty { leido.correo },
            direccion = escrito.direccion.ifEmpty { leido.direccion },
            ciudad = escrito.ciudad.ifEmpty { leido.ciudad },
            origen = escrito.origen.ifEmpty { leido.origen },
            sistemaInteres = escrito.sistemaInteres.ifEmpty { leido.sistemaInteres },
        )
    }

    // ---------- Piezas ----------

    private val etiquetas = setOf("city", "ciudad", "state", "estado", "zip", "zip code", "codigo postal", "address", "street address", "direccion",
        "home", "work", "email", "phone", "phone number", "street", "calle", "county", "country")
    // Los datos de la propia empresa salen en muchas capturas: no son del cliente.
    private const val TELEFONO_PROPIO = "3467949398"
    private const val DOMINIO_PROPIO = "crystalclearwatertech.com"

    // Ver en Organizador por qué no se usan \b ni \s solos.
    private const val INI = """(?<![\p{L}\p{N}_])"""
    private const val FIN = """(?![\p{L}\p{N}_])"""
    private const val E = """[\s\p{Z}]"""
    private val reTelefono = Regex("""(?<!\d)(?:\+?1[\s\p{Z}.\-]*)?\(?([2-9]\d{2})\)?[\s\p{Z}.\-]*([2-9]\d{2})[\s\p{Z}.\-]*(\d{4})(?!\d)""")
    private val reCorreo = Regex("""[A-Za-z0-9._%+\-]+$E?@$E?[A-Za-z0-9\-]+(?:\.[A-Za-z0-9\-]+)*\.[A-Za-z]{2,}""")
    private val reEtiquetaNombre = Regex(
        """^(?:nombre completo|nombre y apellidos?|nombre del cliente|full[ _]?name|first[ _]?name|nombres?|name|(?:cliente|customer|contacto|contact)(?=$E*(?::|$))|(?:de|from)(?=$E*:))$FIN$E*[:\-]?$E*(.*)$""",
        RegexOption.IGNORE_CASE)
    private val reEtiquetaApellido = Regex("""^(?:last[ _]?name|apellidos?)$E*[:\-]?$E*(.*)$""", RegexOption.IGNORE_CASE)
    private val rePresentacion = Regex(
        """$INI(?:[Mm]e llamo|[Mm]i nombre es|[Ss]oy|[Mm]y name is|[Tt]his is|I am|I['’]m)$E+([A-ZÁÉÍÓÚÑ][\p{L}'’\-]+(?:$E+(?:(?:de|del|la|los)$E+)*[A-ZÁÉÍÓÚÑ][\p{L}'’\-]+){0,3})""")

    private val noEsNombre: Set<String> = """
        mensaje mensajes message messages mobile movil celular cell phone telefono home casa work trabajo info call calls llamar llamada llamadas video facetime mail
        contact contacts contacto contactos editar edit done listo atras back share compartir notes notas hoy today ayer yesterday lunes martes miercoles jueves viernes
        sabado domingo monday tuesday wednesday thursday friday saturday sunday enero febrero marzo abril mayo junio julio agosto septiembre octubre noviembre diciembre
        january february march april may june july august september october november december jan feb mar apr jun jul aug sep oct nov dec dic ene abr ago whatsapp facebook
        instagram messenger google tiktok lead leads form formulario nuevo nueva new water agua system sistema sistemas enviar send sent enviado delivered entregado read leido
        gracias thanks thank hola hi hello hey buenas buenos buen dias tardes noches good morning afternoon crystalclear crystal clear technology texas tx united states usa
        search buscar status estado created creado date fecha email correo name nombre address direccion domicilio city ciudad state zip code codigo postal inbox reply
        forward responder reenviar interested interesado interesada quote cotizacion free gratis test type text texto photo foto photos fotos add agregar block bloquear
        favorites favoritos emergency location ubicacion online linea last first full apellido apellidos cliente customer details detalles more mas less menos unread
        street drive road lane avenue court boulevard source origen campaign ad anuncio osmosis softener suavizador filter filtro quiero necesito want need please favor
        recents recientes voicemail buzon keypad teclado llc inc company empresa menu close cerrar cancel cancelar save guardar view ver open abrir pay request music
        """.split(Regex("""\s+""")).filter { it.isNotEmpty() }.toSet()
    private val particulas = setOf("de", "del", "la", "las", "los", "y", "da", "van", "von")

    private val guiones = Regex("[–—‑‐−]")

    private fun limpiar(t: String): String =
        Normalizer.normalize(t, Normalizer.Form.NFC).replace('\u00A0', ' ').replace('\u202F', ' ').replace(guiones, "-")
            .trim { it.isWhitespace() || it in "~•·|<>›‹" }

    private fun sinTelefonosNiCorreos(t: String): String = reTelefono.replace(reCorreo.replace(t, " "), " ")

    internal fun telefonos(lineas: List<LineaCaptura>): List<String> =
        lineas.flatMap { reTelefono.findAll(it.texto) }.map { it.groupValues }
            .filter { it[1] + it[2] + it[3] != TELEFONO_PROPIO }
            .map { "(${it[1]}) ${it[2]}-${it[3]}" }.distinct()

    internal fun correos(lineas: List<LineaCaptura>): List<String> =
        lineas.flatMap { reCorreo.findAll(it.texto) }.map { m ->
            val c = m.value.filterNot { it.isWhitespace() }.lowercase()
            if (c.endsWith(".con")) c.dropLast(1) + "m" else c
        }.filter { !it.endsWith("@$DOMINIO_PROPIO") }.distinct()

    private val antesDeCorreo = setOf("es", "correo", "email", "mail", "e", "a", "al", "is", "at", "to", "en", "o", "u", "y", "and", "or", "mi", "my",
        "electronico", "address", "cc", "de", "from", "seria", "por", "con", "via", "me")

    /** El lector de Google cambia "_" por un espacio: "carmen_ortiz@…" llega como "carmen ortiz@…". Devuelve esa palabra suelta. */
    private fun palabraSuelta(lineas: List<LineaCaptura>, correo: String): String? {
        val usuario = correo.substringAfterLast('_').substringBefore('@')
        for (l in lineas) for (m in reCorreo.findAll(l.texto)) {
            if (usuario.isEmpty() || !m.value.lowercase().startsWith(usuario)) continue
            val antes = l.texto.substring(0, m.range.first)
            if (!antes.endsWith(' ')) continue
            val p = antes.trimEnd().substringAfterLast(' ')
            if (p.length >= 2 && p.all { it in 'a'..'z' || it in '0'..'9' || it == '.' } && !p.endsWith('.') && p !in antesDeCorreo) return p
        }
        return null
    }

    private fun conGuionBajo(lineas: List<LineaCaptura>, correo: String, nombre: String): String {
        if (correo.isEmpty()) return correo
        val p = palabraSuelta(lineas, correo) ?: return correo
        // Solo se une si es parte del nombre; si no, se avisa y decide la persona.
        return if (Organizador.normalizar(p) in Organizador.palabras(nombre)) "${p}_$correo" else correo
    }

    /** true = al correo le puede faltar un guion bajo; hay que compararlo con la captura. */
    fun correoDudoso(lineas: List<LineaCaptura>, correo: String): Boolean =
        correo.isNotEmpty() && palabraSuelta(lineas.map { it.copy(texto = limpiar(it.texto)) }, correo) != null

    internal fun nombre(lineas: List<LineaCaptura>, correo: String, equipo: List<Miembro> = emptyList()): String {
        val delEquipo = equipo.map { Organizador.palabras(it.nombre).toSet() }.filter { it.isNotEmpty() }
        /** "Mihael" o "Mihael Pérez" es del equipo; "Mihael López" puede ser un cliente. */
        fun esDelEquipo(t: String): Boolean {
            val p = Organizador.palabras(t)
            return p.isNotEmpty() && delEquipo.any { it.containsAll(p) }
        }
        // 1. Formularios: "Nombre: …" en el mismo renglón, al lado o abajo.
        conEtiqueta(reEtiquetaNombre, lineas)?.takeUnless(::esDelEquipo)?.let { n ->
            val apellido = if (' ' in n) null else conEtiqueta(reEtiquetaApellido, lineas)
            return bonito(if (apellido == null) n else "$n $apellido")
        }
        // 2. Mensajes: "Hola, soy…"
        for (m in rePresentacion.findAll(lineas.joinToString(" ") { it.texto })) {
            val palabras = m.groupValues[1].split(' ').filter { it.isNotEmpty() }
                .takeWhile { Organizador.normalizar(it) !in noEsNombre }
                .dropLastWhile { Organizador.normalizar(it) in particulas }
            val n = palabras.joinToString(" ")
            if (palabras.isNotEmpty() && !esDelEquipo(n)) return bonito(n)
        }
        // 3. Lo que más parece un nombre: letra grande, arriba, cerca del teléfono o parecido al correo.
        val usuario = Organizador.normalizar(correo.substringBefore("@"))
        val altoMayor = maxOf(lineas.maxOfOrNull { it.alto } ?: 1.0, 0.0001)
        val conDato = lineas.indices.filter { reTelefono.containsMatchIn(lineas[it].texto) || '@' in lineas[it].texto }
        var mejor = ""
        var masPuntos = 0.0
        lineas.forEachIndexed { i, l ->
            val t = sinTelefonosNiCorreos(l.texto).trim { it in " ,:;-()<>" }
            if (!pareceNombre(t) || esDelEquipo(t)) return@forEachIndexed
            val palabras = Organizador.palabras(t)
            val enCorreo = palabras.any { it.length >= 3 && it in usuario }
            if (palabras.size == 1 && !enCorreo) return@forEachIndexed
            var p = 2 * l.alto / altoMayor + 0.5 * (1 - l.y)
            if (enCorreo) p += 2
            if (conDato.any { abs(it - i) <= 2 }) p += 1
            if (palabras.size == 1) p -= 1
            if (p > masPuntos) { mejor = t; masPuntos = p }
        }
        return bonito(mejor)
    }

    private fun conEtiqueta(re: Regex, lineas: List<LineaCaptura>): String? {
        lineas.forEachIndexed { i, l ->
            val m = re.find(l.texto) ?: return@forEachIndexed
            val resto = m.groupValues[1].trim { it in " :*-" }
            val candidato = if (resto.isEmpty()) lineas.getOrNull(i + 1)?.texto else resto
            if (candidato != null && pareceNombre(candidato, etiquetado = true)) return candidato
        }
        return null
    }

    private fun pareceNombre(t: String, etiquetado: Boolean = false): Boolean {
        val palabras = t.split(' ').filter { it.isNotEmpty() }
        if (palabras.size !in 1..5 || t.length !in 3..45) return false
        val junto = Organizador.normalizar(t)
        if (Organizador.ciudadesZona.any { Organizador.normalizar(it) == junto }) return false
        return palabras.all { p ->
            val n = Organizador.sinPuntuacion(Organizador.normalizar(p))
            p.all { it.isLetter() || it in "'’-." } && p.first().isLetter() && n !in noEsNombre &&
                (etiquetado || p.first().isUpperCase() || n in particulas)
        }
    }

    /** "ROBERTO SALINAS" o "roberto salinas" → "Roberto Salinas". Si ya trae mayúsculas mezcladas, se respeta. */
    private fun bonito(t: String): String {
        if (t != t.uppercase() && t != t.lowercase()) return t
        return t.lowercase().split(' ').filter { it.isNotEmpty() }
            .mapIndexed { i, p -> if (i > 0 && p in particulas) p else p.replaceFirstChar { it.uppercase() } }.joinToString(" ")
    }
}
