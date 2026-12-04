package com.jbncode.angelitord.models

import androidx.annotation.Keep
import com.jbncode.angelitord.utils.MAX_GROUP_MEMBERS

/**
 * Documento invite_codes/{código}: lo único que ve quien todavía no es miembro. [E-02, E-06]
 * Lo escribe la app del admin al abrir el grupo, así que puede ir un poco atrasado
 * (por ejemplo, la cantidad de miembros si alguien entró y el admin no ha abierto el grupo).
 */
@Keep
data class InvitePreview(
    val groupId: String = "",
    val groupName: String = "",
    val adminName: String = "",
    val memberCount: Int = 0,
    val eventDate: Long? = null,
    /** Sin sorteo, sin bloqueo y con cupo. No empieza con "is" para evitar el problema de nombres de Firestore. */
    val acceptingMembers: Boolean = true
) {
    companion object {
        fun from(group: AngelitoGroup) = InvitePreview(
            groupId = group.groupId,
            groupName = group.groupName,
            adminName = group.memberNames[group.adminId].orEmpty(),
            memberCount = group.members.size,
            eventDate = group.eventDate,
            acceptingMembers = !group.isLocked && group.members.size < MAX_GROUP_MEMBERS &&
                    (group.status == GroupStatus.PENDING || group.status == GroupStatus.READY)
        )
    }
}
