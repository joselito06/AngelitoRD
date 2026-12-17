package com.jbncode.angelitord.utils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Aviso que se muestra en el login después de que la sesión terminó [R-50].
 *
 * Al eliminar la cuenta, la pantalla de Configuración (y su ViewModel) desaparece en cuanto
 * AngelitoApp ve currentUser == null y navega al login, así que el aviso no puede vivir ahí:
 * se guarda aquí y el login lo muestra una vez.
 */
object SessionNotices {
    enum class Notice { ACCOUNT_DELETED }

    private val _pending = MutableStateFlow<Notice?>(null)
    val pending: StateFlow<Notice?> = _pending.asStateFlow()

    fun post(notice: Notice) {
        _pending.value = notice
    }

    /** Se quita el aviso [notice] (solo si sigue siendo ese). */
    fun clear(notice: Notice? = null) {
        if (notice == null || _pending.value == notice) _pending.value = null
    }
}
