package com.jbncode.angelitord.ui.components

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView
import com.jbncode.angelitord.R

/**
 * Tarjeta del anuncio nativo en Mis grupos [R-41]: mismo estilo de [AngelitoCard] (fondo
 * tonal, borde de 1 dp, radio 16 dp), etiqueta "Anuncio" visible, ícono, título, texto y el
 * botón de acción del anuncio. Nunca dentro del detalle del grupo ni en el sorteo.
 *
 * Los textos y el botón son vistas de Android: AdMob necesita registrarlas en un
 * [NativeAdView] para contar los toques e impresiones.
 */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.ad_label)
    AngelitoCard(modifier = modifier) {
        AndroidView(
            factory = { context -> NativeAdHolder(context).root },
            update = { view -> (view.tag as NativeAdHolder).bind(ad, colors, label) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

private class NativeAdHolder(context: Context) {
    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), root.resources.displayMetrics
    ).toInt()

    val root = NativeAdView(context)
    private val label = TextView(context)
    private val icon = ImageView(context)
    private val headline = TextView(context)
    private val body = TextView(context)
    private val cta = Button(context)

    init {
        root.tag = this
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        label.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(8), dp(2), dp(8), dp(2))
        }
        column.addView(label, LinearLayout.LayoutParams(WRAP, WRAP))

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        icon.scaleType = ImageView.ScaleType.CENTER_CROP
        row.addView(icon, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
        val texts = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        headline.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            paint.isFakeBoldText = true
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        body.apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        texts.addView(headline)
        texts.addView(body)
        row.addView(texts, LinearLayout.LayoutParams(0, WRAP, 1f))
        column.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })

        cta.apply {
            isAllCaps = false
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            stateListAnimator = null
            minHeight = dp(44)
            minimumHeight = dp(44)
        }
        column.addView(cta, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })
        root.addView(column, ViewGroup.LayoutParams(MATCH, WRAP))

        root.headlineView = headline
        root.bodyView = body
        root.iconView = icon
        root.callToActionView = cta
    }

    fun bind(ad: NativeAd, colors: ColorScheme, labelText: String) {
        label.text = labelText
        label.setTextColor(colors.onTertiaryContainer.toArgb())
        label.background = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(colors.tertiaryContainer.toArgb())
        }
        headline.text = ad.headline
        headline.setTextColor(colors.onSurface.toArgb())
        body.text = ad.body
        body.setTextColor(colors.onSurfaceVariant.toArgb())
        body.visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
        val iconImage = ad.icon?.drawable
        icon.setImageDrawable(iconImage)
        icon.visibility = if (iconImage == null) View.GONE else View.VISIBLE
        icon.clipToOutline = true
        icon.background = GradientDrawable().apply { cornerRadius = dp(10).toFloat() }
        cta.text = ad.callToAction
        cta.visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
        cta.setTextColor(colors.onPrimary.toArgb())
        cta.background = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(colors.primary.toArgb())
        }
        root.setNativeAd(ad)
    }

    private companion object {
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    }
}
