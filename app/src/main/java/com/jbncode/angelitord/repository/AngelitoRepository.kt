package com.jbncode.angelitord.repository

import android.content.Context
import androidx.annotation.StringRes
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.GroupStatus
import com.jbncode.angelitord.models.InvitePreview
import com.jbncode.angelitord.models.JoinRequest
import com.jbncode.angelitord.models.JoinRequestStatus
import com.jbncode.angelitord.utils.InviteCodes
import com.jbncode.angelitord.models.User
import com.jbncode.angelitord.utils.AngelitoAssigner
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.ADMIN_INACTIVE_DAYS
import com.jbncode.angelitord.utils.MAX_GROUP_MEMBERS
import com.jbncode.angelitord.utils.MAX_GROUP_NAME
import com.jbncode.angelitord.utils.MAX_BLOCKED
import com.jbncode.angelitord.utils.MAX_DESCRIPTION
import com.jbncode.angelitord.utils.MAX_LOCATION_TEXT
import com.jbncode.angelitord.utils.GROUP_LIMIT
import com.jbncode.angelitord.utils.GROUP_LIMIT_WINDOW_DAYS
import com.jbncode.angelitord.utils.NAME_CHANGE_SECONDS
import com.jbncode.angelitord.utils.nextGroupCount
import com.jbncode.angelitord.utils.EVENT_TIME_MAX
import com.jbncode.angelitord.utils.groupDetailsError
import com.jbncode.angelitord.utils.DEFAULT_CURRENCY
import com.jbncode.angelitord.utils.isEventOver
import com.jbncode.angelitord.utils.isRevealTime
import com.jbncode.angelitord.utils.offsetMinutes
import com.jbncode.angelitord.utils.utcOffsetMinutesOn
import com.jbncode.angelitord.utils.zoneOrDefault
import com.jbncode.angelitord.utils.zone
import java.time.ZoneId
import com.jbncode.angelitord.utils.DrawResult
import com.jbncode.angelitord.utils.MIN_GROUP_MEMBERS
import com.jbncode.angelitord.utils.MAX_EXCLUSIONS
import com.jbncode.angelitord.utils.activeExclusions
import com.jbncode.angelitord.utils.exclusionKey
import com.jbncode.angelitord.utils.participants
import com.jbncode.angelitord.utils.formatEventDate
import com.jbncode.angelitord.utils.adminCandidates
import com.jbncode.angelitord.utils.daysInactive
import com.jbncode.angelitord.utils.isCompleted
import com.jbncode.angelitord.utils.MAX_REPAIR_STEPS
import com.jbncode.angelitord.utils.RepairResult
import com.jbncode.angelitord.utils.anonymizedMembers
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.jbncode.angelitord.utils.AdClock
import com.jbncode.angelitord.utils.activeUntilTimestamp
import com.jbncode.angelitord.utils.isDrawn
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.toObject
import com.google.firebase.messaging.FirebaseMessaging
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/** Resultado de disolver el sorteo: cuántos "Usuario eliminado" se quitaron y si el grupo sigue bloqueado. */
data class DissolveDrawResult(
    val removedAnonymized: Int,
    val stillLocked: Boolean
)

/** Qué pasó cuando el admin tocó "Salir". [M-07 a M-09] */
enum class AdminLeaveResult {
    LEFT,

    /** Ya hay sorteo: sigue participando, solo dejó la administración. */
    STAYED_IN_DRAW,

    /** No quedaba nadie más. */
    GROUP_DELETED
}

/** Igual en firestore.rules. */
const val MAX_USER_NAME = 50

/**
 * Mi angelito. [A-01]
 * @param isFirstView es la primera vez que lo abro en este sorteo (para la animación [A-04]).
 */
data class MyAssignment(val receiver: User?, val isFirstView: Boolean)

/**
 * Cuántas solicitudes se aceptan en una sola transacción. [R-27]
 * Igual que el máximo de isAcceptingRequest en firestore.rules (límite de lecturas de las reglas).
 */
const val ACCEPT_BATCH_SIZE = 8

/**
 * Resultado de aceptar un grupo de solicitudes. [R-27]
 * @param skipped uid -> motivo, de las que no se pudieron aceptar (ya no pendiente, grupo lleno).
 */
data class AcceptBatchResult(val accepted: List<String>, val skipped: Map<String, String>)

/** Cuántos grupos activos se escuchan como máximo (lista y revisión periódica). [R-48] */
const val ACTIVE_GROUPS_LIMIT = 50L

/** Grupos archivados por página ("Ver más"). [R-48] */
const val ARCHIVED_PAGE_SIZE = 10L

/** Una página de archivados; [last] sirve para pedir la siguiente. [R-48] */
data class ArchivedPage(
    val groups: List<AngelitoGroup>,
    val last: DocumentSnapshot?,
    val hasMore: Boolean
)

private fun timestampOf(millis: Long): Timestamp =
    Timestamp(Math.floorDiv(millis, 1000L), (Math.floorMod(millis, 1000L) * 1_000_000).toInt())

