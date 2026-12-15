package com.jbncode.angelitord.notifications

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.BackoffPolicy
import com.jbncode.angelitord.utils.AppNotices
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.Source
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.models.JoinRequestStatus
import com.jbncode.angelitord.repository.AngelitoRepository
import com.jbncode.angelitord.utils.DrawChangeType
import com.jbncode.angelitord.utils.GroupNoticeTracker
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.countNewRequests
import com.jbncode.angelitord.utils.detectDrawChanges
import com.jbncode.angelitord.utils.toDrawState
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

/**
 * Revisión periódica de los grupos del usuario (plan Spark, sin push entre usuarios). [N-01, N-06]
 *
 * Cada ~12 horas y solo con internet:
 * 1. Lee UNA vez los grupos ACTIVOS del usuario, del servidor (la misma consulta de Mis
 *    grupos: activeUntil > ahora, máximo 50; 1 lectura por grupo, mínimo 1). Los archivados
 *    no se revisan: ya no cambian. [R-48]
 * 2. Compara con lo guardado en el teléfono.
 * 3. Si se hizo o se disolvió un sorteo, o llegaron solicitudes a un grupo que administra,
 *    muestra una notificación local que abre la app. [N-04]
 * 4. Si el usuario mandó solicitudes, avisa si las aceptaron o rechazaron: 1 lectura más
 *    por cada solicitud sin respuesta conocida. [N-05]
 *
 * No lee nada si no hay sesión, si el usuario apagó las notificaciones en la app
 * o si no hay permiso para mostrarlas.
 */
class GroupChangesWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    /** Dependencias de Hilt sin configurar un WorkerFactory propio. */
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun repository(): AngelitoRepository
        fun preferences(): PreferencesManager
        fun notifications(): NotificationManagerHelper
        fun auth(): FirebaseAuth
        fun noticeTracker(): GroupNoticeTracker
        fun reminders(): EventReminderScheduler
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val prefs = deps.preferences()
        val notifications = deps.notifications()

        val userId = deps.auth().currentUser?.uid ?: return Result.success()

        // En mantenimiento no se lee ni se avisa nada (ni errores); la próxima revisión lo hace [R-43]
        if (AppNotices.isBlockedNow()) return Result.success()

        // Sin avisos posibles: no gastar lecturas
        if (!prefs.notificationsEnabled || !notifications.hasPostNotificationsPermission()) {
            return Result.success()
        }

        val groups = deps.repository().getUserGroups(userId, Source.SERVER).getOrElse {
            // No se reintenta enseguida para no gastar lecturas; la próxima revisión lo hará.
            Log.w(TAG, "No se pudieron leer los grupos", it)
            return Result.success()
        }

        // Con la app cerrada también: grupo eliminado, me sacaron o cambió la fecha. Usa la
        // lectura de arriba, 0 lecturas más [N-08]
        deps.reminders().sync(userId, groups)

        val previousSnapshot = prefs.getGroupSnapshot(userId)
        val (changes, snapshot) = detectDrawChanges(
            previous = previousSnapshot,
            current = groups.map { it.toDrawState() }
        )
        prefs.saveGroupSnapshot(userId, snapshot)

        // "Ya puedes ver a quién le regalas" no aplica a quien solo organiza [S-10]
        val organizerOf = groups.filter { it.organizerOnlyUid == userId }.map { it.groupId }.toSet()
        changes.filterNot { it.type == DrawChangeType.DRAWN && it.group.groupId in organizerOf }.forEach { change ->
            val (titleRes, bodyRes) = when (change.type) {
                DrawChangeType.DRAWN ->
                    R.string.draw_notice_drawn_title to R.string.draw_notice_drawn_body
                DrawChangeType.DISSOLVED ->
                    R.string.draw_notice_dissolved_title to R.string.draw_notice_dissolved_body
            }
            notifications.showPushNotification(
                title = applicationContext.getString(titleRes),
                body = applicationContext.getString(bodyRes, change.group.groupName),
                data = mapOf("groupId" to change.group.groupId)
            )
        }

        // Grupos que otra persona me pasó para administrar. Sin lecturas extra. [N-07]
        val received = prefs.recordAdminGroups(
            userId,
            previousSnapshot.keys,
            groups.associate { it.groupId to (it.adminId == userId) },
            replaceAll = true
        )
        groups.filter { it.groupId in received }.forEach { group ->
            notifications.showPushNotification(
                title = applicationContext.getString(R.string.admin_received_title),
                body = applicationContext.getString(R.string.admin_received_body, group.groupName),
                data = mapOf("groupId" to group.groupId)
            )
        }

        // Cambios después del sorteo [G-05] y grupos eliminados [G-07]
        val notices = deps.noticeTracker().update(userId, groups, isFullList = true)
        groups.forEach { group ->
            val details = notices.changed[group.groupId] ?: return@forEach
            notifications.showPushNotification(
                title = group.groupName,
                body = applicationContext.getString(
                    R.string.group_changed_notice,
                    details.joinToString { applicationContext.getString(it.label) }
                ),
                data = mapOf("groupId" to group.groupId)
            )
        }
        notices.deleted.values.forEach { groupName ->
            notifications.showPushNotification(
                title = applicationContext.getString(R.string.group_deleted_title),
                body = applicationContext.getString(R.string.group_deleted_notice, groupName),
                data = emptyMap()
            )
        }

        notifyNewRequests(deps, userId, groups)
        notifyMyRequests(deps, userId, groups)

        return Result.success()
    }

    /** Solicitudes nuevas en los grupos que administro. Sin lecturas extra. [N-04] */
    private fun notifyNewRequests(deps: Dependencies, userId: String, groups: List<AngelitoGroup>) {
        val prefs = deps.preferences()
        val adminGroups = groups.filter { it.adminId == userId }
        val pending = adminGroups.associate { it.groupId to it.pendingRequests }
        val newRequests = countNewRequests(prefs.getKnownRequests(userId), pending)
        prefs.saveKnownRequests(userId, pending)

        adminGroups.forEach { group ->
            val count = newRequests[group.groupId] ?: return@forEach
            deps.notifications().showPushNotification(
                title = applicationContext.getString(R.string.requests_notice_title),
                body = applicationContext.resources.getQuantityString(
                    R.plurals.requests_notice_body, count, count, group.groupName
                ),
                data = mapOf("groupId" to group.groupId)
            )
        }
    }

    /** Respuesta a las solicitudes que mandé. [N-05] */
    private suspend fun notifyMyRequests(deps: Dependencies, userId: String, groups: List<AngelitoGroup>) {
        val prefs = deps.preferences()
        val myGroupIds = groups.map { it.groupId }.toSet()

        prefs.getMyJoinRequests(userId).forEach { (groupId, groupName) ->
            if (groupId in myGroupIds) {
                prefs.removeMyJoinRequests(userId, setOf(groupId))
                runCatching { deps.notifications().subscribeToGroup(groupId) }
                deps.notifications().showPushNotification(
                    title = applicationContext.getString(R.string.request_accepted_title),
                    body = applicationContext.getString(R.string.request_accepted_body, groupName),
                    data = mapOf("groupId" to groupId)
                )
            } else if (groupId !in prefs.getSeenRejections(userId)) {
                val request = deps.repository().getMyJoinRequest(groupId, userId).getOrNull()
                if (request?.status == JoinRequestStatus.REJECTED) {
                    prefs.markRejectionSeen(userId, groupId)
                    deps.notifications().showPushNotification(
                        title = applicationContext.getString(R.string.request_rejected_title),
                        body = applicationContext.getString(R.string.request_rejected_body, groupName),
                        data = emptyMap()
                    )
                }
            }
        }
    }

    companion object {
        private const val TAG = "GroupChangesWorker"
        private const val WORK_NAME = "group_changes_check"
        private const val REPEAT_HOURS = 12L

        /** Programar la revisión. Se puede llamar en cada inicio: KEEP no la duplica. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<GroupChangesWorker>(REPEAT_HOURS, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                // doWork nunca pide reintento (un error espera a la próxima revisión). Si algún
                // día lo hace, la espera crece desde 30 min y WorkManager la limita a 5 h. [R-42]
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
