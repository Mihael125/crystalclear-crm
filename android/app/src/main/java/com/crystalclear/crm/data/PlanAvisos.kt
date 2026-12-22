package com.crystalclear.crm.data

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Un aviso programado. `llamada` es la hora de la llamada (null si es de compras). */
data class Aviso(
    val id: String,
    val fecha: LocalDateTime,
    val titulo: String,
    val cuerpo: String,
    val clienteId: String? = null,
    val llamada: LocalDateTime? = null,
) {
    /**
     * Android puede entregar el aviso tarde (ahorro de batería, teléfono apagado): lo que dice tiene que ser verdad
     * a la hora en que sale. null = ya no sirve mostrarlo.
     */
    fun cuerpoAl(ahora: LocalDateTime): String? {
        // El cambio de filtros sigue pendiente aunque el teléfono haya estado apagado ese día.
        if (id.startsWith(PlanAvisos.idFiltro(""))) return cuerpo
        if (ahora.toLocalDate() != fecha.toLocalDate() && ahora.toLocalDate() != llamada?.toLocalDate()) return null
        if (llamada == null) return cuerpo
        val segundos = Duration.between(ahora, llamada).seconds
        val minutos = (segundos + 59) / 60
        return when {
            minutos >= SugerenciaLlamada.MINUTOS_AVISO_ANTES - 2 -> cuerpo
            segundos > 0 -> "En $minutos ${if (minutos == 1L) "minuto" else "minutos"}. $ABRIR"
            segundos > -5 * 60 -> "Es ahora. $ABRIR"
            else -> {
                val hora = "${(llamada.hour + 11) % 12 + 1}:${llamada.minute.toString().padStart(2, '0')} ${if (llamada.hour < 12) "a. m." else "p. m."}"
                "Era a ${if (hora.startsWith("1:")) "la" else "las"} $hora $ABRIR"
            }
        }
    }

    companion object {
        const val ABRIR = "Toca para abrir su ficha."
    }
}

/** Decide qué avisos lleva este teléfono. Sin nada de Android, para poder probarlo. */
object PlanAvisos {
    /** Android permite 500 alarmas por app: van las más próximas. */
    private const val MAXIMO = 400

    fun idLlamada(clienteId: String) = "llamada-$clienteId"
    fun idFiltro(clienteId: String) = "filtro-$clienteId"

    /** Una semana antes, a las 9; si ya falta menos, el mero día. */
    private fun deFiltros(c: Cliente, ahora: LocalDateTime): Aviso? {
        val toca = c.proximoCambioFiltros ?: return null
        val cuando = listOf(toca.minusDays(Filtros.DIAS_AVISO), toca).map { it.atTime(9, 0) }.firstOrNull { it.isAfter(ahora) } ?: return null
        val dia = "${toca.dayOfMonth} de ${MESES[toca.monthValue - 1]}"
        return Aviso(idFiltro(c.id), cuando, "Cambio de filtros: ${c.nombre}", "Fecha del cambio: $dia. ${Aviso.ABRIR}", c.id)
    }
    private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")

    /** Aviso 15 minutos antes; si falta menos, a la hora de la llamada. null si ya pasó. */
    fun deLlamada(clienteId: String, nombre: String, llamada: LocalDateTime, ahora: LocalDateTime): Aviso? {
        if (!llamada.isAfter(ahora)) return null
        val antes = llamada.minusMinutes(SugerenciaLlamada.MINUTOS_AVISO_ANTES)
        val aTiempo = antes.isAfter(ahora)
        return Aviso(
            id = idLlamada(clienteId), fecha = if (aTiempo) antes else llamada, titulo = "Toca llamar a $nombre",
            cuerpo = if (aTiempo) "En 15 minutos. ${Aviso.ABRIR}" else "Es ahora. ${Aviso.ABRIR}",
            clienteId = clienteId, llamada = llamada,
        )
    }

    private fun Cliente.pideLlamada() = estado != EstadoCliente.PERDIDO && estado != EstadoCliente.INSTALADO

    /** Exactamente lo que dicen los datos del equipo. */
    fun armar(
        clientes: List<Cliente>, compras: List<Compra>, sistemas: List<Sistema>,
        yo: Miembro, miembros: List<Miembro>, ahora: LocalDateTime = LocalDateTime.now(),
    ): List<Aviso> {
        val otros = miembros.filter { it.activo && it.id != yo.id }.map { it.nombre }.toSet() - yo.nombre
        val lista = clientes.filter { it.pideLlamada() && it.asignadoA !in otros }
            .mapNotNull { c -> c.proximaLlamada?.let { deLlamada(c.id, c.nombre, it, ahora) } }.toMutableList()
        clientes.filter { it.asignadoA !in otros }.mapNotNullTo(lista) { deFiltros(it, ahora) }
        if (yo.rol == Rol.DUENO) {
            // Un día antes de que venza una compra, a las 9.
            compras.filter { it.estado == EstadoCompra.APROBADA || it.estado == EstadoCompra.POR_APROBAR }
                .groupBy { it.fechaLimite }
                .forEach { (dia: LocalDate, k) ->
                    val aviso = dia.minusDays(1).atTime(9, 0)
                    if (!aviso.isAfter(ahora)) return@forEach
                    val nombres = k.take(3).joinToString(", ") { x -> "${x.cantidad} × ${sistemas.firstOrNull { it.id == x.sistemaId }?.nombre ?: "sistema"}" }
                    lista += Aviso("compra-$dia", aviso, if (k.size == 1) "Mañana vence una compra" else "Mañana vencen ${k.size} compras", nombres)
                }
        }
        return lista.sortedBy { it.fecha }.take(MAXIMO)
    }

    /** Avisos de llamada y de filtros que ya salieron y todavía sirven. Los demás se quitan: ya se registró o se movió la llamada. */
    fun llamadasVigentes(clientes: List<Cliente>, ahora: LocalDateTime = LocalDateTime.now()): Set<String> {
        val pronto = ahora.plusMinutes(SugerenciaLlamada.MINUTOS_AVISO_ANTES)
        return clientes.filter { c -> c.pideLlamada() && c.proximaLlamada?.isAfter(pronto) == false }.map { idLlamada(it.id) }.toSet() +
            clientes.filter { it.tocanFiltros(ahora.toLocalDate()) }.map { idFiltro(it.id) }
    }
}
