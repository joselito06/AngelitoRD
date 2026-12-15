package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.PropertyName

@Keep
data class AngelitoGroup(
    @DocumentId
    val groupId: String = "",
    val groupName: String = "",
    val adminId: String = "", // Usuario creador/administrador
    val members: List<String> = emptyList(), // Lista de IDs de usuarios
    // uid -> nombre, para mostrar la lista de miembros sin leer cada users/{uid}. [P-01]
    // "" = usuario eliminado (anonimizado) [C-07]. Puede faltar en grupos viejos sin migrar.
    val memberNames: Map<String, String> = emptyMap(),
    // Código de invitación actual (sin guion). Apunta a invite_codes/{código}. [E-02]
    // Vacío en grupos viejos hasta que el admin abre el grupo.
    val inviteCode: String = "",
    // uid de quienes pidieron entrar y esperan respuesta (contador del admin). [E-09]
    val pendingRequests: List<String> = emptyList(),
    // uid -> lista de deseos. La app muestra solo la propia y la de mi angelito. [A-02]
    val wishlists: Map<String, String> = emptyMap(),
    // uid de quienes ya vieron su angelito en este sorteo (nunca a quién les tocó). [S-07]
    val viewedBy: List<String> = emptyList(),
    // uid -> nombre de quienes no pueden volver a solicitar (bloqueados y expulsados). [E-10]
    val blocked: Map<String, String> = emptyMap(),
    // Parejas que no pueden tocarse entre sí, como "uidA|uidB" (ordenados). Solo antes del
    // sorteo. Las ven todos los miembros (no son secretas). [S-09]
    val exclusions: List<String> = emptyList(),
    // uid del admin que "solo organiza": no da ni recibe regalo. "" = todos participan. Es
    // un uid y no un sí/no para que siga siendo correcto si después cambia el admin. [S-10]
    val organizerOnlyUid: String = "",
    val status: GroupStatus = GroupStatus.PENDING,
    // Las asignaciones NO van aquí: están en angelito_groups/{id}/assignments/{giverId}
    // y cada miembro solo puede leer la suya. [S-03]
    val drawnAt: Timestamp? = null, // Cuándo se hizo el sorteo [S-05]
    val budget: Double? = null,
    // Moneda del presupuesto, código ISO 4217 ("DOP", "USD", "EUR"). null = grupo viejo:
    // se muestra en RD$ (currencyCode()). Todos los miembros ven esta, no la de su país. [R-32]
    val currency: String? = null,
    // El día del evento, guardado como la medianoche UTC de esa fecha (así la da el calendario).
    val eventDate: Long? = null,
    // Hora del evento: minutos desde la medianoche, en la zona del grupo (0 a 1439). null = sin
    // hora. Va aparte de eventDate. [G-03, R-33]
    val eventTime: Int? = null,
    // Zona horaria IANA del evento ("America/Santo_Domingo"): la del teléfono del admin al crear
    // o cambiar la fecha, o la que eligió. null = grupo viejo: República Dominicana. [R-33]
    val timeZone: String? = null,
    // Diferencia con UTC de esa zona EN LA FECHA DEL EVENTO (con horario de verano), en minutos:
    // -240 en RD, 60 en Madrid en invierno. firestore.rules la usa para saber cuándo empieza y
    // termina el día del evento. null = grupo viejo: -240. [R-33]
    val utcOffsetMinutes: Int? = null,
    val description: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val revealedAt: Long? = null, // Cuando se revelen los angelitos
    // El admin lo marcó como completado (status COMPLETED guardado) [R-11]
    val completedAt: Timestamp? = null,
    // Ya estaba revelado al completarlo: la lista de quién le regaló a quién sigue visible [R-11]
    val wasRevealed: Boolean = false,
    // Hasta cuándo sale en "Activos"; después, en "Archivados". Se calcula con activeUntilFor
    // (GroupLifecycle.kt) y firestore.rules exige el mismo valor. null = grupo viejo sin migrar
    // (scripts/backfill-active-until). [R-48]
    val activeUntil: Timestamp? = null,
    @get:PropertyName("isLocked") @set:PropertyName("isLocked")
    var isLocked: Boolean = false, // Si está bloqueado no pueden unirse más personas [M-01, SD-02]
    // isLocked que tenía el grupo antes del sorteo; al disolver se restaura y se borra.
    // null = sin sorteo, o sorteo de una versión vieja (al disolver no cambia isLocked). [R-12]
    val lockedBeforeDraw: Boolean? = null,
    val locationName: String = "", // Nombre del lugar (ej: "Casa de Juan")
    val locationLatitude: Double? = null, // Latitud para el mapa
    val locationLongitude: Double? = null, // Longitud para el mapa
    val locationAddress: String = "", // Dirección exacta del lugar
    val locationPlaceName: String = "", // URL de la imagen del lugar

)

enum class GroupStatus {
    PENDING,      // Esperando más miembros
    READY,        // Listo para sortear (min 3 miembros)
    ASSIGNED,     // Ya se hizo el sorteo
    REVEALED,     // Se revelaron los angelitos
    COMPLETED     // Evento finalizado
}
