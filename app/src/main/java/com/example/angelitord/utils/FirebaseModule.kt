package com.jbncode.angelitord.utils

import android.content.Context
import com.jbncode.angelitord.repository.AngelitoRepository
import com.jbncode.angelitord.repository.UnitOfWork
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object FirebaseModule {

    @Provides
    @Singleton
    fun provideFirebaseAuth(): FirebaseAuth {
        return FirebaseAuth.getInstance()
    }

    @Provides
    @Singleton
    fun provideFirebaseFirestore(): FirebaseFirestore {
        return FirebaseFirestore.getInstance()
    }


    @Provides
    @Singleton
    fun provideUnitOfWork(
        angelitoRepository: AngelitoRepository
    ): UnitOfWork {
        return UnitOfWork(angelitoRepository = angelitoRepository)
    }

    @Provides
    @Singleton
    fun providePreferencesManager(
        @ApplicationContext context: Context
    ): PreferencesManager {
        return PreferencesManager(context)
    }

    @Provides
    @Singleton
    fun provideNotificationManagerHelper(
        @ApplicationContext context: Context,
        preferencesManager: PreferencesManager
    ): NotificationManagerHelper {
        return NotificationManagerHelper(context, preferencesManager)
    }

}