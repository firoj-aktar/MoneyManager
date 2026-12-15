package com.moneymanager.app.di

import android.content.Context
import com.moneymanager.app.core.common.AppDispatchers
import com.moneymanager.app.core.common.DefaultAppDispatchers
import com.moneymanager.app.core.device.AndroidSmsSender
import com.moneymanager.app.core.device.SmsSender
import com.moneymanager.app.core.security.AndroidBootStateProvider
import com.moneymanager.app.core.security.BootStateProvider
import com.moneymanager.app.core.security.CryptoKeyProvider
import com.moneymanager.app.core.security.KeyStoreManager
import com.moneymanager.app.core.storage.FileManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
        explicitNulls = false
    }

    @Provides
    @Singleton
    fun provideDispatchers(): AppDispatchers = DefaultAppDispatchers()

    @Provides
    @Singleton
    fun provideFileManager(@ApplicationContext context: Context): FileManager {
        // Strictly Android private internal storage (never external/shared/cache).
        val secureRoot = File(context.filesDir, FileManager.SECURE_DATA_DIR_NAME)
        return FileManager(secureRoot)
    }

    @Provides
    @Singleton
    fun provideCryptoKeyProvider(keyStoreManager: KeyStoreManager): CryptoKeyProvider =
        keyStoreManager

    @Provides
    @Singleton
    fun provideBootStateProvider(provider: AndroidBootStateProvider): BootStateProvider =
        provider

    @Provides
    @Singleton
    fun provideSmsSender(sender: AndroidSmsSender): SmsSender =
        sender
}
