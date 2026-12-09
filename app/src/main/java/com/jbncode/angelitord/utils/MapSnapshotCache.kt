package com.jbncode.angelitord.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.Style
import org.maplibre.android.snapshotter.MapSnapshotter
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Imágenes fijas del mapa para el detalle del grupo [R-19, R-20].
 * Se hace la imagen con MapSnapshotter (MapLibre + OpenFreeMap) una sola vez por lugar, tamaño y
 * estilo, y se guarda en `cacheDir/map_snapshots` (las últimas [MAX_FILES]). Así abrir un grupo no
 * vuelve a descargar el mapa, y no se crea un mapa interactivo dentro de la lista.
 */
object MapSnapshotCache {

    private const val DIR = "map_snapshots"
    private const val MAX_FILES = 30
    private const val ZOOM = 15.5

    private val memory = LruCache<String, Bitmap>(6)

    suspend fun get(
        context: Context,
        latitude: Double,
        longitude: Double,
        widthDp: Int,
        heightDp: Int,
        pixelRatio: Float,
        styleUrl: String
    ): Bitmap? {
        val app = context.applicationContext
        val key = String.format(
            Locale.US, "%.5f_%.5f_%dx%d_%.1f_%08x",
            latitude, longitude, widthDp, heightDp, pixelRatio, styleUrl.hashCode()
        )
        memory.get(key)?.let { return it }

        val file = File(File(app.cacheDir, DIR), "$key.png")
        withContext(Dispatchers.IO) {
            if (file.exists()) BitmapFactory.decodeFile(file.path)?.also { file.setLastModified(System.currentTimeMillis()) }
            else null
        }?.let {
            memory.put(key, it)
            return it
        }

        // Sin conexión no se intenta: una imagen a medias quedaría guardada
        if (!isOnline(app)) return null
        val bitmap = snapshot(app, latitude, longitude, widthDp, heightDp, pixelRatio, styleUrl) ?: return null
        memory.put(key, bitmap)
        withContext(Dispatchers.IO) {
            runCatching {
                file.parentFile?.mkdirs()
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                trim(file.parentFile)
            }
        }
        return bitmap
    }

    private suspend fun snapshot(
        context: Context,
        latitude: Double,
        longitude: Double,
        widthDp: Int,
        heightDp: Int,
        pixelRatio: Float,
        styleUrl: String
    ): Bitmap? = withContext(Dispatchers.Main) {
        MapStyle.ensureInitialized(context)
        suspendCancellableCoroutine { cont ->
            val options = MapSnapshotter.Options(widthDp, heightDp)
                .withStyleBuilder(Style.Builder().fromUri(styleUrl))
                .withCameraPosition(
                    CameraPosition.Builder().target(LatLng(latitude, longitude)).zoom(ZOOM).build()
                )
                .withLogo(false)
                .withPixelRatio(pixelRatio)
            val snapshotter = MapSnapshotter(context, options)
            snapshotter.start(
                { snapshot -> if (cont.isActive) cont.resume(snapshot.bitmap) },
                { _ -> if (cont.isActive) cont.resume(null) }
            )
            cont.invokeOnCancellation { Handler(Looper.getMainLooper()).post { snapshotter.cancel() } }
        }
    }

    private fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = runCatching { cm.getNetworkCapabilities(cm.activeNetwork) }.getOrNull() ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Deja solo las imágenes usadas más recientemente. */
    private fun trim(dir: File?) {
        val files = dir?.listFiles()?.sortedByDescending { it.lastModified() } ?: return
        files.drop(MAX_FILES).forEach { it.delete() }
    }
}
