package com.example.data.remote

import com.example.BuildConfig
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Enforces the assignment security gate: no external transit, EismoInfo, or Meteo.lt
 * request can be dispatched unless a Firebase-authenticated user is active.
 * When BACKEND_BASE_URL is configured, attaches the Firebase ID token as a Bearer header.
 */
class AuthTokenInterceptor(
    private val firebaseAuth: FirebaseAuth,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val currentUser = firebaseAuth.currentUser
            ?: throw IOException("Authentication required: user must sign in before API requests.")

        val request = chain.request()
        val builder = request.newBuilder()
            .header("User-Agent", "KaunasGo-Android/1.0")
            .header("Accept", "application/json")

        val backendUrl = BuildConfig.BACKEND_BASE_URL.trim()
        if (backendUrl.isNotEmpty() && request.url.toString().startsWith(backendUrl)) {
            val tokenResult = runCatching {
                Tasks.await(currentUser.getIdToken(false), 8, TimeUnit.SECONDS)
            }.getOrNull()
            val token = tokenResult?.token
            if (token.isNullOrBlank()) {
                throw IOException("Authentication required: failed to obtain valid Firebase ID token for backend request.")
            }
            builder.header("Authorization", "Bearer $token")
        }

        return chain.proceed(builder.build())
    }
}
