package com.jbncode.angelitord.utils

/**
 * Reintentos con espera creciente y tope, por clave (por ejemplo, el id del grupo). [R-42]
 *
 * Para escrituras automáticas que se disparan con cada cambio del grupo en vivo (crear el
 * código de invitación, actualizar la vista previa, reparar el sorteo): si una falla, la
 * siguiente no sale enseguida sino después de 30 s, 1 min, 2 min… hasta 30 min, y como
 * mucho [maxAttempts] veces en la sesión. Así un error permanente (reglas, sin permiso) no
 * se convierte en escrituras sin fin.
 *
 * No es seguro entre hilos: usarlo desde el hilo principal (viewModelScope).
 */
class RetryGate(
    private val maxAttempts: Int = 5,
    private val baseDelayMs: Long = 30_000L,
    private val maxDelayMs: Long = 30 * 60_000L,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private data class State(val failures: Int, val nextAllowedAt: Long)

    private val states = mutableMapOf<String, State>()

    /** true si se puede intentar ahora. */
    fun canTry(key: String): Boolean {
        val state = states[key] ?: return true
        return state.failures < maxAttempts && clock() >= state.nextAllowedAt
    }

    /** Salió bien: la próxima vez se intenta sin esperar. */
    fun succeeded(key: String) {
        states.remove(key)
    }

    /** Falló: espera el doble que la vez anterior (con tope). */
    fun failed(key: String) {
        val failures = (states[key]?.failures ?: 0) + 1
        val delay = (baseDelayMs shl (failures - 1).coerceAtMost(20)).coerceAtMost(maxDelayMs)
        states[key] = State(failures, clock() + delay)
    }
}
