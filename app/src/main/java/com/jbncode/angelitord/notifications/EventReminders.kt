package com.jbncode.angelitord.notifications

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.firebase.auth.FirebaseAuth
import com.jbncode.angelitord.R
import com.jbncode.angelitord.models.AngelitoGroup
import com.jbncode.angelitord.utils.NotificationManagerHelper
import com.jbncode.angelitord.utils.AppNotices
import com.jbncode.angelitord.utils.PreferencesManager
import com.jbncode.angelitord.utils.planReminders
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programa los recordatorios del evento con WorkManager. [N-08]
 *
 * [sync] recibe la lista completa de grupos que la app ya tiene (la escucha en vivo o la
 * revisión periódica): 0 lecturas. Cancela los de grupos que ya no están (salí, me
 * sacaron o se eliminó) y vuelve a programar solo lo que cambió (fecha, nombre o zona
 * horaria). Un trabajo único por \"grupo:días\", así nunca se duplican.
 */
@Singleton
class EventReminderScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: PreferencesManager
) {
    private val workManager get() = WorkManager.getInstance(context)

    /** @param groups TODOS los grupos del usuario (una lista parcial cancelaría los demás). */
    fun sync(userId: String, groups: List<AngelitoGroup>) {
        val planned = planReminders(groups).associateBy { it.key }
        val scheduled = preferences.scheduledReminders

        (scheduled.keys - planned.keys).forEach { workManager.cancelUniqueWork(workName(it)) }

        planned.values.filter { scheduled[it.key] != it.signature }.forEach { reminder ->
            val delay = (reminder.triggerAt - System.currentTimeMillis()).coerceAtLeast(0)
            val request = OneTimeWorkRequestBuilder<EventReminderWorker>()
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .setInputData(
                    workDataOf(
                        EventReminderWorker.KEY_USER_ID to userId,
                        EventReminderWorker.KEY_GROUP_ID to reminder.groupId,
                        EventReminderWorker.KEY_GROUP_NAME to reminder.groupName,
                        EventReminderWorker.KEY_DAYS_BEFORE to reminder.daysBefore
                    )
                )
                .addTag(TAG)
                // No lee Firestore y nunca pide reintento; por si acaso, espera creciente [R-42]
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
                .build()
            workManager.enqueueUniqueWork(workName(reminder.key), ExistingWorkPolicy.REPLACE, request)
        }

        preferences.scheduledReminders = planned.mapValues { it.value.signature }
    }

    /** Al cerrar sesión o eliminar la cuenta: no avisar de grupos de otra persona. */
    fun cancelAll() {
        workManager.cancelAllWorkByTag(TAG)
        preferences.scheduledReminders = emptyMap()
    }

    private fun workName(key: String) = "event_reminder_$key"

    private companion object {
        const val TAG = "event_reminder"
    }
}

/**
 * Muestra un recordatorio del evento. No lee nada de Firestore. [N-08]
 * Respeta el ajuste de notificaciones de la app y el permiso del teléfono (los revisa
 * showPushNotification), el interruptor "Recordatorios del evento" y no avisa si ya no es
 * la misma sesión.
 */
class EventReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun notifications(): NotificationManagerHelper
        fun auth(): FirebaseAuth
        fun preferences(): PreferencesManager
    }

    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, Dependencies::class.java)
        val userId = inputData.getString(KEY_USER_ID)
        val groupId = inputData.getString(KEY_GROUP_ID) ?: return Result.success()
        val groupName = inputData.getString(KEY_GROUP_NAME).orEmpty()
        val days = inputData.getInt(KEY_DAYS_BEFORE, 0)

        if (userId == null || deps.auth().currentUser?.uid != userId) return Result.success()
        // Configuración → Recordatorios del evento apagado
        if (!deps.preferences().eventRemindersEnabled) return Result.success()
        // En mantenimiento no se avisa: se intenta de nuevo más tarde (espera creciente desde
        // 30 min, setBackoffCriteria), así el recordatorio no se pierde [R-43]
        if (AppNotices.isBlockedNow()) return Result.retry()

        val (title, body) = when (days) {
            1 -> applicationContext.getString(R.string.reminder_tomorrow_title) to
                applicationContext.getString(R.string.reminder_tomorrow_body, groupName)
            else -> applicationContext.getString(R.string.reminder_week_title) to
                applicationContext.resources.getQuantityString(R.plurals.reminder_days_body, days, groupName, days)
        }
        // Al tocarla se abre el grupo [N-09]
        deps.notifications().showPushNotification(title, body, mapOf("groupId" to groupId))
        return Result.success()
    }

    companion object {
        const val KEY_USER_ID = "userId"
        const val KEY_GROUP_ID = "groupId"
        const val KEY_GROUP_NAME = "groupName"
        const val KEY_DAYS_BEFORE = "daysBefore"
    }
}
