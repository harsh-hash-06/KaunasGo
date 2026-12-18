package com.example.data.firestore

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class SavedPlace(
    @DocumentId val id: String = "",
    val userId: String = "",
    val placeType: String = "FAVOURITE",
    val name: String = "",
    val address: String = "",
    val latitude: Double = 54.8985,
    val longitude: Double = 23.9036,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val nameLt: String = "",
    @get:Exclude val nameEn: String = "",
) {
    fun displayName(languageCode: String): String {
        return if (languageCode != "lt") {
            nameEn.takeIf { it.isNotBlank() } ?: name
        } else {
            nameLt.takeIf { it.isNotBlank() } ?: name
        }
    }

    fun secondaryName(languageCode: String): String? {
        val primary = displayName(languageCode)
        val other = if (languageCode != "lt") {
            nameLt.takeIf { it.isNotBlank() }
        } else {
            nameEn.takeIf { it.isNotBlank() }
        }
        return other?.takeIf { !it.equals(primary, ignoreCase = true) }
    }
}

@Keep
@IgnoreExtraProperties
data class FavouriteRoute(
    @DocumentId val id: String = "",
    val userId: String = "",
    val originName: String = "",
    val originLat: Double = 54.8985,
    val originLon: Double = 23.9036,
    val destinationName: String = "",
    val destinationLat: Double = 54.8985,
    val destinationLon: Double = 23.9036,
    val routeSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val preferredLanguage: String = "en",
    val defaultMapLayer: String = "NORMAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun handleFirestoreError(
    error: Throwable,
    operationType: String,
    path: String,
    auth: FirebaseAuth,
) {
    val user = auth.currentUser
    val payload = JSONObject().apply {
        put("error", error.message ?: "Unknown Firestore error")
        put("operationType", operationType)
        put("path", path)
        put("uid", user?.uid ?: "unauthenticated")
        put("email", user?.email ?: "")
    }
    Log.e("FirestoreError", payload.toString(), error)
}
