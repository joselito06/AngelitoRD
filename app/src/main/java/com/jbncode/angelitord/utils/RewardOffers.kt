package com.jbncode.angelitord.utils

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Dónde se ofrece "Quitar anuncios" fuera de Configuración [R-46]:
 * - al cerrar un intersticial, un aviso pequeño (como máximo una vez cada 2 horas);
 * - junto al banner, una vez al día.
 *
 * Nunca durante el sorteo, la revelación ni un formulario: las pantallas avisan con [setBusy]
 * y el aviso solo se dibuja en Mis grupos y en el detalle de un grupo.
 */
object RewardOffers {

    private val _afterInterstitial = MutableStateFlow(false)
    /** Hay que mostrar el aviso de después del intersticial. */
    val afterInterstitial: StateFlow<Boolean> = _afterInterstitial.asStateFlow()

    private val _busy = MutableStateFlow(false)
    /** Sorteo, revelación o un diálogo importante abierto: sin avisos. */
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _sheetPlace = MutableStateFlow<String?>(null)
    /** Lugar desde donde se abrió la hoja del premio (null = cerrada). */
    val sheetPlace: StateFlow<String?> = _sheetPlace.asStateFlow()

    /** Ya hay algo que ofrecer: con consentimiento y sin terminar los bloques de hoy. */
    fun hasSomethingToOffer(): Boolean {
        if (!AdManager.adsReady.value) return false
        val state = AdStore.state.value ?: return false
        return !state.progress.forDay(AdStore.today()).isDayDone(AdStore.blockConfig())
    }

    /** Se cerró un intersticial (AdManager). */
    fun onInterstitialClosed() {
        val state = AdStore.state.value ?: return
        if (_busy.value || !hasSomethingToOffer()) return
        if (!AdRules.canOfferAfterInterstitial(state.lastOffer, AdClock.now())) return
        _afterInterstitial.value = true
    }

    /** El aviso ya se dibujó: cuenta para las 2 horas. */
    fun onAfterInterstitialShown() {
        AdStore.recordOfferAfterInterstitial()
        AdAnalytics.log(AdAnalytics.REWARDED_OFFER_SHOWN, "place" to AdAnalytics.PLACE_INTERSTITIAL)
    }

    fun dismissAfterInterstitial() {
        _afterInterstitial.value = false
    }

    /** Día del aviso del banner ya tomado en esta sesión (antes de que DataStore lo guarde). */
    private var bannerClaimedDay = ""

    /**
     * El banner puede llevar el aviso hoy (una vez al día). Si sí, queda tomado y contado:
     * si hay dos banners a la vez (lista y detalle), solo uno lo muestra.
     */
    @Synchronized
    fun claimBannerOffer(): Boolean {
        val state = AdStore.state.value ?: return false
        val today = AdStore.today()
        val lastDay = maxOf(state.bannerOfferDay, bannerClaimedDay)
        if (_busy.value || !hasSomethingToOffer() || !AdRules.canOfferNearBanner(lastDay, today)) return false
        bannerClaimedDay = today
        AdStore.recordBannerOffer(today)
        AdAnalytics.log(AdAnalytics.REWARDED_OFFER_SHOWN, "place" to AdAnalytics.PLACE_BANNER)
        return true
    }

    fun setBusy(busy: Boolean) {
        _busy.value = busy
        if (busy) _afterInterstitial.value = false
    }

    fun openSheet(place: String) {
        _afterInterstitial.value = false
        _sheetPlace.value = place
    }

    fun closeSheet() {
        _sheetPlace.value = null
    }
}
