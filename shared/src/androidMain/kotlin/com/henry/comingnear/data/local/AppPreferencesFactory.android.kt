package com.henry.comingnear.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import okio.Path.Companion.toPath
import java.io.File

internal actual fun currentTimeMillis(): Long = System.currentTimeMillis()

private object AndroidDataStoreHolder {
    @Volatile
    private var instance: DataStore<Preferences>? = null

    fun getOrCreate(context: Context): DataStore<Preferences> = instance ?: synchronized(this) {
        instance ?: PreferenceDataStoreFactory.createWithPath(
            produceFile = {
                val appContext = context.applicationContext
                File(appContext.filesDir, "datastore/$DATA_STORE_FILE_NAME").absolutePath.toPath()
            },
        ).also { instance = it }
    }
}

fun createAppPreferences(context: Context): AppPreferences = AppPreferences(AndroidDataStoreHolder.getOrCreate(context))
