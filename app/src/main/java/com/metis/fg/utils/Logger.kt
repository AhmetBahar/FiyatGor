package com.metis.fg.utils

import android.content.Context
import android.util.Log
import com.metis.fg.BuildConfig

/**
 * Logger - Simple logging utility for FG
 */
object Logger {

    private const val TAG_PREFIX = "FG_"
    private var isInitialized = false
    private var context: Context? = null

    /**
     * Initialize logger
     */
    fun init(context: Context) {
        this.context = context.applicationContext
        isInitialized = true
        i("Logger", "Logger initialized for FG")
    }

    /**
     * Verbose log (only in debug builds)
     */
    fun v(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) {
                Log.v(TAG_PREFIX + tag, message, throwable)
            } else {
                Log.v(TAG_PREFIX + tag, message)
            }
        }
    }

    /**
     * Debug log (only in debug builds)
     */
    fun d(tag: String, message: String, throwable: Throwable? = null) {
        if (BuildConfig.DEBUG) {
            if (throwable != null) {
                Log.d(TAG_PREFIX + tag, message, throwable)
            } else {
                Log.d(TAG_PREFIX + tag, message)
            }
        }
    }

    /**
     * Info log
     */
    fun i(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.i(TAG_PREFIX + tag, message, throwable)
        } else {
            Log.i(TAG_PREFIX + tag, message)
        }
    }

    /**
     * Warning log
     */
    fun w(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.w(TAG_PREFIX + tag, message, throwable)
        } else {
            Log.w(TAG_PREFIX + tag, message)
        }
    }

    /**
     * Error log
     */
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Log.e(TAG_PREFIX + tag, message, throwable)
        } else {
            Log.e(TAG_PREFIX + tag, message)
        }
    }

    /**
     * Log system information
     */
    fun logSystemInfo() {
        if (BuildConfig.DEBUG) {
            i("System", "=== FG SYSTEM INFO ===")
            i("System", "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            i("System", "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
            i("System", "App Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")

            // Memory info
            val runtime = Runtime.getRuntime()
            val maxMemory = runtime.maxMemory() / (1024 * 1024)
            val totalMemory = runtime.totalMemory() / (1024 * 1024)
            val freeMemory = runtime.freeMemory() / (1024 * 1024)

            i("System", "Memory - Max: ${maxMemory}MB, Total: ${totalMemory}MB, Free: ${freeMemory}MB")
            i("System", "====================")
        }
    }

    /**
     * Log method entry (debug only)
     */
    fun enter(tag: String, methodName: String) {
        if (BuildConfig.DEBUG) {
            d(tag, "→ Entering $methodName")
        }
    }

    /**
     * Log method exit (debug only)
     */
    fun exit(tag: String, methodName: String) {
        if (BuildConfig.DEBUG) {
            d(tag, "← Exiting $methodName")
        }
    }

    /**
     * Log performance timing
     */
    fun time(tag: String, operation: String, startTime: Long) {
        val duration = System.currentTimeMillis() - startTime
        if (BuildConfig.DEBUG) {
            d(tag, "$operation completed in ${duration}ms")
        }
    }
}