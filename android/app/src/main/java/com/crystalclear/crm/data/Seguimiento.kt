package com.crystalclear.crm.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Próxima llamada que la app sugiere sola después de registrar una llamada. */
data class SugerenciaLlamada(
    val fecha: LocalDateTime,
    val motivo: String,
) {
    /** El aviso sale 15 minutos antes de la llamada. */
    val aviso: LocalDateTime get() = fecha.minusMinutes(MINUTOS_AVISO_ANTES)

    companion object {
        const val MINUTOS_AVISO_ANTES = 15L
    }
}

object Seguimiento {
    val MANANA: LocalTime = LocalTime.of(10, 0)
    val TARDE: LocalTime = LocalTime.of(16, 0)
    val NOCHE_TEMPRANO: LocalTime = LocalTime.of(18, 0)

    /** Suma días hábiles (lunes a viernes) a una fecha. */
    fun sumarDiasHabiles(desde: LocalDate, dias: Int): LocalDate {
        var fecha = desde
        var faltan = dias
        while (faltan > 0) {
            fecha = fecha.plusDays(1)
            if (fecha.dayOfWeek != DayOfWeek.SATURDAY && fecha.dayOfWeek != DayOfWeek.SUNDAY) {
                faltan--
            }
        }
        return fecha
    }

    /** Si la última llamada fue en la mañana, la siguiente va en la tarde, y al revés. */
    private fun horaContraria(ahora: LocalDateTime): LocalTime =
        if (ahora.hour < 12) TARDE else MANANA

    /**
     * Devuelve la próxima llamada sugerida, o null cuando ya no hay que volver a llamar
     * (vendido o no le interesa).
     */
    fun sugerir(
        resultado: ResultadoLlamada,
        ahora: LocalDateTime,
        conQuien: ConQuienConsulta = ConQuienConsulta.PAREJA,
    ): SugerenciaLlamada? {
        val hoy = ahora.toLocalDate()
        return when (resultado) {
            ResultadoLlamada.CONTESTO -> SugerenciaLlamada(
                sumarDiasHabiles(hoy, 2).atTime(MANANA),
                "Seguimiento normal: 2 días hábiles después.",
            )
            ResultadoLlamada.NO_CONTESTO -> SugerenciaLlamada(
                sumarDiasHabiles(hoy, 1).atTime(horaContraria(ahora)),
                "Se vuelve a intentar el siguiente día hábil, a otra hora.",
            )
            ResultadoLlamada.BUZON -> SugerenciaLlamada(
                sumarDiasHabiles(hoy, 1).atTime(horaContraria(ahora)),
                "Se vuelve a intentar el siguiente día hábil, a otra hora.",
            )
            ResultadoLlamada.LO_VA_A_CONSULTAR -> SugerenciaLlamada(
                sumarDiasHabiles(hoy, 2).atTime(NOCHE_TEMPRANO),
                "Le das 2 días hábiles para que lo hable con ${conQuien.enFrase}, y la llamada " +
                    "cae en la tarde, cuando es más fácil que estén juntos.",
            )
            ResultadoLlamada.COTIZADO -> SugerenciaLlamada(
                sumarDiasHabiles(hoy, 3).atTime(MANANA),
                "Le das 3 días hábiles para revisar la cotización.",
            )
            ResultadoLlamada.VENDIDO, ResultadoLlamada.NO_LE_INTERESA -> null
        }
    }

    /** Estado en que queda el cliente según el resultado de la llamada. */
    fun nuevoEstado(actual: EstadoCliente, resultado: ResultadoLlamada): EstadoCliente = when (resultado) {
        ResultadoLlamada.LO_VA_A_CONSULTAR -> EstadoCliente.CONSULTANDO
        ResultadoLlamada.COTIZADO -> EstadoCliente.COTIZADO
        ResultadoLlamada.VENDIDO -> EstadoCliente.VENDIDO
        ResultadoLlamada.NO_LE_INTERESA -> EstadoCliente.PERDIDO
        ResultadoLlamada.CONTESTO,
        ResultadoLlamada.NO_CONTESTO,
        ResultadoLlamada.BUZON -> if (actual == EstadoCliente.NUEVO) EstadoCliente.POR_LLAMAR else actual
    }
}
