package com.jbncode.angelitord

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * App Check en prod (debug y release): Play Integrity. [SD-06]
 * Solo da tokens válidos a la app instalada desde Google Play y firmada por Play; una
 * prodDebug instalada desde Android Studio sale como "no verificada" en las métricas.
 */
fun appCheckProviderFactory(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
