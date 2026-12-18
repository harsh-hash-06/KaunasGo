package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface StopDao {
    @Query("SELECT * FROM stops ORDER BY name ASC")
    fun observeAllStops(): Flow<List<StopEntity>>

    @Query("SELECT * FROM stops WHERE LOWER(name) LIKE '%' || LOWER(:query) || '%' ORDER BY name ASC LIMIT 40")
    fun searchStops(query: String): Flow<List<StopEntity>>

    @Query("SELECT COUNT(*) FROM stops")
    suspend fun countStops(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(stops: List<StopEntity>)
}

@Dao
interface RouteDao {
    @Query("SELECT * FROM routes ORDER BY shortName ASC")
    fun observeAllRoutes(): Flow<List<RouteEntity>>

    @Query("SELECT COUNT(*) FROM routes")
    suspend fun countRoutes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(routes: List<RouteEntity>)
}

@Dao
interface RecentSearchDao {
    @Query("SELECT * FROM recent_searches ORDER BY lastUsedEpochMs DESC LIMIT 12")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(search: RecentSearchEntity)
}

@Dao
interface SavedPlaceDao {
    @Query("SELECT * FROM saved_places WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    fun observeSavedPlaces(userId: String): Flow<List<SavedPlaceEntity>>

    @Query("SELECT * FROM saved_places WHERE userId = :userId ORDER BY updatedAtEpochMs DESC")
    suspend fun getSavedPlacesOnce(userId: String): List<SavedPlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(place: SavedPlaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(places: List<SavedPlaceEntity>)

    @Query("DELETE FROM saved_places WHERE userId = :userId AND id = :id")
    suspend fun deleteById(userId: String, id: String)
}
