package com.metis.fg

import android.app.Application
import android.util.Log
import com.metis.fg.manager.ConfigManager
import com.metis.fg.utils.Logger

/**
 * FGApplication - Main Application Class
 * Initializes core components and managers
 */
class FGApplication : Application() {

    companion object {
        private var instance: FGApplication? = null

        fun getInstance(): FGApplication? = instance
    }

    override fun onCreate() {
        super.onCreate()

        // Set instance
        instance = this

        try {
            // Initialize logging
            Logger.init(this)

            Logger.i("FGApplication", "=== FIYATGOR A6 (FG) STARTING ===")
            Logger.i("FGApplication", "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            Logger.i("FGApplication", "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            Logger.i("FGApplication", "App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            Logger.i("FGApplication", "Package: ${BuildConfig.APPLICATION_ID}")

            // Initialize configuration manager
            initializeConfigManager()

            // Setup crash handling
            setupCrashHandling()

            Logger.i("FGApplication", "Application initialization completed successfully")

        } catch (e: Exception) {
            Log.e("FGApplication", "Critical error during application initialization", e)
            // Don't crash the app, but log the error
        }
    }

    /**
     * Initialize configuration manager
     */
    private fun initializeConfigManager() {
        try {
            ConfigManager.getInstance(this)
            Logger.i("FGApplication", "ConfigManager initialized")
        } catch (e: Exception) {
            Logger.e("FGApplication", "Failed to initialize ConfigManager", e)
        }
    }

    /**
     * Setup global crash handling
     */
    private fun setupCrashHandling() {
        try {
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()

            Thread.setDefaultUncaughtExceptionHandler { thread, exception ->
                Logger.e("FGApplication", "Uncaught exception in thread ${thread.name}", exception)

                // Log crash details
                logCrashDetails(exception)

                // Call original handler
                defaultHandler?.uncaughtException(thread, exception)
            }

            Logger.i("FGApplication", "Crash handling setup completed")

        } catch (e: Exception) {
            Logger.e("FGApplication", "Failed to setup crash handling", e)
        }
    }

    /**
     * Log crash details for debugging
     */
    private fun logCrashDetails(exception: Throwable) {
        try {
            Logger.e("FGApplication", "=== CRASH REPORT ===")
            Logger.e("FGApplication", "Exception: ${exception.javaClass.simpleName}")
            Logger.e("FGApplication", "Message: ${exception.message}")
            Logger.e("FGApplication", "Device: ${android.os.Build.MODEL}")
            Logger.e("FGApplication", "Android: ${android.os.Build.VERSION.RELEASE}")
            Logger.e("FGApplication", "App Version: ${BuildConfig.VERSION_NAME}")

            // Log memory info
            val runtime = Runtime.getRuntime()
            val maxMemory = runtime.maxMemory() / (1024 * 1024)
            val totalMemory = runtime.totalMemory() / (1024 * 1024)
            val freeMemory = runtime.freeMemory() / (1024 * 1024)

            Logger.e("FGApplication", "Memory - Max: ${maxMemory}MB, Total: ${totalMemory}MB, Free: ${freeMemory}MB")
            Logger.e("FGApplication", "==================")

        } catch (e: Exception) {
            // Silent fail - don't crash while logging crash
            Log.e("FGApplication", "Failed to log crash details", e)
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        Logger.w("FGApplication", "Low memory warning received")

        try {
            // Force garbage collection
            System.gc()
            Runtime.getRuntime().gc()

            Logger.i("FGApplication", "Memory cleanup completed")

        } catch (e: Exception) {
            Logger.e("FGApplication", "Error during low memory cleanup", e)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)

        val levelName = when (level) {
            TRIM_MEMORY_RUNNING_CRITICAL -> "RUNNING_CRITICAL"
            TRIM_MEMORY_RUNNING_LOW -> "RUNNING_LOW"
            TRIM_MEMORY_RUNNING_MODERATE -> "RUNNING_MODERATE"
            TRIM_MEMORY_UI_HIDDEN -> "UI_HIDDEN"
            TRIM_MEMORY_BACKGROUND -> "BACKGROUND"
            TRIM_MEMORY_MODERATE -> "MODERATE"
            TRIM_MEMORY_COMPLETE -> "COMPLETE"
            else -> "UNKNOWN($level)"
        }

        Logger.w("FGApplication", "Memory trim requested - Level: $levelName")

        try {
            when (level) {
                TRIM_MEMORY_RUNNING_CRITICAL,
                TRIM_MEMORY_COMPLETE -> {
                    // Aggressive memory cleanup
                    System.gc()
                    Runtime.getRuntime().gc()
                    Logger.i("FGApplication", "Aggressive memory trim completed")
                }
                TRIM_MEMORY_RUNNING_LOW,
                TRIM_MEMORY_RUNNING_MODERATE -> {
                    // Moderate cleanup
                    System.gc()
                    Logger.i("FGApplication", "Moderate memory trim completed")
                }
            }

        } catch (e: Exception) {
            Logger.e("FGApplication", "Error during memory trim", e)
        }
    }
}