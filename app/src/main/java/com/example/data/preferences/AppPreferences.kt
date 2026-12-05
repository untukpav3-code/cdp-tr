package com.example.data.preferences

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MonitoringMode(val key: String, val title: String, val description: String) {
    ALL_APPS(
        key = "ALL_APPS",
        title = "Semua Aplikasi (Sistem Penuh)",
        description = "Mencatat tautan internet dari seluruh aplikasi yang berjalan di perangkat (WhatsApp, Telegram, YouTube, Media Sosial, Peramban, dll)."
    ),
    FOCUS_APPS(
        key = "FOCUS_APPS",
        title = "Mode Fokus (Aplikasi Terpilih)",
        description = "Hanya mencatat tautan yang diakses dari daftar aplikasi tertentu yang Anda centang."
    );

    companion object {
        fun fromKey(key: String): MonitoringMode {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: ALL_APPS
        }
    }
}

data class AppTargetItem(
    val packageName: String,
    val appName: String,
    val category: String,
    val isDefaultSelected: Boolean = false
)

class AppPreferences private constructor(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _monitoringMode = MutableStateFlow(loadMonitoringMode())
    val monitoringMode: StateFlow<MonitoringMode> = _monitoringMode.asStateFlow()

    private val _selectedPackages = MutableStateFlow(loadSelectedPackages())
    val selectedPackages: StateFlow<Set<String>> = _selectedPackages.asStateFlow()

    private fun loadMonitoringMode(): MonitoringMode {
        val saved = prefs.getString(KEY_MODE, MonitoringMode.ALL_APPS.key) ?: MonitoringMode.ALL_APPS.key
        return MonitoringMode.fromKey(saved)
    }

    private fun loadSelectedPackages(): Set<String> {
        val saved = prefs.getStringSet(KEY_SELECTED_PACKAGES, null)
        return saved ?: emptySet()
    }

    fun setMonitoringMode(mode: MonitoringMode) {
        prefs.edit().putString(KEY_MODE, mode.key).apply()
        _monitoringMode.value = mode
    }

    fun setSelectedPackages(packages: Set<String>) {
        prefs.edit().putStringSet(KEY_SELECTED_PACKAGES, packages).apply()
        _selectedPackages.value = packages
    }

    fun togglePackage(packageName: String) {
        val current = _selectedPackages.value.toMutableSet()
        if (current.contains(packageName)) {
            current.remove(packageName)
        } else {
            current.add(packageName)
        }
        setSelectedPackages(current)
    }

    fun isAppAllowed(packageName: String): Boolean {
        return when (_monitoringMode.value) {
            MonitoringMode.ALL_APPS -> true
            MonitoringMode.FOCUS_APPS -> {
                val selected = _selectedPackages.value
                // If user selected nothing yet in focus mode, treat as empty or fallback
                selected.isEmpty() || selected.contains(packageName)
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "qlinkwatcher_prefs"
        private const val KEY_MODE = "monitoring_mode"
        private const val KEY_SELECTED_PACKAGES = "focus_packages"

        @Volatile
        private var instance: AppPreferences? = null

        fun getInstance(context: Context): AppPreferences {
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(context).also { instance = it }
            }
        }
    }
}
