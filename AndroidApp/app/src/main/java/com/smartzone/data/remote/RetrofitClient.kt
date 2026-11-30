package com.smartzone.data.remote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.smartzone.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit

object RetrofitClient {

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    fun normalizeUrl(serverUrl: String): String {

        val url = serverUrl.trim()
            .trimEnd('/') + "/"

        val parsedUrl = url.toHttpUrlOrNull()
            ?: throw IllegalArgumentException(
                "Invalid server address."
            )

        require(
            parsedUrl.username.isEmpty() &&
                    parsedUrl.password.isEmpty() &&
                    parsedUrl.query == null &&
                    parsedUrl.fragment == null
        ) {
            "Enter a valid server base address."
        }

        require(parsedUrl.encodedPath == "/") {
            "Enter the server address without /api/."
        }

        require(
            parsedUrl.isHttps || BuildConfig.DEBUG
        ) {
            "HTTPS is required."
        }

        return parsedUrl.toString()
    }

    fun createApi(serverUrl: String): SmartZoneApi {

        return Retrofit.Builder()
            .baseUrl(normalizeUrl(serverUrl))
            .client(okHttpClient)
            .addConverterFactory(
                GsonConverterFactory.create()
            )
            .build()
            .create(SmartZoneApi::class.java)
    }

    suspend fun downloadImage(
        serverUrl: String,
        imageUrl: String,
        securityKey: String,
        capturedAt: String
    ): Bitmap = withContext(Dispatchers.IO) {

        val base = normalizeUrl(serverUrl).toHttpUrl()

        val image = base.resolve(imageUrl)
            ?: throw IOException("Invalid image URL.")

        require(
            base.scheme == image.scheme &&
                    base.host == image.host &&
                    base.port == image.port &&
                    image.username.isEmpty() &&
                    image.password.isEmpty()
        ) {
            "Image host does not match server."
        }

        val freshUrl = image.newBuilder()
            .setQueryParameter("v", capturedAt)
            .build()

        val request = Request.Builder()
            .url(freshUrl)
            .header(
                "Authorization",
                "Token ${securityKey.trim()}"
            )
            .header("Cache-Control", "no-cache")
            .get()
            .build()

        okHttpClient.newCall(request)
            .execute()
            .use { response ->

                if (response.code == 401 ||
                    response.code == 403
                ) {
                    throw SecurityException(
                        "Session expired."
                    )
                }

                if (!response.isSuccessful) {
                    throw IOException(
                        "Image error (${response.code})"
                    )
                }

                val body = response.body
                    ?: throw IOException(
                        "Empty image response."
                    )

                BitmapFactory.decodeStream(
                    body.byteStream()
                ) ?: throw IOException(
                    "Unable to decode camera image."
                )
            }
    }
}