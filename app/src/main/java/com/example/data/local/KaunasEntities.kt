package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "stops")
data class StopEntity(
    @PrimaryKey val stopId: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey val routeId: String,
    val shortName: String,
    val longName: String,
    val routeType: Int,
    val colorHex: String,
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val stopId: String,
    val name: String,
    val subtitle: String,
    val latitude: Double,
    val longitude: Double,
    val lastUsedEpochMs: Long,
)

@Entity(tableName = "saved_places")
data class SavedPlaceEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val placeType: String,
    val name: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val updatedAtEpochMs: Long,
    val nameLt: String = "",
    val nameEn: String = "",
)
