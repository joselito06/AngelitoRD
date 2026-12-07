package com.jbncode.angelitord

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * App Check en devRelease: Play Integrity, igual que prod, para probar la versión de
 * Play contra el proyecto dev (por ejemplo, en la prueba interna). [SD-06]
 */
fun appCheckProviderFactory(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
