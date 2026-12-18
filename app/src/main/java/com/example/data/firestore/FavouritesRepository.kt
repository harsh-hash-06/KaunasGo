package com.example.data.firestore

import com.example.data.local.SavedPlaceDao
import com.example.data.local.SavedPlaceEntity
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.abs

class FavouritesRepository(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val savedPlaceDao: SavedPlaceDao? = null,
) {
    private val pendingDeletedPlaceIds = mutableSetOf<String>()

    fun observeSavedPlaces(userId: String): Flow<List<SavedPlace>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "users/$userId/saved_places"
        val remoteFlow = firestore.collection("users").document(userId).collection("saved_places")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(SavedPlace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .onEach { remote ->
                if (savedPlaceDao != null && remote.isNotEmpty()) {
                    val toCache = remote
                        .filter { it.id.isNotBlank() && it.id !in pendingDeletedPlaceIds }
                        .map { it.toEntity(userId) }
                    if (toCache.isNotEmpty()) {
                        savedPlaceDao.upsertAll(toCache)
                    }
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, "list", path, auth)
                emit(emptyList())
            }

        if (savedPlaceDao == null) {
            return remoteFlow
        }

        val localFlow = savedPlaceDao.observeSavedPlaces(userId).map { entities ->
            entities.map { com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(it.toModel()) }
        }

        return combine(localFlow, remoteFlow) { local, remote ->
            val byId = LinkedHashMap<String, SavedPlace>()
            local.forEach { byId[it.id] = it }
            remote.forEach { r ->
                if (r.id.isNotBlank() && r.id !in pendingDeletedPlaceIds && !byId.containsKey(r.id)) {
                    byId[r.id] = com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(r)
                }
            }
            deduplicatePlaces(byId.values.toList())
        }
    }

    fun observeFavouriteRoutes(userId: String): Flow<List<FavouriteRoute>> {
        if (userId.isBlank()) return flowOf(emptyList())
        val path = "users/$userId/favourite_routes"
        return firestore.collection("users").document(userId).collection("favourite_routes")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(FavouriteRoute::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, "list", path, auth)
                emit(emptyList())
            }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        if (userId.isBlank()) return flowOf(null)
        val path = "users/$userId/profile/main"
        return firestore.collection("users").document(userId).collection("profile").document("main")
            .snapshots()
            .map { doc ->
                if (doc.exists()) {
                    doc.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, "get", path, auth)
                emit(null)
            }
    }

    suspend fun savePlace(
        placeType: String,
        name: String,
        address: String,
        latitude: Double,
        longitude: Double,
        nameLt: String = "",
        nameEn: String = "",
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val cleanType = if (placeType in setOf("HOME", "WORK", "FAVOURITE")) placeType else "FAVOURITE"
        val cleanName = name.trim().take(100)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Name cannot be empty"))
        val safeLat = latitude.coerceIn(-90.0, 90.0)
        val safeLon = longitude.coerceIn(-180.0, 180.0)

        val enrichedDraft = com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(
            SavedPlace(
                placeType = cleanType,
                name = cleanName,
                address = address.trim(),
                latitude = safeLat,
                longitude = safeLon,
                nameLt = nameLt.trim().take(100),
                nameEn = nameEn.trim().take(100),
            ),
        )
        val finalLt = enrichedDraft.nameLt.ifBlank { cleanName }.take(100)
        val finalEn = enrichedDraft.nameEn.take(100)
        val baseAddress = address.trim().ifBlank { "Kaunas" }
        val cleanAddress = when {
            finalEn.isNotBlank() && !finalEn.equals(cleanName, ignoreCase = true) && !baseAddress.contains(finalEn, ignoreCase = true) ->
                "$finalEn • $baseAddress"
            finalLt.isNotBlank() && !finalLt.equals(cleanName, ignoreCase = true) && !baseAddress.contains(finalLt, ignoreCase = true) ->
                "$finalLt • $baseAddress"
            else -> baseAddress
        }.take(200)

        // Check existing local places to avoid duplicate entries across both languages
        val existingLocal = savedPlaceDao?.getSavedPlacesOnce(uid).orEmpty()
        val matchedExisting = when (cleanType) {
            "HOME" -> existingLocal.firstOrNull { it.id == "home" || it.placeType == "HOME" }
            "WORK" -> existingLocal.firstOrNull { it.id == "work" || it.placeType == "WORK" }
            else -> existingLocal.firstOrNull {
                com.example.domain.BilingualPlaceCatalog.matchesSamePlace(
                    aLat = it.latitude,
                    aLon = it.longitude,
                    aNameLt = it.nameLt.ifBlank { it.name },
                    aNameEn = it.nameEn,
                    bLat = safeLat,
                    bLon = safeLon,
                    bNameLt = finalLt,
                    bNameEn = finalEn,
                )
            }
        }

        val docId = when (cleanType) {
            "HOME" -> "home"
            "WORK" -> "work"
            else -> matchedExisting?.id ?: "fav_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        }

        pendingDeletedPlaceIds.remove(docId)

        // Immediately persist to local Room store so restart & offline persistence work reliably
        savedPlaceDao?.upsert(
            SavedPlaceEntity(
                id = docId,
                userId = uid,
                placeType = cleanType,
                name = cleanName,
                address = cleanAddress,
                latitude = safeLat,
                longitude = safeLon,
                updatedAtEpochMs = System.currentTimeMillis(),
                nameLt = finalLt,
                nameEn = finalEn,
            ),
        )

        val path = "users/$uid/saved_places"
        return try {
            val col = firestore.collection("users").document(uid).collection("saved_places")
            val docRef = col.document(docId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any?>(
                    "placeType" to cleanType,
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "latitude" to safeLat,
                    "longitude" to safeLon,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val data = hashMapOf<String, Any?>(
                    "userId" to uid,
                    "placeType" to cleanType,
                    "name" to cleanName,
                    "address" to cleanAddress,
                    "latitude" to safeLat,
                    "longitude" to safeLon,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(data).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, "write", path, auth)
            if (savedPlaceDao != null) {
                Result.success(docId)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun deleteSavedPlace(placeId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required"))
        pendingDeletedPlaceIds.add(placeId)
        savedPlaceDao?.deleteById(uid, placeId)

        val path = "users/$uid/saved_places/$placeId"
        return try {
            firestore.collection("users").document(uid)
                .collection("saved_places").document(placeId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, "delete", path, auth)
            if (savedPlaceDao != null) {
                Result.success(Unit)
            } else {
                Result.failure(e)
            }
        }
    }

    suspend fun saveFavouriteRoute(
        originName: String,
        originLat: Double,
        originLon: Double,
        destinationName: String,
        destinationLat: Double,
        destinationLon: Double,
        routeSummary: String,
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val path = "users/$uid/favourite_routes"
        return try {
            val docRef = firestore.collection("users").document(uid)
                .collection("favourite_routes").document()
            val data = hashMapOf<String, Any?>(
                "userId" to uid,
                "originName" to originName.trim().take(120).ifEmpty { "Origin" },
                "originLat" to originLat.coerceIn(-90.0, 90.0),
                "originLon" to originLon.coerceIn(-180.0, 180.0),
                "destinationName" to destinationName.trim().take(120).ifEmpty { "Destination" },
                "destinationLat" to destinationLat.coerceIn(-90.0, 90.0),
                "destinationLon" to destinationLon.coerceIn(-180.0, 180.0),
                "routeSummary" to routeSummary.trim().take(120).ifEmpty { "Kaunas route" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(data).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, "create", path, auth)
            Result.failure(e)
        }
    }

    suspend fun deleteFavouriteRoute(favId: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val path = "users/$uid/favourite_routes/$favId"
        return try {
            firestore.collection("users").document(uid)
                .collection("favourite_routes").document(favId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, "delete", path, auth)
            Result.failure(e)
        }
    }

    suspend fun upsertUserProfile(
        preferredLanguage: String,
        defaultMapLayer: String,
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Authentication required"))
        val uid = user.uid
        val path = "users/$uid/profile/main"
        val cleanLang = if (preferredLanguage == "lt") "lt" else "en"
        val cleanLayer = if (defaultMapLayer in setOf("NORMAL", "SATELLITE", "TERRAIN")) defaultMapLayer else "NORMAL"
        return try {
            val docRef = firestore.collection("users").document(uid)
                .collection("profile").document("main")
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = hashMapOf<String, Any?>(
                    "displayName" to (user.displayName ?: user.email?.substringBefore('@') ?: "Kaunas Rider").take(100),
                    "email" to (user.email ?: "").take(150),
                    "preferredLanguage" to cleanLang,
                    "defaultMapLayer" to cleanLayer,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val data = hashMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to (user.displayName ?: user.email?.substringBefore('@') ?: "Kaunas Rider").take(100),
                    "email" to (user.email ?: "").take(150),
                    "preferredLanguage" to cleanLang,
                    "defaultMapLayer" to cleanLayer,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(data).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, "write", path, auth)
            Result.failure(e)
        }
    }

    companion object {
        fun deduplicatePlaces(places: List<SavedPlace>): List<SavedPlace> {
            val result = ArrayList<SavedPlace>(places.size)
            places.forEach { raw ->
                val p = com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(raw)
                val alreadyPresent = result.any { existing ->
                    if ((p.placeType == "HOME" || p.placeType == "WORK") && existing.placeType == p.placeType) {
                        true
                    } else {
                        com.example.domain.BilingualPlaceCatalog.matchesSamePlace(
                            aLat = existing.latitude,
                            aLon = existing.longitude,
                            aNameLt = existing.nameLt.ifBlank { existing.name },
                            aNameEn = existing.nameEn,
                            bLat = p.latitude,
                            bLon = p.longitude,
                            bNameLt = p.nameLt.ifBlank { p.name },
                            bNameEn = p.nameEn,
                        )
                    }
                }
                if (!alreadyPresent) {
                    result.add(p)
                }
            }
            return result
        }
    }
}

private fun SavedPlace.toEntity(userId: String): SavedPlaceEntity {
    val enriched = com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(this)
    val tsMs = (updatedAt ?: createdAt)?.toDate()?.time ?: System.currentTimeMillis()
    return SavedPlaceEntity(
        id = enriched.id,
        userId = userId,
        placeType = enriched.placeType,
        name = enriched.name,
        address = enriched.address,
        latitude = enriched.latitude,
        longitude = enriched.longitude,
        updatedAtEpochMs = tsMs,
        nameLt = enriched.nameLt,
        nameEn = enriched.nameEn,
    )
}

private fun SavedPlaceEntity.toModel(): SavedPlace {
    val ts = Timestamp(updatedAtEpochMs / 1000L, ((updatedAtEpochMs % 1000L) * 1_000_000L).toInt())
    return com.example.domain.BilingualPlaceCatalog.enrichSavedPlace(
        SavedPlace(
            id = id,
            userId = userId,
            placeType = placeType,
            name = name,
            address = address,
            latitude = latitude,
            longitude = longitude,
            createdAt = ts,
            updatedAt = ts,
            nameLt = nameLt,
            nameEn = nameEn,
        ),
    )
}
