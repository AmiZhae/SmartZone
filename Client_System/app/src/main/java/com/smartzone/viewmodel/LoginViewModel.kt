
package com.smartzone.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.smartzone.BuildConfig
import com.smartzone.data.local.SessionManager
import com.smartzone.data.local.SmartZoneSession
import com.smartzone.data.remote.RetrofitClient
import com.smartzone.data.repository.AuthRepository
import com.smartzone.data.repository.AuthResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LoginUiState(
    val serverUrl: String = if (BuildConfig.DEBUG) {
        "https://amizhae.pythonanywhere.com/"
    } else {
        ""
    },
    val securityKey: String = "",
    val rememberDevice: Boolean = true,
    val isLoading: Boolean = false,
    val isRestoringSession: Boolean = true,
    val isAuthenticated: Boolean = false,
    val username: String = "",
    val errorMessage: String? = null
)

class LoginViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = AuthRepository()

    private val sessionManager = SessionManager(
        application
    )

    private var activeSession: SmartZoneSession? = null

    private val _uiState = MutableStateFlow(
        LoginUiState()
    )

    val uiState = _uiState.asStateFlow()

    init {
        restoreSession()
    }

    fun updateServerUrl(value: String) {
        _uiState.update {
            it.copy(
                serverUrl = value,
                errorMessage = null
            )
        }
    }

    fun updateSecurityKey(value: String) {
        _uiState.update {
            it.copy(
                securityKey = value,
                errorMessage = null
            )
        }
    }

    fun updateRememberDevice(value: Boolean) {
        _uiState.update {
            it.copy(rememberDevice = value)
        }
    }

    fun getActiveSession(): SmartZoneSession? {
        return activeSession
    }

    fun login() {

        val currentState = _uiState.value

        if (
            currentState.isLoading ||
            currentState.isRestoringSession
        ) return

        if (currentState.serverUrl.isBlank()) {

            _uiState.update {
                it.copy(
                    errorMessage = "Please enter the server address."
                )
            }

            return
        }

        if (currentState.securityKey.isBlank()) {

            _uiState.update {
                it.copy(
                    errorMessage = "Please enter your security key."
                )
            }

            return
        }

        viewModelScope.launch {

            _uiState.update {
                it.copy(
                    isLoading = true,
                    errorMessage = null
                )
            }

            val result = repository.login(
                serverUrl = currentState.serverUrl,
                securityKey = currentState.securityKey
            )

            when (result) {

                is AuthResult.Success -> {

                    val session = SmartZoneSession(
                        serverUrl = RetrofitClient.normalizeUrl(
                            currentState.serverUrl
                        ),
                        securityKey = currentState.securityKey.trim(),
                        username = result.response.username
                    )

                    activeSession = session

                    val storageError = withContext(
                        Dispatchers.IO
                    ) {
                        try {

                            if (currentState.rememberDevice) {
                                sessionManager.saveSession(session)
                            } else {
                                sessionManager.clearSession()
                            }

                            false

                        } catch (e: Exception) {

                            sessionManager.clearSession()
                            true
                        }
                    }

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            username = session.username,
                            serverUrl = session.serverUrl,
                            securityKey = "",
                            rememberDevice =
                                currentState.rememberDevice && !storageError,
                            errorMessage = if (storageError) {
                                "Signed in, but the session could not be saved."
                            } else {
                                null
                            }
                        )
                    }
                }

                is AuthResult.Error -> {

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun restoreSession() {

        viewModelScope.launch {

            val savedSession = withContext(
                Dispatchers.IO
            ) {
                sessionManager.getSession()
            }

            if (savedSession == null) {

                _uiState.update {
                    it.copy(
                        isRestoringSession = false
                    )
                }

                return@launch
            }

            val result = repository.login(
                serverUrl = savedSession.serverUrl,
                securityKey = savedSession.securityKey
            )

            when (result) {

                is AuthResult.Success -> {

                    activeSession = savedSession.copy(
                        username = result.response.username
                    )

                    _uiState.update {
                        it.copy(
                            serverUrl = savedSession.serverUrl,
                            securityKey = "",
                            username = result.response.username,
                            rememberDevice = true,
                            isAuthenticated = true,
                            isRestoringSession = false
                        )
                    }
                }

                is AuthResult.Error -> {

                    withContext(Dispatchers.IO) {
                        sessionManager.clearSession()
                    }

                    activeSession = null

                    _uiState.update {
                        it.copy(
                            serverUrl = savedSession.serverUrl,
                            securityKey = "",
                            isAuthenticated = false,
                            isRestoringSession = false,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun logout() {

        sessionManager.clearSession()

        activeSession = null

        _uiState.update {
            LoginUiState(
                serverUrl = it.serverUrl,
                isRestoringSession = false
            )
        }
    }
}