class AngelitoRepository @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val preferencesManager: PreferencesManager,
    private val auth: FirebaseAuth,
    @param:ApplicationContext private val context: Context
) {
    /** Mensajes de error en strings.xml [UI-07] */
    private fun str(@StringRes id: Int, vararg args: Any): String = context.getString(id, *args)

    private val groupsCollection = firestore.collection("angelito_groups")
    private val usersCollection = firestore.collection("users")
    private val userSettingsCollection = firestore.collection("user_settings")
    private val inviteCodesCollection = firestore.collection("invite_codes")

    // ====================================================================
    // Códigos de invitación [E-02, E-06, E-14]
    // invite_codes/{código} = vista previa (lo único que ve quien no es miembro).
    // ====================================================================

    /**
     * Crear el código del grupo (migración de grupos viejos al abrirlos el admin) o
     * generar uno nuevo (E-14: el anterior deja de funcionar). Todo en una transacción.
     *
     * @param rotate false: si ya tiene código, lo devuelve sin cambiar nada.
     */
    suspend fun createOrRotateInviteCode(
        groupId: String,
        adminId: String,
        rotate: Boolean
    ): Result<String> = try {
        val groupRef = groupsCollection.document(groupId)
        val code = firestore.runTransaction { transaction ->
            val group = transaction.get(groupRef).toObject<AngelitoGroup>()?.copy(groupId = groupId)
                ?: throw Exception(str(R.string.repo_group_not_found))
            if (group.adminId != adminId) {
                throw Exception(str(R.string.repo_only_admin_code))
            }
            if (!rotate && group.inviteCode.isNotBlank()) return@runTransaction group.inviteCode

            // Código que no exista todavía (31^6 ≈ 887 millones: casi nunca choca)
            var newCode: String? = null
            repeat(5) {
                if (newCode == null) {
                    val candidate = InviteCodes.generate()
                    if (!transaction.get(inviteCodesCollection.document(candidate)).exists()) {
                        newCode = candidate
                    }
                }
            }
            val code = newCode ?: throw Exception(str(R.string.repo_code_failed))

            transaction.set(inviteCodesCollection.document(code), InvitePreview.from(group))
            transaction.update(groupRef, "inviteCode", code)
            if (group.inviteCode.isNotBlank()) {
                transaction.delete(inviteCodesCollection.document(group.inviteCode))
            }
            code
        }.await()
        Result.success(code)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Actualizar la vista previa (solo el admin, cuando cambió algo). 1 escritura. */
    suspend fun updateInvitePreview(code: String, preview: InvitePreview): Result<Unit> = try {
        inviteCodesCollection.document(code).set(preview).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Vista previa del grupo a partir del código (1 lectura). null si el código no existe. */
    suspend fun getInvitePreview(code: String): Result<InvitePreview?> = try {
        val preview = inviteCodesCollection.document(code).get().await().toObject<InvitePreview>()
        Result.success(preview)
    } catch (e: Exception) {
        Result.failure(e)
    }

    // ====================================================================
    // Solicitudes de entrada [E-07 a E-12]
    // join_requests/{uid} = la solicitud. group.pendingRequests = uid que esperan
    // respuesta. Los dos cambian siempre juntos (lo exigen las reglas).
    // ====================================================================

    private fun joinRequestsCollection(groupId: String) =
        groupsCollection.document(groupId).collection("join_requests")

    /**
     * Solicitar entrar a un grupo con su código. [E-07]
     * Quien solicita no puede leer el grupo: las reglas revisan que esté abierto, que el
     * código sea el actual y que la persona no esté bloqueada. [E-10, E-11]
     */
    suspend fun requestToJoin(code: String, groupId: String, userId: String): Result<Unit> = try {
        val requestRef = joinRequestsCollection(groupId).document(userId)
        val existing = requestRef.get(Source.SERVER).await().toObject<JoinRequest>()

        // Ya está esperando (por ejemplo, la mandó desde otro teléfono): no repetirla
        if (existing?.status != JoinRequestStatus.PENDING) {
            val name = ownDisplayName(userId).take(50)
            val batch = firestore.batch()
            batch.set(
                requestRef,
                mapOf(
                    "name" to name,
                    "code" to code,
                    "status" to JoinRequestStatus.PENDING.name,
                    "requestedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                groupsCollection.document(groupId),
                "pendingRequests", FieldValue.arrayUnion(userId)
            )
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: FirebaseFirestoreException) {
        Result.failure(
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                Exception(str(R.string.repo_request_denied))
            } else e
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Cancelar mi solicitud, o quitar una que ya fue rechazada o cancelada. [E-08] */
    suspend fun cancelJoinRequest(groupId: String, userId: String): Result<Unit> = try {
        val requestRef = joinRequestsCollection(groupId).document(userId)
        try {
            val batch = firestore.batch()
            batch.delete(requestRef)
            batch.update(
                groupsCollection.document(groupId),
                "pendingRequests", FieldValue.arrayRemove(userId)
            )
            batch.commit().await()
        } catch (_: FirebaseFirestoreException) {
            // Ya no está entre las pendientes (rechazada) o el grupo no existe: solo
            // borrar el documento. Si seguía pendiente, las reglas rechazan esto también.
            requestRef.delete().await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Mi solicitud en vivo; null si ya no existe (aceptada o cancelada). 1 lectura. [E-08] */
    fun observeMyJoinRequest(groupId: String, userId: String): Flow<JoinRequest?> = callbackFlow {
        val registration = joinRequestsCollection(groupId).document(userId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // Sin conexión, "no existe" en la caché no significa que se haya borrado
                if (snapshot != null && (snapshot.exists() || !snapshot.metadata.isFromCache)) {
                    trySend(snapshot.toObject<JoinRequest>())
                }
            }
        awaitClose { registration.remove() }
    }

    /** Estado de mi solicitud, leído del servidor (revisión periódica). 1 lectura. [N-05] */
    suspend fun getMyJoinRequest(groupId: String, userId: String): Result<JoinRequest?> = try {
        Result.success(
            joinRequestsCollection(groupId).document(userId)
                .get(Source.SERVER).await().toObject<JoinRequest>()
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Solicitudes pendientes de un grupo, en vivo (solo el admin). 1 lectura por solicitud. [E-09] */
    fun observeJoinRequests(groupId: String): Flow<List<JoinRequest>> = callbackFlow {
        val registration = joinRequestsCollection(groupId)
            .whereEqualTo("status", JoinRequestStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(
                        snapshot.documents
                            .mapNotNull { it.toObject<JoinRequest>() }
                            .sortedBy { it.requestedAt }
                    )
                }
            }
        awaitClose { registration.remove() }
    }

    /**
     * Aceptar solicitudes: la única forma de entrar a un grupo. [E-07, E-11]
     * Hasta [ACCEPT_BATCH_SIZE] en una sola transacción: el grupo se lee
     * una vez, no una por persona. Los nombres vienen de la lista que el admin ya tiene en vivo
     * (0 lecturas extra); pendingRequests del grupo dice cuáles siguen pendientes, porque las
     * reglas lo cambian siempre junto con join_requests. [E-09, R-27]
     *
     * Las que ya no están pendientes, o no caben, se saltan y van en [AcceptBatchResult.skipped].
     * Si el grupo no acepta a nadie (sorteado, bloqueado, no soy admin) devuelve el error.
     */
    suspend fun acceptJoinRequests(
        groupId: String,
        requests: List<JoinRequest>,
        adminId: String
    ): Result<AcceptBatchResult> = try {
        require(requests.size <= ACCEPT_BATCH_SIZE)
        val groupRef = groupsCollection.document(groupId)

        val result = firestore.runTransaction { transaction ->
            val group = transaction.get(groupRef).toObject<AngelitoGroup>()
                ?: throw Exception(str(R.string.repo_group_not_found))

            if (group.adminId != adminId) {
                throw Exception(str(R.string.repo_only_admin_accept))
            }
            if (group.status != GroupStatus.PENDING && group.status != GroupStatus.READY) {
                throw Exception(str(R.string.repo_already_drawn))
            }
            if (group.isLocked) {
                throw Exception(str(R.string.repo_group_locked))
            }

            val accepted = mutableListOf<JoinRequest>()
            val skipped = linkedMapOf<String, String>()
            requests.distinctBy { it.userId }.forEach { request ->
                when {
                    request.userId !in group.pendingRequests || request.userId in group.members ->
                        skipped[request.userId] = str(R.string.repo_request_not_pending)
                    group.members.size + accepted.size >= MAX_GROUP_MEMBERS ->
                        skipped[request.userId] = str(R.string.repo_group_full, MAX_GROUP_MEMBERS)
                    else -> accepted += request
                }
            }
            if (accepted.isEmpty()) return@runTransaction AcceptBatchResult(emptyList(), skipped)

            val acceptedIds = accepted.map { it.userId }
            val updatedMembers = group.members + acceptedIds
            val updates = mutableMapOf<String, Any>(
                "members" to updatedMembers,
                "status" to if (updatedMembers.size >= 3) GroupStatus.READY else GroupStatus.PENDING,
                "pendingRequests" to group.pendingRequests - acceptedIds.toSet()
            )
            accepted.forEach { updates[memberNameField(it.userId)] = it.name }
            transaction.update(groupRef, updates)
            acceptedIds.forEach { transaction.delete(joinRequestsCollection(groupId).document(it)) }
            AcceptBatchResult(acceptedIds, skipped)
        }.await()
        Result.success(result)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Rechazar una solicitud. La persona ve el rechazo y puede volver a solicitar,
     * salvo que se bloquee. [E-09, E-10]
     */
    suspend fun rejectJoinRequest(groupId: String, request: JoinRequest, block: Boolean): Result<Unit> = try {
        val updates = mutableMapOf<String, Any>(
            "pendingRequests" to FieldValue.arrayRemove(request.userId)
        )
        if (block) updates[blockedField(request.userId)] = request.name

        val batch = firestore.batch()
        batch.update(
            joinRequestsCollection(groupId).document(request.userId),
            "status", JoinRequestStatus.REJECTED.name
        )
        batch.update(groupsCollection.document(groupId), updates)
        batch.commit().await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Quitar a alguien de la lista de bloqueados: puede volver a solicitar entrada. [E-10] */
    suspend fun unblockUser(groupId: String, userId: String): Result<Unit> = try {
        groupsCollection.document(groupId)
            .update(blockedField(userId), FieldValue.delete())
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun blockedField(userId: String) = "blocked.$userId"

    /** Clave de memberNames en las actualizaciones ("memberNames.<uid>"). [P-01] */
    private fun memberNameField(userId: String) = "memberNames.$userId"

    private fun wishlistField(userId: String) = "wishlists.$userId"

    /** Guardar mi lista de deseos en un grupo; vacía la borra. 1 escritura. [A-02] */
    suspend fun saveWishlist(groupId: String, userId: String, text: String): Result<Unit> = try {
        groupsCollection.document(groupId)
            .update(wishlistField(userId), text.trim().ifEmpty { FieldValue.delete() })
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Nombre del usuario actual para memberNames. [P-01]
     * Usa el displayName de Firebase Auth (0 lecturas). Si no lo tiene (cuentas viejas),
     * lee users/{uid} una vez y lo guarda en Auth para no volver a leerlo.
     */
    private suspend fun ownDisplayName(userId: String): String {
        auth.currentUser
            ?.takeIf { it.uid == userId }
            ?.displayName
            ?.takeIf { it.isNotBlank() }
            ?.let { return it.take(MAX_USER_NAME) }

        val name = usersCollection.document(userId).get().await().getString("name").orEmpty()
        if (name.isNotBlank()) setAuthDisplayName(name)
        // "" está reservado para usuarios eliminados [C-07]
        return name.ifBlank { "Participante" }.take(MAX_USER_NAME)
    }

    /** Guarda el nombre también en Firebase Auth (sin lecturas de Firestore). */
    suspend fun setAuthDisplayName(name: String) {
        runCatching {
            auth.currentUser
                ?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name).build())
                ?.await()
        }
    }

    // ---- Escuchas en vivo [G-09, P-02] ----
    // Se quitan solas cuando nadie las escucha (el ViewModel usa WhileSubscribed y la
    // pantalla collectAsStateWithLifecycle): solo leen mientras la pantalla está visible.

    /**
     * Consulta de los grupos ACTIVOS [R-48]: soy miembro y activeUntil > [now], del que vence
     * antes al que vence después, máximo [ACTIVE_GROUPS_LIMIT]. Índice en firestore.indexes.json.
     */
    private fun activeGroupsQuery(userId: String, now: Long) = groupsCollection
        .whereArrayContains("members", userId)
        .whereGreaterThan("activeUntil", timestampOf(now))
        .orderBy("activeUntil", Query.Direction.ASCENDING)
        .limit(ACTIVE_GROUPS_LIMIT)

    /**
     * Grupos ACTIVOS del usuario en vivo [R-48]. 1 lectura por grupo al empezar y 1 por cada
     * cambio. Los archivados no se escuchan: se piden aparte con [getArchivedGroups].
     * [now] queda fijo mientras dura la escucha: un grupo que vence en ese tiempo sigue
     * llegando y la pantalla lo pasa a Archivados (isArchived) sin otra consulta.
     */
    fun observeUserGroups(userId: String, now: Long = AdClock.now().wall): Flow<List<AngelitoGroup>> = callbackFlow {
        val registration = activeGroupsQuery(userId, now)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    trySend(snapshot.documents.mapNotNull { it.toObject<AngelitoGroup>() })
                }
            }
        awaitClose { registration.remove() }
    }

    /** Un grupo en vivo; emite null si el grupo ya no existe. 1 lectura al empezar y 1 por cambio. */
    fun observeGroup(groupId: String): Flow<AngelitoGroup?> = callbackFlow {
        val registration = groupsCollection.document(groupId)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                // Sin conexión, "no existe" en la caché no significa que se haya eliminado
                if (snapshot != null && (snapshot.exists() || !snapshot.metadata.isFromCache)) {
                    trySend(snapshot.toObject<AngelitoGroup>()?.copy(groupId = snapshot.id))
                }
            }
        awaitClose { registration.remove() }
    }.distinctUntilChanged()

    /**
     * Completar memberNames en grupos viejos (migración al abrir el grupo). [P-01]
     * Las reglas solo dejan: al admin, agregar entradas que faltan; a los demás, la suya.
     */
    suspend fun fillMemberNames(groupId: String, names: Map<String, String>): Result<Unit> = try {
        if (names.isNotEmpty()) {
            groupsCollection.document(groupId)
                .update(names.mapKeys { (userId, _) -> memberNameField(userId) })
                .await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }


    /**
     * Crear un nuevo grupo de angelito
     */
    suspend fun createGroup(
        groupName: String,
        adminId: String,
        budget: Double? = null,
        eventDate: Long? = null,
        eventTime: Int? = null,
        description: String = "",
        locationName: String = "", // Nombre del lugar (ej: "Casa de Juan")
        locationLatitude: Double? = null, // Latitud para el mapa
        locationLongitude: Double? = null, // Longitud para el mapa
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
        currency: String = DEFAULT_CURRENCY, // [R-32]
        timeZone: String = ZoneId.systemDefault().id, // [R-33]
    ): Result<String> = try {
        // Zona del evento y su diferencia con UTC en esa fecha (con horario de verano) [R-33]
        val zone = zoneOrDefault(timeZone)
        val offset = utcOffsetMinutesOn(eventDate, zone)
        groupDetailsError(groupName, budget, eventDate, currency = currency, offsetMinutes = offset)?.let {
            throw Exception(str(it, MAX_GROUP_NAME)) // [G-03]
        }
        val group = AngelitoGroup(
            groupName = groupName.trim(),
            adminId = adminId,
            members = listOf(adminId),
            memberNames = mapOf(adminId to ownDisplayName(adminId)), // [P-01]
            status = GroupStatus.PENDING,
            budget = budget,
            currency = currency,
            eventDate = eventDate,
            eventTime = eventTime?.takeIf { it in 0..EVENT_TIME_MAX },
            timeZone = zone.id,
            utcOffsetMinutes = offset,
            // Tamaños máximos, iguales en firestore.rules [R-42]
            description = description.take(MAX_DESCRIPTION),
            isLocked = false,
            locationName = locationName.take(MAX_LOCATION_TEXT),
            locationLatitude = locationLatitude,
            locationLongitude = locationLongitude,
            locationAddress = locationAddress.take(MAX_LOCATION_TEXT),
            locationPlaceName = locationPlaceName.take(MAX_LOCATION_TEXT)
        ).let { it.copy(activeUntil = activeUntilTimestamp(it, AdClock.now().wall)) } // [R-48]

        // Máximo 20 grupos creados cada 30 días, contados en users/{uid} en la misma
        // transacción (las reglas lo exigen). 1 lectura. [R-42]
        val groupRef = groupsCollection.document()
        val userRef = usersCollection.document(adminId)
        firestore.runTransaction { transaction ->
            val user = transaction.get(userRef)
            val next = nextGroupCount(
                count = user.getLong("groupsCreated") ?: 0L,
                windowStart = user.getTimestamp("groupsWindowStart")?.toDate()?.time,
                now = System.currentTimeMillis()
            ) ?: throw Exception(str(R.string.repo_group_limit, GROUP_LIMIT, GROUP_LIMIT_WINDOW_DAYS))
            val (count, newWindow) = next
            val counter = mutableMapOf<String, Any>("groupsCreated" to count)
            if (newWindow) counter["groupsWindowStart"] = FieldValue.serverTimestamp()
            transaction.set(groupRef, group)
            transaction.set(userRef, counter, SetOptions.merge())
        }.await()
        Result.success(groupRef.id)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Remover miembro del grupo (admin o el mismo usuario).
     * Si lo expulsa el admin, pasa a la lista de bloqueados. [E-10]
     * En una transacción, para no pisar a alguien aceptado al mismo tiempo.
     */
    suspend fun removeMemberFromGroup(groupId: String, userId: String, requesterId: String): Result<Unit> {
        return try {
            val groupRef = groupsCollection.document(groupId)

            firestore.runTransaction { transaction ->
                val group = transaction.get(groupRef).toObject<AngelitoGroup>()
                    ?: throw Exception(str(R.string.repo_group_not_found))

                // Verificar permisos: admin o el mismo usuario
                if (requesterId != group.adminId && requesterId != userId) {
                    throw Exception(str(R.string.repo_no_permission_remove))
                }

                // No permitir que el admin se salga
                if (userId == group.adminId) {
                    throw Exception(str(R.string.repo_admin_must_transfer))
                }

                if (!group.members.contains(userId)) {
                    throw Exception(str(R.string.repo_user_not_in_group))
                }

                // Con el sorteo hecho solo se sale por cuenta propia y si ya terminó [M-05, M-11, M-12]
                val isDrawn = group.status != GroupStatus.PENDING && group.status != GroupStatus.READY
                if (isDrawn && !(requesterId == userId && group.isCompleted())) {
                    throw Exception(str(R.string.repo_cannot_leave_drawn))
                }

                val updatedMembers = group.members - userId
                val updates = mutableMapOf<String, Any>(
                    "members" to updatedMembers,
                    // Sin sorteo, si quedan menos de 3 miembros, vuelve a PENDING
                    "status" to if (isDrawn || updatedMembers.size >= 3) group.status else GroupStatus.PENDING,
                    memberNameField(userId) to FieldValue.delete(), // [P-01]
                    wishlistField(userId) to FieldValue.delete()
                )
                if (isDrawn) transaction.delete(assignmentsCollection(groupId).document(userId))
                // Con la lista de bloqueados llena (100) se expulsa sin bloquear [R-42]
                if (requesterId != userId && group.blocked.size < MAX_BLOCKED) {
                    updates[blockedField(userId)] = group.memberNames[userId].orEmpty()
                }
                transaction.update(groupRef, updates)
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Pasar la administración a otro miembro. El admin anterior queda como miembro. [M-06] */
    suspend fun transferAdmin(groupId: String, adminId: String, newAdminId: String): Result<Unit> = try {
        val groupRef = groupsCollection.document(groupId)
        firestore.runTransaction { transaction ->
            val group = getGroupAsAdmin(transaction, groupId, adminId)
            if (newAdminId !in group.adminCandidates()) {
                throw Exception(str(R.string.repo_person_not_in_group))
            }
            // Antes del sorteo, "solo organizo" era decisión del admin anterior: vuelve a
            // participar. Después del sorteo se deja: dice quién no tiene angelito. [S-10]
            val resetOrganizer = group.organizerOnlyUid == adminId &&
                (group.status == GroupStatus.PENDING || group.status == GroupStatus.READY)
            if (resetOrganizer) {
                transaction.update(groupRef, mapOf("adminId" to newAdminId, "organizerOnlyUid" to ""))
            } else {
                transaction.update(groupRef, "adminId", newAdminId)
            }
        }.await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Reclamar la administración de un grupo cuyo admin no abre la app. [M-10]
     * 1 lectura (la última actividad del admin), solo al tocar el botón.
     */
    suspend fun claimAdmin(group: AngelitoGroup, userId: String): Result<Unit> = try {
        val lastActive = usersCollection.document(group.adminId)
            .get(Source.SERVER).await()
            .getTimestamp("lastActiveAt")
        val days = daysInactive(lastActive?.toDate()?.time)
        if (days < ADMIN_INACTIVE_DAYS) {
            throw Exception(str(R.string.repo_claim_too_soon, ADMIN_INACTIVE_DAYS, days))
        }
        groupsCollection.document(group.groupId).update("adminId", userId).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Ocultar (o volver a mostrar) un grupo completado en mi lista. Solo lo ve este usuario. [M-13] */
    suspend fun setGroupHidden(userId: String, groupId: String, hidden: Boolean): Result<Unit> = try {
        usersCollection.document(userId).update(
            "hiddenGroups",
            if (hidden) FieldValue.arrayUnion(groupId) else FieldValue.arrayRemove(groupId)
        ).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * El admin sale del grupo y deja a otra persona a cargo. [M-07, M-08, M-09]
     * Si el grupo ya está completado, sale del todo aunque haya sorteo. [M-11]
     *
     * @param newAdminId a quién se la pasa; null (o si ya no está) = el miembro más antiguo.
     */
    suspend fun leaveAsAdmin(
        groupId: String,
        adminId: String,
        newAdminId: String?
    ): Result<AdminLeaveResult> = try {
        val groupRef = groupsCollection.document(groupId)
        val result = firestore.runTransaction { transaction ->
            val group = getGroupAsAdmin(transaction, groupId, adminId)
            val isDrawn = group.status != GroupStatus.PENDING && group.status != GroupStatus.READY
            val candidates = group.adminCandidates()
            val nextAdmin = newAdminId?.takeIf { it in candidates } ?: candidates.firstOrNull()

            if (nextAdmin == null) {
                deleteGroupWithRelated(transaction, group)
                AdminLeaveResult.GROUP_DELETED
            } else if (isDrawn && !group.isCompleted()) {
                transaction.update(groupRef, "adminId", nextAdmin)
                AdminLeaveResult.STAYED_IN_DRAW
            } else {
                val remaining = group.members - adminId
                if (isDrawn) transaction.delete(assignmentsCollection(groupId).document(adminId))
                transaction.update(
                    groupRef,
                    mapOf(
                        "adminId" to nextAdmin,
                        "members" to remaining,
                        "status" to if (isDrawn || remaining.size >= 3) group.status else GroupStatus.PENDING,
                        memberNameField(adminId) to FieldValue.delete(),
                        wishlistField(adminId) to FieldValue.delete()
                    )
                )
                AdminLeaveResult.LEFT
            }
        }.await()
        Result.success(result)
    } catch (e: Exception) {
        Result.failure(e)
    }

    private fun getGroupAsAdmin(transaction: Transaction, groupId: String, adminId: String): AngelitoGroup {
        val group = transaction.get(groupsCollection.document(groupId)).toObject<AngelitoGroup>()
            ?: throw Exception(str(R.string.repo_group_not_found))
        if (group.adminId != adminId) {
            throw Exception(str(R.string.repo_not_admin_anymore))
        }
        return group
    }

    /**
     * Borrar un grupo con todo lo suyo: asignaciones [S-03], código [E-02] y solicitudes [E-12].
     * No hace falta leerlas: los IDs están en el documento del grupo.
     */
    private fun deleteGroupWithRelated(transaction: Transaction, group: AngelitoGroup) {
        if (group.status != GroupStatus.PENDING && group.status != GroupStatus.READY) {
            group.members.forEach {
                transaction.delete(assignmentsCollection(group.groupId).document(it))
            }
            // reassign/{X} de quienes eliminaron su cuenta (sin leerlos) [R-21]
            group.anonymizedMembers().forEach {
                transaction.delete(reassignCollection(group.groupId).document(it))
            }
        }
        if (group.inviteCode.isNotBlank()) {
            transaction.delete(inviteCodesCollection.document(group.inviteCode))
        }
        group.pendingRequests.forEach {
            transaction.delete(joinRequestsCollection(group.groupId).document(it))
        }
        transaction.delete(groupsCollection.document(group.groupId))
    }

    /**
     * Bloquear/Desbloquear grupo (solo admin).
     * Al bloquear se cancelan las solicitudes pendientes. [E-12]
     */
    suspend fun toggleGroupLock(groupId: String, adminId: String): Result<Boolean> {
        return try {
            val groupRef = groupsCollection.document(groupId)

            val newLockedState = firestore.runTransaction { transaction ->
                val group = transaction.get(groupRef).toObject<AngelitoGroup>()
                    ?: throw Exception(str(R.string.repo_group_not_found))

                if (group.adminId != adminId) {
                    throw Exception(str(R.string.repo_only_admin_lock))
                }

                val locked = !group.isLocked
                val updates = mutableMapOf<String, Any>("isLocked" to locked)
                if (locked) {
                    updates["pendingRequests"] = emptyList<String>()
                    group.pendingRequests.forEach {
                        transaction.delete(joinRequestsCollection(groupId).document(it))
                    }
                }
                transaction.update(groupRef, updates)
                locked
            }.await()

            Result.success(newLockedState)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Subcolección con una asignación por persona: assignments/{giverId} = { receiverId } [S-03] */
    private fun assignmentsCollection(groupId: String) =
        groupsCollection.document(groupId).collection("assignments")

    /** reassign/{X}: a quién le regalaba X, que eliminó su cuenta con el sorteo hecho. [R-21] */
    private fun reassignCollection(groupId: String) =
        groupsCollection.document(groupId).collection("reassign")

    /**
     * Realizar el sorteo de angelitos.
     * - Cada asignación se guarda en assignments/{giverId}; las reglas solo dejan
     *   leer la propia. El mapa completo nunca se guarda en el grupo. [S-03]
     * - Al sortear, el grupo se bloquea automáticamente y se guarda drawnAt. [S-04, S-05]
     * - Se guarda lockedBeforeDraw (el bloqueo de antes) para restaurarlo al disolver. [R-12]
     * - Las solicitudes pendientes se cancelan. [E-12]
     * - Todo en una transacción: o se guarda el sorteo completo o nada.
     *
     * No devuelve las asignaciones: la app no debe mostrárselas al admin.
     */
    suspend fun performDraw(groupId: String): Result<Unit> {
        return try {
            val groupRef = groupsCollection.document(groupId)
            val assignmentsRef = assignmentsCollection(groupId)

            firestore.runTransaction { transaction ->
                val group = transaction.get(groupRef).toObject<AngelitoGroup>()
                    ?: throw Exception(str(R.string.repo_group_not_found))

                if (group.status != GroupStatus.READY) {
                    throw Exception(str(R.string.repo_not_ready))
                }

                // Sin contar a quien solo organiza [S-10]
                val participants = group.participants()
                if (participants.size < MIN_GROUP_MEMBERS) {
                    throw Exception(
                        str(if (group.organizerOnlyUid.isNotEmpty()) R.string.repo_min_participants else R.string.repo_min_members)
                    )
                }

                // Todos dan y reciben, nadie se toca a sí mismo ni a su exclusión [S-02, S-09]
                val exclusions = group.activeExclusions()
                val assignments = when (val result = AngelitoAssigner.assign(participants, exclusions)) {
                    is DrawResult.Success -> result.assignments
                    is DrawResult.Impossible -> throw Exception(
                        result.stuck?.let {
                            val name = group.memberNames[it].orEmpty().ifEmpty { str(R.string.member_deleted) }
                            str(R.string.repo_exclusions_stuck, name)
                        }
                            ?: str(R.string.repo_exclusions_impossible)
                    )
                }
                if (!AngelitoAssigner.validateAssignments(assignments, participants, exclusions)) {
                    throw Exception(str(R.string.repo_draw_failed))
                }

                assignments.forEach { (giverId, receiverId) ->
                    transaction.set(
                        assignmentsRef.document(giverId),
                        mapOf("receiverId" to receiverId)
                    )
                }

                group.pendingRequests.forEach {
                    transaction.delete(joinRequestsCollection(groupId).document(it))
                }

                // Hasta cuándo sale en Activos, ya sorteado (drawnAt = ahora) [R-48]
                val now = AdClock.now().wall
                val drawn = group.copy(status = GroupStatus.ASSIGNED, drawnAt = timestampOf(now))

                transaction.update(
                    groupRef,
                    mapOf(
                        "activeUntil" to activeUntilTimestamp(drawn, now),
                        "status" to GroupStatus.ASSIGNED,
                        "lockedBeforeDraw" to group.isLocked,
                        "isLocked" to true,
                        "pendingRequests" to emptyList<String>(),
                        "viewedBy" to emptyList<String>(),
                        "drawnAt" to FieldValue.serverTimestamp(),
                        // Borra el mapa de la versión anterior si el grupo lo tenía
                        "assignments" to FieldValue.delete()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Obtener a quién le regala el usuario (solo su propia asignación). [A-01]
     * Funciona con el sorteo hecho (ASSIGNED) y después de revelarlo (REVEALED).
     */
    suspend fun getMyAssignment(
        groupId: String,
        userId: String,
        knownGroup: AngelitoGroup? = null
    ): Result<MyAssignment> {
        return try {
            // El grupo que ya está escuchando la pantalla: sin volver a leerlo [P-02]
            val group = knownGroup?.takeIf { it.groupId == groupId }
                ?: groupsCollection.document(groupId).get().await().toObject<AngelitoGroup>()
                ?: return Result.failure(Exception(str(R.string.repo_group_not_found)))

            if (group.status != GroupStatus.ASSIGNED && group.status != GroupStatus.REVEALED) {
                return Result.failure(Exception(str(R.string.repo_not_assigned)))
            }

            val assignmentRef = assignmentsCollection(groupId).document(userId)
            val assignment = assignmentRef.get().await()
            val receiverId = assignment.getString("receiverId")
                ?: return Result.failure(Exception(str(R.string.repo_no_assignment)))

            // La primera vez que lo abre: viewedAt en su asignación [A-05] y su uid en el grupo,
            // para que el admin sepa cuántos lo vieron [S-07]. No se espera la respuesta: si
            // falla o no hay conexión, igual se muestra el angelito.
            val isFirstView = userId !in group.viewedBy
            if (isFirstView) {
                val batch = firestore.batch()
                if (!assignment.contains("viewedAt")) {
                    batch.update(assignmentRef, "viewedAt", FieldValue.serverTimestamp())
                }
                batch.update(groupsCollection.document(groupId), "viewedBy", FieldValue.arrayUnion(userId))
                batch.commit()
            }

            // El nombre sale de memberNames (sin leer users/); solo grupos viejos sin migrar lo leen [P-01]
            val receiver = group.memberNames[receiverId]
                ?.let { name -> User(userId = receiverId, name = name, isAnonymized = name.isEmpty()) }
                ?: usersCollection.document(receiverId).get().await().toObject<User>()?.copy(userId = receiverId)
            Result.success(MyAssignment(receiver, isFirstView))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * "Solo organizo": el admin no da ni recibe regalo. Solo antes del sorteo. [S-10]
     */
    suspend fun setOrganizerOnly(groupId: String, adminId: String, enabled: Boolean): Result<Unit> =
        updateDrawSettings(groupId, adminId) { groupRef ->
            groupRef.update("organizerOnlyUid", if (enabled) adminId else "")
        }

    /** Agregar o quitar una pareja que no puede tocarse. Solo antes del sorteo. [S-09] */
    suspend fun setExclusion(groupId: String, adminId: String, a: String, b: String, excluded: Boolean): Result<Unit> =
        updateDrawSettings(
            groupId, adminId,
            check = { group ->
                // El límite solo frena agregar; quitar siempre se puede. Igual en firestore.rules.
                if (excluded && group.exclusions.size >= MAX_EXCLUSIONS) {
                    throw Exception(str(R.string.repo_too_many_exclusions, MAX_EXCLUSIONS))
                }
            }
        ) { groupRef ->
            val key = exclusionKey(a, b)
            groupRef.update("exclusions", if (excluded) FieldValue.arrayUnion(key) else FieldValue.arrayRemove(key))
        }

    /** Las opciones del sorteo solo las cambia el admin y solo con el grupo abierto. */
    private suspend fun updateDrawSettings(
        groupId: String,
        adminId: String,
        check: (AngelitoGroup) -> Unit = {},
        write: (com.google.firebase.firestore.DocumentReference) -> com.google.android.gms.tasks.Task<Void>
    ): Result<Unit> = try {
        val groupRef = groupsCollection.document(groupId)
        val group = groupRef.get().await().toObject<AngelitoGroup>()
            ?: throw Exception(str(R.string.repo_group_not_found))
        if (group.adminId != adminId) throw Exception(str(R.string.repo_only_admin_edit))
        if (group.status != GroupStatus.PENDING && group.status != GroupStatus.READY) {
            throw Exception(str(R.string.repo_draw_settings_closed))
        }
        check(group)
        write(groupRef).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Revelar quién le regaló a quién. [V-02]
     * Solo el admin, con el sorteo hecho y desde el día del evento. Solo cambia el estado:
     * firestore.rules (revealOk) exige lo mismo con la hora del servidor.
     */
    suspend fun revealGroup(groupId: String, adminId: String): Result<Unit> = try {
        val groupRef = groupsCollection.document(groupId)
        val group = groupRef.get(Source.SERVER).await().toObject<AngelitoGroup>()
            ?: throw Exception(str(R.string.repo_group_not_found))
        val eventDate = group.eventDate
        when {
            group.adminId != adminId -> throw Exception(str(R.string.repo_only_admin_reveal))
            group.status == GroupStatus.REVEALED -> Unit // ya estaba: nada que hacer
            group.status != GroupStatus.ASSIGNED -> throw Exception(str(R.string.repo_no_draw_to_reveal))
            eventDate == null -> throw Exception(str(R.string.repo_reveal_needs_date))
            !group.isRevealTime() ->
                throw Exception(str(R.string.repo_reveal_too_soon, formatEventDate(eventDate)))
            else -> groupRef.update("status", GroupStatus.REVEALED.name).await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Reparar el ciclo si a quien le regalo eliminó su cuenta [R-21]: A le regalaba a X y X a R;
     * ahora A le regala a R. Lee mi asignación (1 lectura) y reassign/{X} (1 por cada persona
     * eliminada en la cadena); solo se llama si el grupo tiene "Usuario eliminado". Sin servidor:
     * firestore.rules solo deja hacerlo a A, con el receptor que dejó X.
     *
     * @return Changed si cambió mi angelito, Stuck si no se pudo (X no dejó reassign porque
     *   usaba una versión vieja, o el nuevo receptor sería yo o una pareja excluida).
     */
    suspend fun repairMyAssignment(group: AngelitoGroup, userId: String): Result<RepairResult> = try {
        val anonymized = group.anonymizedMembers()
        if (group.status != GroupStatus.ASSIGNED || anonymized.isEmpty() || userId !in group.participants()) {
            Result.success(RepairResult.Unchanged)
        } else {
            val mine = assignmentsCollection(group.groupId).document(userId)
            var receiver = mine.get(Source.SERVER).await().getString("receiverId")
            var result: RepairResult = RepairResult.Unchanged
            // Varias personas eliminadas seguidas en la cadena: una a la vez
            for (step in 0 until MAX_REPAIR_STEPS) {
                val deleted = receiver?.takeIf { it in anonymized } ?: break
                val next = reassignCollection(group.groupId).document(deleted)
                    .get(Source.SERVER).await().getString("receiverId")
                if (next == null || next == userId || exclusionKey(userId, next) in group.exclusions) {
                    result = RepairResult.Stuck
                    break
                }
                firestore.batch()
                    .update(mine, "receiverId", next)
                    .delete(reassignCollection(group.groupId).document(deleted))
                    .commit().await()
                receiver = next
                result = RepairResult.Changed
            }
            Result.success(result)
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Marcar como completado [R-11]: solo el admin, con el sorteo hecho y desde el día del
     * evento (como revelar). Pasa a Archivados y cada quien puede salir. Guarda si ya estaba
     * revelado para que la lista siga visible. firestore.rules (isMarkingCompleted) exige lo
     * mismo con la hora del servidor.
     */
    suspend fun markCompleted(groupId: String, adminId: String): Result<Unit> = try {
        val groupRef = groupsCollection.document(groupId)
        val group = groupRef.get(Source.SERVER).await().toObject<AngelitoGroup>()
            ?: throw Exception(str(R.string.repo_group_not_found))
        val eventDate = group.eventDate
        when {
            group.adminId != adminId -> throw Exception(str(R.string.repo_only_admin_complete))
            group.status == GroupStatus.COMPLETED -> Unit // ya estaba: nada que hacer
            group.status != GroupStatus.ASSIGNED && group.status != GroupStatus.REVEALED ->
                throw Exception(str(R.string.repo_no_draw_to_complete))
            eventDate == null -> throw Exception(str(R.string.repo_complete_needs_date))
            !group.isRevealTime() ->
                throw Exception(str(R.string.repo_complete_too_soon, formatEventDate(eventDate)))
            else -> groupRef.update(
                mapOf(
                    "status" to GroupStatus.COMPLETED.name,
                    "wasRevealed" to (group.status == GroupStatus.REVEALED),
                    "completedAt" to FieldValue.serverTimestamp(),
                    // Pasa a Archivados en ese momento [R-48]
                    "activeUntil" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * La lista completa, giverId -> receiverId, solo con el grupo revelado. [V-02]
     * 1 lectura por miembro: se pide solo cuando alguien toca "Ver la lista completa".
     */
    suspend fun getRevealedAssignments(groupId: String): Result<Map<String, String>> = try {
        val pairs = assignmentsCollection(groupId).get().await().documents
            .mapNotNull { doc -> doc.getString("receiverId")?.let { doc.id to it } }
            .toMap()
        Result.success(pairs)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Grupos ACTIVOS del usuario, una sola vez (la misma consulta de la lista en vivo) [R-48].
     * Cuesta 1 lectura por grupo devuelto (mínimo 1 si no hay ninguno), máximo 50.
     *
     * @param source SERVER para la revisión periódica (no usar la caché del teléfono).
     */
    suspend fun getUserGroups(
        userId: String,
        source: Source = Source.DEFAULT
    ): Result<List<AngelitoGroup>> = try {
        val groups = activeGroupsQuery(userId, AdClock.now().wall)
            .get(source)
            .await()
            .documents
            .mapNotNull { it.toObject<AngelitoGroup>() }

        Result.success(groups)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Una página de grupos ARCHIVADOS [R-48]: soy miembro y activeUntil <= [now], del más
     * reciente al más viejo, de [ARCHIVED_PAGE_SIZE] en [ARCHIVED_PAGE_SIZE]. Solo cuando la
     * persona abre la sección o toca "Ver más".
     *
     * Primero la caché del teléfono (0 lecturas); solo si no tiene la página completa se
     * pregunta al servidor (1 lectura por grupo).
     *
     * @param after el último documento de la página anterior (null = la primera).
     */
    suspend fun getArchivedGroups(
        userId: String,
        now: Long,
        after: DocumentSnapshot? = null
    ): Result<ArchivedPage> = try {
        var query = groupsCollection
            .whereArrayContains("members", userId)
            .whereLessThanOrEqualTo("activeUntil", timestampOf(now))
            .orderBy("activeUntil", Query.Direction.DESCENDING)
            .limit(ARCHIVED_PAGE_SIZE)
        if (after != null) query = query.startAfter(after)

        val cached = runCatching { query.get(Source.CACHE).await() }.getOrNull()
        val snapshot = if (cached != null && cached.size() >= ARCHIVED_PAGE_SIZE) cached
        else query.get(Source.SERVER).await()

        Result.success(
            ArchivedPage(
                groups = snapshot.documents.mapNotNull { doc ->
                    doc.toObject<AngelitoGroup>()?.copy(groupId = doc.id)
                },
                last = snapshot.documents.lastOrNull(),
                hasMore = snapshot.size() >= ARCHIVED_PAGE_SIZE
            )
        )
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Grupos ARCHIVADOS que ya están en la caché del teléfono, para el buscador de Mis grupos
     * [R-50]. Solo Source.CACHE: 0 lecturas, nunca pregunta al servidor. Puede no traerlos
     * todos; los demás se piden con la paginación de siempre ("Cargar más").
     */
    suspend fun getCachedArchivedGroups(userId: String, now: Long): Result<List<AngelitoGroup>> = try {
        val snapshot = groupsCollection
            .whereArrayContains("members", userId)
            .whereLessThanOrEqualTo("activeUntil", timestampOf(now))
            .orderBy("activeUntil", Query.Direction.DESCENDING)
            .get(Source.CACHE)
            .await()
        Result.success(snapshot.documents.mapNotNull { doc -> doc.toObject<AngelitoGroup>()?.copy(groupId = doc.id) })
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Pasar el grupo a Archivados ya [R-48]: cualquier miembro baja activeUntil a la hora del
     * servidor, solo si está completado o vencido sin sortear (las reglas lo revisan:
     * isArchivingGroup). Cambia para todos los miembros.
     */
    suspend fun archiveGroup(groupId: String): Result<Unit> = try {
        groupsCollection.document(groupId)
            .update("activeUntil", FieldValue.serverTimestamp())
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * ¿El grupo ya no existe? false si existe pero no soy miembro (me sacaron). 1 lectura. [G-07]
     */
    suspend fun isGroupDeleted(groupId: String): Result<Boolean> = try {
        Result.success(!groupsCollection.document(groupId).get(Source.SERVER).await().exists())
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) Result.success(false)
        else Result.failure(e)
    }

    /**
     * Obtener detalles de un grupo
     */
    suspend fun getGroupDetails(groupId: String): Result<AngelitoGroup> = try {
        val doc = groupsCollection.document(groupId).get().await()
        val group = doc.toObject<AngelitoGroup>()?.copy(groupId = doc.id)

        if (group != null) {
            Result.success(group.copy(groupId = doc.id))
        } else {
            Result.failure(Exception(str(R.string.repo_group_not_found)))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Obtener información de usuarios del grupo
     */
    /**
     * Leer usuarios uno por uno (1 lectura cada uno). Desde P-01 solo se usa para los
     * miembros que todavía no tienen nombre en memberNames (grupos viejos).
     */
    suspend fun getGroupMembers(memberIds: List<String>): Result<List<User>> = try {
        val users = memberIds.mapNotNull { userId ->
            usersCollection.document(userId).get().await().toObject<User>()?.copy(userId = userId)
        }
        Result.success(users)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Eliminar grupo (solo el admin puede)
     */
    suspend fun deleteGroup(groupId: String, userId: String): Result<Unit> {
        return try {
            firestore.runTransaction { transaction ->
                deleteGroupWithRelated(transaction, getGroupAsAdmin(transaction, groupId, userId))
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Disolver sorteo (reiniciar el grupo al estado READY o PENDING).
     *
     * - Borra las asignaciones en la misma operación. [S-03]
     * - Quita de members a los usuarios anonimizados ("Usuario eliminado"): solo seguían en el
     *   grupo para no romper el ciclo, y sin sorteo ya no hacen falta. [S-12]
     * - El grupo vuelve al bloqueo que tenía antes del sorteo (lockedBeforeDraw). En sorteos
     *   de versiones viejas, sin ese campo, el bloqueo no cambia. [R-12, reemplaza S-13]
     *
     * @param anonymizedMemberIds miembros con isAnonymized = true. Los pasa el ViewModel con los
     *   miembros que ya cargó, para no leer otra vez cada documento de users (cuidar lecturas).
     */
    suspend fun dissolveDraw(
        groupId: String,
        adminId: String,
        anonymizedMemberIds: Set<String> = emptySet()
    ): Result<DissolveDrawResult> {
        return try {
            val groupRef = groupsCollection.document(groupId)
            val group = groupRef.get().await().toObject<AngelitoGroup>() ?: return Result.failure(
                Exception(str(R.string.repo_group_not_found))
            )

            if (group.adminId != adminId) {
                return Result.failure(Exception(str(R.string.repo_only_admin_dissolve)))
            }

            if (group.status != GroupStatus.ASSIGNED && group.status != GroupStatus.REVEALED) {
                return Result.failure(Exception(str(R.string.repo_no_draw)))
            }

            // Ya se contó el secreto: no tiene sentido volver a sortear [V-02]
            if (group.status == GroupStatus.REVEALED) {
                return Result.failure(Exception(str(R.string.repo_dissolve_revealed)))
            }

            if (group.isEventOver()) {
                return Result.failure(Exception(str(R.string.repo_dissolve_after_event))) // [S-08]
            }

            // S-12: quitar a los anonimizados (nunca al admin)
            val toRemove = anonymizedMemberIds
                .filter { it in group.members && it != group.adminId }
                .toSet()
            val remainingMembers = group.members.filterNot { it in toRemove }

            // Calcular nuevo status con los miembros que quedan
            val newStatus = if (remainingMembers.size >= 3) GroupStatus.READY else GroupStatus.PENDING

            // R-12: el bloqueo de antes del sorteo
            val restoredLock = group.lockedBeforeDraw ?: group.isLocked

            // Borrar las asignaciones y regresar el estado en la misma operación. [S-03]
            // No hace falta leerlas: los IDs son los de members (no cambian después del sorteo).
            val batch = firestore.batch()
            group.members.forEach { memberId ->
                batch.delete(assignmentsCollection(groupId).document(memberId))
            }
            // reassign/{X} de quienes eliminaron su cuenta, sin leerlos [R-21]
            group.anonymizedMembers().forEach { batch.delete(reassignCollection(groupId).document(it)) }
            val reopened = group.copy(status = newStatus, drawnAt = null)
            val updates = mutableMapOf<String, Any?>(
                "members" to remainingMembers,
                "status" to newStatus,
                // Sin sorteo otra vez: fecha + 7 días, o sin fecha, ahora + 365 días [R-48]
                "activeUntil" to activeUntilTimestamp(reopened, AdClock.now().wall),
                "revealedAt" to null,
                "drawnAt" to null,
                "viewedBy" to emptyList<String>(),
                "isLocked" to restoredLock,
                "lockedBeforeDraw" to FieldValue.delete(),
                // Borra el mapa de la versión anterior si el grupo lo tenía
                "assignments" to FieldValue.delete()
            )
            // También sus nombres en memberNames [P-01]. Su lista se borró con la cuenta.
            toRemove.forEach { updates[memberNameField(it)] = FieldValue.delete() }
            batch.update(groupRef, updates)
            batch.commit().await()

            Result.success(
                DissolveDrawResult(
                    removedAnonymized = toRemove.size,
                    stillLocked = restoredLock
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Editar información del grupo
     */
    suspend fun updateGroup(
        groupId: String,
        adminId: String,
        groupName: String,
        budget: Double?,
        eventDate: Long?,
        eventTime: Int?,
        description: String,
        locationName: String,
        locationLatitude: Double?,
        locationLongitude: Double?,
        locationAddress: String = "", // Dirección exacta del lugar
        locationPlaceName: String = "", // URL de la imagen del lugar
        currency: String? = null, // null = no cambia [R-32]
        timeZone: String? = null, // null = no cambia [R-33]
    ): Result<Unit> {
        return try {
            val groupRef = groupsCollection.document(groupId)
            val group = groupRef.get().await().toObject<AngelitoGroup>() ?: return Result.failure(
                Exception(str(R.string.repo_group_not_found))
            )

            if (group.adminId != adminId) {
                return Result.failure(Exception(str(R.string.repo_only_admin_edit)))
            }
            // Zona del evento: la elegida, o la que ya tenía el grupo (los viejos, RD). La
            // diferencia con UTC se vuelve a calcular para la nueva fecha (horario de verano). [R-33]
            // Solo se escriben si cambia la fecha o la zona: así un grupo viejo cuyo evento ya
            // pasó se puede seguir editando (firestore.rules revisa la fecha si cambian).
            val zone = zoneOrDefault(timeZone ?: group.timeZone)
            val dateChanged = eventDate != null && eventDate != group.eventDate
            val zoneChanged = timeZone != null && timeZone != group.zone().id
            val offset = if (dateChanged || zoneChanged) {
                utcOffsetMinutesOn(eventDate ?: group.eventDate, zone)
            } else group.offsetMinutes()
            groupDetailsError(
                groupName, budget, eventDate, previous = group, currency = currency, offsetMinutes = offset
            )?.let {
                return Result.failure(Exception(str(it, MAX_GROUP_NAME))) // [G-03]
            }

            // Tamaños máximos, iguales en firestore.rules [R-42]
            val updates = mutableMapOf<String, Any?>(
                "groupName" to groupName,
                "description" to description.take(MAX_DESCRIPTION),
                "locationName" to locationName.take(MAX_LOCATION_TEXT)
            )

            // Solo actualizar si no son null o si se quiere limpiar
            if (budget != null) updates["budget"] = budget
            if (currency != null && currency != group.currency) updates["currency"] = currency
            if (eventDate != null) updates["eventDate"] = eventDate
            if (dateChanged || zoneChanged) {
                updates["timeZone"] = zone.id
                updates["utcOffsetMinutes"] = offset
            }
            // La hora se puede quitar: null la borra
            updates["eventTime"] = eventTime?.takeIf { it in 0..EVENT_TIME_MAX }
            if (locationLatitude != null) updates["locationLatitude"] = locationLatitude
            if (locationLongitude != null) updates["locationLongitude"] = locationLongitude
            if (locationAddress.isNotBlank()) updates["locationAddress"] = locationAddress.take(MAX_LOCATION_TEXT)
            if (locationPlaceName.isNotBlank()) updates["locationPlaceName"] = locationPlaceName.take(MAX_LOCATION_TEXT)

            // Hasta cuándo sale en Activos [R-48]: con la fecha nueva, o sin fecha y sin sortear
            // (cada edición del admin cuenta 365 días otra vez). Si no, queda igual: así editar el
            // nombre de un grupo que alguien ya archivó no lo vuelve a subir.
            val edited = group.copy(eventDate = eventDate ?: group.eventDate)
            if (group.status != GroupStatus.COMPLETED &&
                (dateChanged || (edited.eventDate == null && !edited.isDrawn()))
            ) {
                updates["activeUntil"] = activeUntilTimestamp(edited, AdClock.now().wall)
            }


            groupRef.update(updates).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Obtener información del usuario
     */
    suspend fun getUserInfo(userId: String): Result<User> = try {
        val user = usersCollection.document(userId).get().await().toObject<User>()
        if (user != null) {
            Result.success(user)
        } else {
            Result.failure(Exception(str(R.string.repo_user_not_found)))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Guardar la última actividad del usuario con la hora del servidor. [C-10]
     * Lo llama la app como máximo una vez al día (ver AuthViewModel.recordDailyActivity).
     */
    suspend fun saveLastActive(userId: String): Result<Unit> = try {
        usersCollection.document(userId)
            .set(mapOf("lastActiveAt" to FieldValue.serverTimestamp()), SetOptions.merge())
            .await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Correo y token de notificaciones: solo los lee su dueño. [SD-05] */
    private fun privateData(userId: String) =
        usersCollection.document(userId).collection("private").document("data")

    /**
     * Crear el perfil público si no existe (primera vez con Google). 1 lectura. [C-11]
     */
    suspend fun ensureUserDocument(userId: String, displayName: String?) {
        val userRef = usersCollection.document(userId)
        if (!userRef.get(Source.SERVER).await().getString("name").isNullOrBlank()) return
        userRef.set(
            mapOf(
                "userId" to userId,
                "name" to displayName.orEmpty().trim().ifEmpty { "Participante" }.take(MAX_USER_NAME),
                "createdAt" to System.currentTimeMillis(),
                // Cambiar el nombre lleva la hora del servidor (firestore.rules, nameThrottleOk) [R-42]
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    /**
     * Guardar el correo y el token de notificaciones (FCM) en users/{uid}/private/data. [C-09, SD-05]
     * Si no se pasa el token, se pide a Firebase Messaging.
     * La primera vez también los quita del perfil público, donde estaban antes.
     */
    suspend fun saveFcmToken(userId: String, token: String? = null): Result<Unit> = try {
        if (!preferencesManager.isPrivateDataMoved(userId)) {
            usersCollection.document(userId).update(
                mapOf(
                    "email" to FieldValue.delete(),
                    "fcmToken" to FieldValue.delete(),
                    "phoneNumber" to FieldValue.delete()
                )
            ).await()
            preferencesManager.setPrivateDataMoved(userId)
        }

        val data = mutableMapOf("fcmToken" to (token ?: FirebaseMessaging.getInstance().token.await()))
        auth.currentUser?.takeIf { it.uid == userId }?.email?.let { data["email"] = it }
        privateData(userId).set(data, SetOptions.merge()).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Quitar el token de notificaciones al cerrar sesión, para que este
     * teléfono no siga recibiendo notificaciones del usuario. [C-09]
     */
    suspend fun clearFcmToken(userId: String): Result<Unit> = try {
        privateData(userId).update("fcmToken", FieldValue.delete()).await()
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Actualizar información del usuario
     */
    suspend fun updateUserInfo(userId: String, name: String): Result<Unit> = try {
        // Como mucho un cambio cada 5 segundos (firestore.rules, nameThrottleOk) [R-42]
        try {
            usersCollection.document(userId)
                .update(mapOf("name" to name, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                throw Exception(str(R.string.repo_too_fast, NAME_CHANGE_SECONDS))
            }
            throw e
        }
        setAuthDisplayName(name)

        // P-01: cambiar mi nombre en memberNames de cada grupo (1 lectura por grupo, solo al
        // cambiar el nombre). Las reglas solo dejan cambiar la entrada propia.
        val groupDocs = groupsCollection.whereArrayContains("members", userId).get().await().documents
        if (groupDocs.isNotEmpty()) {
            val batch = firestore.batch()
            groupDocs.forEach { batch.update(it.reference, memberNameField(userId), name) }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * Borrar los datos de la cuenta en Firestore antes de borrar el usuario de Auth. [C-06, C-07, C-08]
     * Debe llamarse con la sesión todavía activa (las reglas lo exigen).
     *
     * En cada grupo del usuario (en una transacción):
     * - Admin y único miembro: se elimina el grupo. [M-09]
     * - Admin con otros miembros: la administración pasa al miembro más antiguo. [C-08]
     * - Grupo sin sorteo: el usuario sale y se recalcula el estado.
     * - Grupo sorteado: el usuario se queda para no romper el ciclo de regalos. [C-07]
     *
     * Si quedó en algún grupo sorteado, users/{uid} se anonimiza ("Usuario eliminado");
     * si no, se borra. Siempre se borra user_settings/{uid}.
     *
     * Se puede repetir sin problema si falla a mitad: cada paso revisa el estado actual.
     */
    suspend fun deleteAccountData(userId: String): Result<Unit> = try {
        // Solicitudes que todavía esperan respuesta (o rechazadas): llevan mi nombre [E-08]
        preferencesManager.getMyJoinRequests(userId).keys.forEach { cancelJoinRequest(it, userId) }

        val groupRefs = groupsCollection
            .whereArrayContains("members", userId)
            .get()
            .await()
            .documents
            .map { it.reference }

        var staysInDrawnGroup = false

        for (groupRef in groupRefs) {
            val stays = firestore.runTransaction { transaction ->
                val group = transaction.get(groupRef).toObject<AngelitoGroup>()
                    ?: return@runTransaction false
                if (!group.members.contains(userId)) return@runTransaction false

                val isAdmin = group.adminId == userId
                val isDrawn = group.status != GroupStatus.PENDING &&
                        group.status != GroupStatus.READY
                val others = group.members.filter { it != userId }
                // El miembro más antiguo que no sea un "Usuario eliminado"
                val newAdminId = others.firstOrNull { group.memberNames[it] != "" }
                // R-21: con el sorteo hecho (sin revelar), a quién le regalo. Se lee antes de
                // escribir (las transacciones lo exigen). Si el grupo se elimina, no hace falta.
                val myAssignmentRef = assignmentsCollection(groupRef.id).document(userId)
                val myReceiver = if (group.status == GroupStatus.ASSIGNED && !(isAdmin && newAdminId == null)) {
                    transaction.get(myAssignmentRef).getString("receiverId")
                } else null

                when {
                    isAdmin && newAdminId == null -> {
                        deleteGroupWithRelated(transaction, group)
                        false
                    }

                    isDrawn -> {
                        // Se queda en el grupo como "Usuario eliminado": nombre vacío [C-07, P-01]
                        val updates = mutableMapOf<String, Any>(
                            memberNameField(userId) to "",
                            wishlistField(userId) to FieldValue.delete()
                        )
                        if (isAdmin && newAdminId != null) updates["adminId"] = newAdminId
                        transaction.update(groupRef, updates)
                        // R-21: quien me regalaba ahora le regalará a mi receptor. Dejo
                        // reassign/{yo} y borro mi asignación (sin servidor).
                        if (myReceiver != null) {
                            transaction.set(reassignCollection(groupRef.id).document(userId), mapOf("receiverId" to myReceiver))
                            transaction.delete(myAssignmentRef)
                        }
                        true
                    }

                    else -> {
                        val newStatus = if (others.size >= 3) group.status else GroupStatus.PENDING
                        val updates = mutableMapOf<String, Any>(
                            "members" to others,
                            "status" to newStatus,
                            memberNameField(userId) to FieldValue.delete(), // [P-01]
                            wishlistField(userId) to FieldValue.delete()
                        )
                        if (isAdmin && newAdminId != null) updates["adminId"] = newAdminId
                        transaction.update(groupRef, updates)
                        false
                    }
                }
            }.await()

            if (stays) staysInDrawnGroup = true
        }

        privateData(userId).delete().await() // correo y token [SD-05]

        val userRef = usersCollection.document(userId)
        if (staysInDrawnGroup) {
            // set() sin merge reemplaza el documento: no queda ningún dato personal
            userRef.set(
                mapOf(
                    "userId" to userId,
                    "name" to "Usuario eliminado",
                    "isAnonymized" to true,
                    "deletedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            userRef.delete().await()
        }

        userSettingsCollection.document(userId).delete().await()

        // Que este teléfono deje de recibir notificaciones. Si falla no detiene el borrado.
        runCatching { FirebaseMessaging.getInstance().deleteToken().await() }

        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

}