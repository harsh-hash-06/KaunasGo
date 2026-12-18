package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.di.AppContainer
import org.maplibre.android.MapLibre

class KaunasGoApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (!android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
            ensureMapLibreInitialized(this)
        }
        container = AppContainer(this)
    }

    companion object {
        @Volatile
        var mapInitError: String? = null
            private set

        fun ensureMapLibreInitialized(context: Context): Boolean {
            if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
                mapInitError = null
                return true
            }
            return runCatching {
                MapLibre.getInstance(context.applicationContext)
                mapInitError = null
                true
            }.getOrElse { err ->
                Log.e("KaunasGoApp", "MapLibre initialization failed", err)
                mapInitError = err.message ?: "Map initialization error"
                false
            }
        }
    }
}
