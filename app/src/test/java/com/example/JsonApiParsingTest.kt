package com.example

import com.example.data.model.EismoRestrictionDto
import com.example.data.model.EismoWeatherStationDto
import com.example.data.model.MeteoForecastDto
import com.example.data.model.RoadAlertType
import com.example.data.model.TransitRoute
import com.example.data.model.VehicleMode
import com.example.data.model.VisiStopUpdateDto
import com.example.data.model.VisiVehicleDto
import com.example.data.remote.TransitRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JsonApiParsingTest {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Test
    fun parseEismoWeatherAndRestrictionJson_extractsCoordinatesAndAlerts() {
        val weatherJson = """
            [
              {
                "id": "104",
                "irenginys": "Kaunas A1",
                "numeris": "A1",
                "pavadinimas": "Vilnius-Kaunas-Klaipeda",
                "oro_temperatura": "-2.4",
                "dangos_temperatura": "-3.1",
                "krituliu_tipas": "Sausa",
                "matomumas": "2000",
                "kelio_danga": "Slidi",
                "vejo_greitis_vidut": "4.2",
                "lat": "54.9372",
                "lng": "23.9525",
                "surinkimo_data": "2026-12-17 12:00:00",
                "surinkimo_data_unix": 1765972800,
                "perspejimai": ["Slidu"]
              }
            ]
        """.trimIndent()

        val restrictionJson = """
            [
              {
                "_id": "res_1",
                "type": "HAZARD",
                "subtype": "ROAD_WORK",
                "shortDescription": "Kelio darbai Savanoriu pr.",
                "description": "Eismo juostos susiaurejimas",
                "startTime": "2026-12-17T08:00:00Z",
                "endTime": "2026-12-18T18:00:00Z",
                "location": {
                  "polyline": "54.9112 23.9310 54.9125 23.9340",
                  "direction": "BOTH"
                },
                "source": "EismoInfo"
              }
            ]
        """.trimIndent()

        val weatherType = Types.newParameterizedType(List::class.java, EismoWeatherStationDto::class.java)
        val weatherList = moshi.adapter<List<EismoWeatherStationDto>>(weatherType).fromJson(weatherJson)!!

        val restrictionType = Types.newParameterizedType(List::class.java, EismoRestrictionDto::class.java)
        val restrictionList = moshi.adapter<List<EismoRestrictionDto>>(restrictionType).fromJson(restrictionJson)!!

        val alerts = TransitRepository.buildAlertItems(weatherList, restrictionList, null)
        assertEquals(2, alerts.size)

        val weather = alerts.first { it.type == RoadAlertType.WEATHER_STATION }
        assertEquals("Kaunas A1", weather.title)
        assertTrue(weather.latitude in 53.8..56.5)
        assertTrue(weather.longitude in 20.8..26.9)
        assertEquals("-2.4", weather.airTempC)

        val restriction = alerts.first { it.type == RoadAlertType.RESTRICTION }
        assertEquals("Kelio darbai Savanoriu pr.", restriction.title)
        assertEquals(2, restriction.polylinePoints.size)
        assertEquals(54.9112, restriction.polylinePoints[0].lat, 0.0001)
    }

    @Test
    fun parseVisiMarsrutaiVehiclesAndStopUpdates_matchesKaunasRoutes() {
        val vehiclesJson = """
            [
              {
                "entityid": "e1",
                "vehicleid": "v101",
                "label": "62_Troleibusai 5",
                "licenseplate": "KAU501",
                "routeid": "62_10212",
                "tripid": "62_T5-04-1",
                "stopid": "62_2549",
                "latitude": 54.8989,
                "longitude": 23.8856,
                "bearing": 120.0,
                "speed": 10.0,
                "timestamp": 1765972800
              },
              {
                "entityid": "e2",
                "vehicleid": "v999",
                "label": "Vilnius Bus 1G",
                "licenseplate": "VLN111",
                "routeid": "10_1",
                "stopid": "10_1",
                "latitude": 54.6872,
                "longitude": 25.2797
              }
            ]
        """.trimIndent()

        val updatesJson = """
            [
              {
                "entityid": "e1",
                "stopid": "62_2549",
                "arrdelay": 95,
                "dptdelay": 100
              }
            ]
        """.trimIndent()

        val vType = Types.newParameterizedType(List::class.java, VisiVehicleDto::class.java)
        val vehiclesDto = moshi.adapter<List<VisiVehicleDto>>(vType).fromJson(vehiclesJson)!!

        val uType = Types.newParameterizedType(List::class.java, VisiStopUpdateDto::class.java)
        val updatesDto = moshi.adapter<List<VisiStopUpdateDto>>(uType).fromJson(updatesJson)!!
        val updatesMap = updatesDto.associateBy { "${it.entityId}_${it.stopId}" }

        val routes = mapOf(
            "62_10212" to TransitRoute("62_10212", "5", "Petrašiūnai - Kėdainių g.", VehicleMode.TROLLEYBUS, "008000"),
        )

        val mapped = TransitRepository.mapVehicles(vehiclesDto, routes, updatesMap)
        assertEquals(1, mapped.size)
        assertEquals("5", mapped[0].routeShortName)
        assertEquals(VehicleMode.TROLLEYBUS, mapped[0].mode)
        assertEquals(95, mapped[0].delaySeconds)
        assertEquals(36.0, mapped[0].speedKmh, 0.1)
    }

    @Test
    fun parseMeteoFallbackJson_extractsKaunasForecast() {
        val meteoJson = """
            {
              "place": {
                "code": "kaunas",
                "name": "Kaunas",
                "coordinates": { "latitude": 54.8985, "longitude": 23.9036 }
              },
              "forecastTimestamps": [
                {
                  "forecastTimeUtc": "2026-12-17 12:00:00",
                  "airTemperature": 1.5,
                  "feelsLikeTemperature": -2.0,
                  "windSpeed": 5.0,
                  "totalPrecipitation": 0.0,
                  "conditionCode": "cloudy",
                  "condition": "Debesuota"
                }
              ]
            }
        """.trimIndent()

        val forecast = moshi.adapter(MeteoForecastDto::class.java).fromJson(meteoJson)!!
        val alerts = TransitRepository.buildAlertItems(emptyList(), emptyList(), forecast)
        assertEquals(1, alerts.size)
        assertEquals(RoadAlertType.METEO_FORECAST, alerts[0].type)
        assertEquals("Kaunas", alerts[0].title)
    }
}
