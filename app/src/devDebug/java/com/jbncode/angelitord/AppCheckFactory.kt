package com.jbncode.angelitord

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * App Check en devDebug: proveedor de depuración. [SD-06]
 *
 * La primera vez imprime en Logcat un token ("Enter this debug secret into the allow list
 * in the Firebase Console..."). Regístralo en la consola del proyecto DEV:
 * App Check > Apps > la app .dev > ⋮ > Administrar tokens de depuración.
 * Este archivo solo existe en devDebug: el proveedor de depuración nunca llega a Play.
 */
fun appCheckProviderFactory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
