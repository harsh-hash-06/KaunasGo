package com.example.data.remote

import com.example.data.model.BackendAlertsResponseDto
import com.example.data.model.BackendPlanRequestDto
import com.example.data.model.BackendPlanResponseDto
import com.example.data.model.BackendVehiclesResponseDto
import com.example.data.model.EismoRestrictionDto
import com.example.data.model.EismoWeatherStationDto
import com.example.data.model.MeteoForecastDto
import com.example.data.model.VisiStopUpdateDto
import com.example.data.model.VisiVehicleDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

interface TransitApiService {

    @GET("https://www.visimarsrutai.lt/gtfs-realtime/vehicle_positions.json")
    suspend fun getDirectVehiclePositions(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null,
    ): Response<List<VisiVehicleDto>>

    @GET("https://www.visimarsrutai.lt/gtfs-realtime/trip_updates_stoptimeupdates.json")
    suspend fun getDirectStopTimeUpdates(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null,
    ): Response<List<VisiStopUpdateDto>>

    @GET("https://eismoinfo.lt/weather-conditions-service")
    suspend fun getDirectEismoWeather(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null,
    ): Response<List<EismoWeatherStationDto>>

    @GET("https://restrictions.eismoinfo.lt")
    suspend fun getDirectEismoRestrictions(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null,
    ): Response<List<EismoRestrictionDto>>

    @GET("https://api.meteo.lt/v1/places/kaunas/forecasts/long-term")
    suspend fun getDirectMeteoKaunas(
        @Header("If-None-Match") ifNoneMatch: String? = null,
        @Header("If-Modified-Since") ifModifiedSince: String? = null,
    ): Response<MeteoForecastDto>

    // Optional Oracle Always Free / Docker OTP2 + Cache Proxy endpoints
    @GET("v1/realtime/vehicles")
    suspend fun getProxyVehicles(
        @Query("mode") mode: String = "ALL",
    ): BackendVehiclesResponseDto

    @GET("v1/realtime/alerts")
    suspend fun getProxyAlerts(): BackendAlertsResponseDto

    @POST("v1/plan")
    suspend fun planViaProxy(@Body request: BackendPlanRequestDto): BackendPlanResponseDto
}
