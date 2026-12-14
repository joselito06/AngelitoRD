package com.jbncode.angelitord.utils

import org.json.JSONObject
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Avisos de mantenimiento y novedades desde Remote Config, sin publicar otra versión. [R-43]
 * Paso a paso para programarlos: docs/mantenimiento.md.
 *
 * Parámetros:
 * - `app_notice` (JSON, por defecto `{}`): el aviso.
 * - `maintenance_now` (booleano): emergencia, pantalla de mantenimiento ya y sin hora de fin.
 */
enum class NoticeType { MAINTENANCE, INFO }

/**
 * Un aviso. Las fechas son instantes (milisegundos UTC): en el JSON van en ISO 8601 con su
 * diferencia horaria ("2026-12-20T02:00:00-04:00") y en la app se muestran en la zona del teléfono.
 *
 * @param showFrom desde cuándo se ve la tarjeta (null = ya).
 * @param start inicio del mantenimiento (para la pantalla y el texto de la tarjeta).
 * @param end fin: la tarjeta y la pantalla desaparecen solas (null = hasta que la cierren o cambie el id).
 * @param block true = pantalla de mantenimiento entre [start] y [end].
 * @param messages idioma ("es", "en"…) -> texto. Vacío = textos de la app.
 */
data class AppNotice(
    val id: String,
    val type: NoticeType,
    val showFrom: Long? = null,
    val start: Long? = null,
    val end: Long? = null,
    val block: Boolean = false,
    val messages: Map<String, String> = emptyMap(),
) {
    /** El texto en el idioma pedido; si no está, en español; si tampoco, null (textos de la app). */
    fun message(language: String): String? =
        messages[language]?.takeIf { it.isNotBlank() } ?: messages["es"]?.takeIf { it.isNotBlank() }
}

/** Pantalla de mantenimiento. [until] null = "Volvemos pronto". */
data class MaintenanceBlock(val until: Long?, val notice: AppNotice? = null)

/** Lo que muestra la app ahora: la tarjeta en Mis grupos y/o la pantalla de mantenimiento. */
data class NoticeState(val card: AppNotice? = null, val block: MaintenanceBlock? = null)

object AppNoticeRules {

    /** Lee `app_notice`. Cualquier error (JSON roto, sin id, fecha mal escrita) = sin aviso. */
    fun parse(json: String?): AppNotice? {
        if (json.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(json)
            val id = obj.optString("id").trim()
            if (id.isEmpty()) return null
            val type = when (obj.optString("type").lowercase()) {
                "maintenance" -> NoticeType.MAINTENANCE
                "info" -> NoticeType.INFO
                else -> return null
            }
            val messages = obj.optJSONObject("message")?.let { m ->
                m.keys().asSequence().associateWith { m.optString(it) }.filterValues { it.isNotBlank() }
            }.orEmpty()
            AppNotice(
                id = id,
                type = type,
                showFrom = time(obj, "showFrom"),
                start = time(obj, "start"),
                end = time(obj, "end"),
                block = obj.optBoolean("block", false),
                messages = messages
            )
        } catch (_: Exception) {
            null
        }
    }

    /** "2026-12-20T02:00:00-04:00" o "...Z" -> milisegundos. Sin el campo = null; mal escrito = error. */
    private fun time(obj: JSONObject, key: String): Long? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val text = obj.getString(key).trim()
        if (text.isEmpty()) return null
        return OffsetDateTime.parse(text).toInstant().toEpochMilli()
    }

    /**
     * Pantalla de mantenimiento ahora, o null.
     * - `maintenance_now`: siempre, sin hora de fin (con el texto del aviso si es de mantenimiento).
     * - Aviso de mantenimiento con `block` y `start`: desde start hasta end (sin end, hasta que se quite).
     */
    fun block(notice: AppNotice?, maintenanceNow: Boolean, now: Long): MaintenanceBlock? {
        if (maintenanceNow) {
            return MaintenanceBlock(until = null, notice = notice?.takeIf { it.type == NoticeType.MAINTENANCE })
        }
        notice ?: return null
        val start = notice.start ?: return null
        if (notice.type != NoticeType.MAINTENANCE || !notice.block) return null
        if (now < start) return null
        if (notice.end != null && now >= notice.end) return null
        return MaintenanceBlock(until = notice.end, notice = notice)
    }

    /** Tarjeta de Mis grupos: entre showFrom y end, si no la cerraron. Sin end, hasta que la cierren. */
    fun card(notice: AppNotice?, now: Long, dismissed: Set<String>): AppNotice? {
        notice ?: return null
        if (notice.id in dismissed) return null
        if (notice.showFrom != null && now < notice.showFrom) return null
        if (notice.end != null && now >= notice.end) return null
        return notice
    }

    fun state(notice: AppNotice?, maintenanceNow: Boolean, now: Long, dismissed: Set<String>): NoticeState {
        val block = block(notice, maintenanceNow, now)
        return NoticeState(card = if (block == null) card(notice, now, dismissed) else null, block = block)
    }

    /** Próximo momento en que cambia lo que se muestra (para no tener que revisar cada minuto). */
    fun nextChange(notice: AppNotice?, now: Long): Long? =
        listOfNotNull(notice?.showFrom, notice?.start, notice?.end).filter { it > now }.minOrNull()

    /** Hay algo que mirar: vale la pena volver a pedir Remote Config al volver a la app. */
    fun isActive(notice: AppNotice?, maintenanceNow: Boolean, now: Long): Boolean =
        maintenanceNow || card(notice, now, emptySet()) != null

    /** El instante en la zona del teléfono (para mostrar fecha y hora). */
    fun inZone(millis: Long, zone: ZoneId): ZonedDateTime = Instant.ofEpochMilli(millis).atZone(zone)

    /** Inicio y fin caen el mismo día en esa zona: se muestra "sábado 20 de diciembre, 2:00–4:00". */
    fun sameDay(start: Long, end: Long, zone: ZoneId): Boolean =
        inZone(start, zone).toLocalDate() == inZone(end, zone).toLocalDate()
}
