
package com.smartzone.data.local

import android.content.Context

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow


// =========================================
// MONITORING PREFERENCES
// =========================================

data class MonitoringPreferences(

    val dashboardRefreshSeconds: Int = 10,

    val cameraRefreshSeconds: Int = 5

) {

    val dashboardRefreshMillis: Long
        get() = dashboardRefreshSeconds * 1000L

    val cameraRefreshMillis: Long
        get() = cameraRefreshSeconds * 1000L
}


// =========================================
// SETTINGS PREFERENCES
// =========================================

class SettingsPreferences(
    context: Context
) {

    companion object {

        private const val PREFS_NAME =
            "smartzone_monitoring_preferences"

        private const val KEY_DASHBOARD_REFRESH =
            "dashboard_refresh_seconds"

        private const val KEY_CAMERA_REFRESH =
            "camera_refresh_seconds"

        const val DEFAULT_DASHBOARD_REFRESH = 10

        const val DEFAULT_CAMERA_REFRESH = 5

        val DASHBOARD_REFRESH_OPTIONS =
            listOf(5, 10, 15, 30, 60)

        val CAMERA_REFRESH_OPTIONS =
            listOf(5, 10, 15, 30)
    }


    // =====================================
    // LOCAL STORAGE
    // =====================================

    private val preferences =
        context.applicationContext
            .getSharedPreferences(
                PREFS_NAME,
                Context.MODE_PRIVATE
            )


    // =====================================
    // OBSERVABLE STATE
    // =====================================

    private val _monitoringPreferences =
        MutableStateFlow(
            loadPreferences()
        )

    val monitoringPreferences:
            StateFlow<MonitoringPreferences> =
        _monitoringPreferences.asStateFlow()


    // =====================================
    // LOAD SAVED PREFERENCES
    // =====================================

    private fun loadPreferences():
            MonitoringPreferences {

        val savedDashboard = readInt(
            key = KEY_DASHBOARD_REFRESH,
            defaultValue = DEFAULT_DASHBOARD_REFRESH
        )

        val savedCamera = readInt(
            key = KEY_CAMERA_REFRESH,
            defaultValue = DEFAULT_CAMERA_REFRESH
        )

        val dashboardSeconds =
            if (
                savedDashboard in
                DASHBOARD_REFRESH_OPTIONS
            ) {

                savedDashboard

            } else {

                DEFAULT_DASHBOARD_REFRESH
            }

        val cameraSeconds =
            if (
                savedCamera in
                CAMERA_REFRESH_OPTIONS
            ) {

                savedCamera

            } else {

                DEFAULT_CAMERA_REFRESH
            }

        return MonitoringPreferences(

            dashboardRefreshSeconds =
                dashboardSeconds,

            cameraRefreshSeconds =
                cameraSeconds
        )
    }


    // =====================================
    // SAFE PREFERENCE READING
    // =====================================

    private fun readInt(
        key: String,
        defaultValue: Int
    ): Int {

        return try {

            preferences.getInt(
                key,
                defaultValue
            )

        } catch (e: ClassCastException) {

            defaultValue
        }
    }


    // =====================================
    // UPDATE DASHBOARD REFRESH
    // =====================================

    @Synchronized
    fun setDashboardRefreshSeconds(
        seconds: Int
    ) {

        if (
            seconds !in
            DASHBOARD_REFRESH_OPTIONS
        ) {

            return
        }

        val updated =
            _monitoringPreferences.value.copy(

                dashboardRefreshSeconds =
                    seconds
            )

        savePreferences(updated)
    }


    // =====================================
    // UPDATE CAMERA REFRESH
    // =====================================

    @Synchronized
    fun setCameraRefreshSeconds(
        seconds: Int
    ) {

        if (
            seconds !in
            CAMERA_REFRESH_OPTIONS
        ) {

            return
        }

        val updated =
            _monitoringPreferences.value.copy(

                cameraRefreshSeconds =
                    seconds
            )

        savePreferences(updated)
    }


    // =====================================
    // RESTORE DEFAULT PREFERENCES
    // =====================================

    @Synchronized
    fun resetToDefaults() {

        savePreferences(

            MonitoringPreferences(

                dashboardRefreshSeconds =
                    DEFAULT_DASHBOARD_REFRESH,

                cameraRefreshSeconds =
                    DEFAULT_CAMERA_REFRESH
            )
        )
    }


    // =====================================
    // SAVE AND PUBLISH PREFERENCES
    // =====================================

    private fun savePreferences(
        updated: MonitoringPreferences
    ) {

        preferences.edit()

            .putInt(
                KEY_DASHBOARD_REFRESH,
                updated.dashboardRefreshSeconds
            )

            .putInt(
                KEY_CAMERA_REFRESH,
                updated.cameraRefreshSeconds
            )

            .apply()

        _monitoringPreferences.value =
            updated
    }
}
