package com.smartzone.data.repository

import com.smartzone.data.model.AuthResponse
import com.smartzone.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.net.SocketTimeoutException

sealed interface AuthResult {

    data class Success(
        val response: AuthResponse
    ) : AuthResult

    data class Error(
        val message: String
    ) : AuthResult
}

class AuthRepository {

    suspend fun login(
        serverUrl: String,
        securityKey: String
    ): AuthResult {

        if (serverUrl.isBlank()) {
            return AuthResult.Error(
                "Please enter the server address."
            )
        }

        if (securityKey.isBlank()) {
            return AuthResult.Error(
                "Please enter your security key."
            )
        }

        return try {

            val api = RetrofitClient.createApi(
                serverUrl
            )

            val response = api.verifySecurityKey(
                authorization = "Token ${securityKey.trim()}"
            )

            when {

                response.isSuccessful -> {

                    val body = response.body()

                    if (
                        body != null &&
                        body.authenticated &&
                        body.role == "VIEWER"
                    ) {
                        AuthResult.Success(body)
                    } else {
                        AuthResult.Error(
                            "Authentication failed."
                        )
                    }
                }

                response.code() == 401 -> {
                    AuthResult.Error(
                        "Invalid security key."
                    )
                }

                response.code() == 403 -> {
                    AuthResult.Error(
                        "This key is not authorized for Android access."
                    )
                }

                response.code() == 404 -> {
                    AuthResult.Error(
                        "Authentication endpoint not found."
                    )
                }

                else -> {
                    AuthResult.Error(
                        "Server error (${response.code()})."
                    )
                }
            }

        } catch (e: CancellationException) {

            throw e

        } catch (e: SocketTimeoutException) {

            AuthResult.Error(
                "Connection timed out. Please try again."
            )

        } catch (e: IOException) {

            AuthResult.Error(
                "Unable to connect to the server."
            )

        } catch (e: IllegalArgumentException) {

            AuthResult.Error(
                e.message ?: "Invalid server address."
            )

        } catch (e: Exception) {

            AuthResult.Error(
                "An unexpected authentication error occurred."
            )
        }
    }
}