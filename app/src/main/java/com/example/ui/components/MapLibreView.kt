package com.example.ui.components

import android.graphics.PointF
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.KaunasGoApplication
import com.example.data.model.KaunasSeedData
import com.example.data.model.LatLon
import com.example.data.model.LiveVehicle
import com.example.data.model.MapLayerType
import com.example.data.model.RoadAlertItem
import com.example.data.model.RoadAlertType
import com.example.data.model.TransitStop
import com.example.data.model.VehicleMode
import com.example.ui.theme.LavenderCanvas
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonSource

private const val STYLE_OPENFREEMAP_LIBERTY = "https://tiles.openfreemap.org/styles/liberty"

private fun buildRasterStyleJson(name: String, tileUrl: String, attribution: String): String {
    return """
    {
      "version": 8,
      "name": "$name",
      "sources": {
        "raster-tiles": {
          "type": "raster",
          "tiles": ["$tileUrl"],
          "tileSize": 256,
          "attribution": "$attribution",
          "maxzoom": 18
        }
      },
      "layers": [
        {
          "id": "simple-tiles",
          "type": "raster",
          "source": "raster-tiles",
          "minzoom": 0,
          "maxzoom": 22
        }
      ]
    }
    """.trimIndent()
}

private val STYLE_EOX_SATELLITE = buildRasterStyleJson(
    name = "EOX Cloudless",
    tileUrl = "https://tiles.maps.eox.at/wmts/1.0.0/s2cloudless-2023_3857/default/g/{z}/{y}/{x}.jpg",
    attribution = "EOxCloudless",
)

private val STYLE_OPENTOPO_TERRAIN = buildRasterStyleJson(
    name = "OpenTopoMap",
    tileUrl = "https://tile.opentopomap.org/{z}/{x}/{y}.png",
    attribution = "OpenTopoMap",
)

@Composable
fun rememberLifecycleMapView(): MapView? {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val initialized = remember { KaunasGoApplication.ensureMapLibreInitialized(context) }
    if (!initialized) return null

    val mapView = remember {
        runCatching {
            MapView(context).apply {
                onCreate(null)
                isClickable = true
                isFocusable = true
                isFocusableInTouchMode = true
            }
        }.getOrNull()
    } ?: return null

    DisposableEffect(lifecycleOwner, mapView) {
        var isStarted = false
        var isResumed = false

        fun syncToCurrentState() {
            val state = lifecycleOwner.lifecycle.currentState
            if (state.isAtLeast(Lifecycle.State.STARTED) && !isStarted) {
                mapView.onStart()
                isStarted = true
            }
            if (state.isAtLeast(Lifecycle.State.RESUMED) && !isResumed) {
                mapView.onResume()
                isResumed = true
            }
        }

        syncToCurrentState()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    if (!isStarted) {
                        mapView.onStart()
                        isStarted = true
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    if (!isStarted) {
                        mapView.onStart()
                        isStarted = true
                    }
                    if (!isResumed) {
                        mapView.onResume()
                        isResumed = true
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    if (isResumed) {
                        mapView.onPause()
                        isResumed = false
                    }
                }
                Lifecycle.Event.ON_STOP -> {
                    if (isResumed) {
                        mapView.onPause()
                        isResumed = false
                    }
                    if (isStarted) {
                        mapView.onStop()
                        isStarted = false
                    }
                }
                Lifecycle.Event.ON_DESTROY -> {
                    if (isResumed) {
                        mapView.onPause()
                        isResumed = false
                    }
                    if (isStarted) {
                        mapView.onStop()
                        isStarted = false
                    }
                    mapView.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (isResumed) {
                mapView.onPause()
            }
            if (isStarted) {
                mapView.onStop()
            }
            // Do not call mapView.onDestroy() here on Composable disposal so the shared MapView instance can be reused across screen navigation without crashing.
        }
    }
    return mapView
}

@Composable
fun KaunasMiniMapPreview(
    centerLat: Double,
    centerLon: Double,
    routePolylines: List<List<LatLon>>,
    markers: List<LatLon>,
    modifier: Modifier = Modifier,
    zoom: Double = 12.6,
) {
    val isPreviewOrTest = androidx.compose.ui.platform.LocalInspectionMode.current ||
        android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    if (isPreviewOrTest) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LavenderCanvas),
        )
        return
    }
    val mapView = rememberLifecycleMapView()
    if (mapView == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LavenderCanvas),
        )
        return
    }
    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }

    Box(modifier = modifier) {
        AndroidView(
            factory = {
                mapView.apply {
                    getMapAsync { map ->
                        mapRef = map
                        map.uiSettings.isAttributionEnabled = false
                        map.uiSettings.isLogoEnabled = false
                        map.uiSettings.setAllGesturesEnabled(false)
                        map.cameraPosition = CameraPosition.Builder()
                            .target(LatLng(centerLat, centerLon))
                            .zoom(zoom)
                            .build()
                        map.setStyle(Style.Builder().fromUri(STYLE_OPENFREEMAP_LIBERTY)) { style ->
                            ensurePreviewSourcesAndLayers(style, routePolylines, markers)
                        }
                    }
                }
            },
            update = {
                val map = mapRef ?: return@AndroidView
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(centerLat, centerLon))
                            .zoom(zoom)
                            .build(),
                    ),
                )
                map.getStyle { style ->
                    ensurePreviewSourcesAndLayers(style, routePolylines, markers)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun ensurePreviewSourcesAndLayers(
    style: Style,
    routePolylines: List<List<LatLon>>,
    markers: List<LatLon>,
) {
    val linesGeo = buildLinesGeoJson(routePolylines, "#8651CC")
    val pointsGeo = buildSimplePointsGeoJson(markers)

    val lineSrc = style.getSourceAs<GeoJsonSource>("preview-lines-src")
    if (lineSrc == null) {
        style.addSource(GeoJsonSource("preview-lines-src", linesGeo))
        style.addLayer(
            LineLayer("preview-lines-layer", "preview-lines-src").withProperties(
                PropertyFactory.lineColor("#8651CC"),
                PropertyFactory.lineWidth(4.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    } else {
        lineSrc.setGeoJson(linesGeo)
    }

    val ptSrc = style.getSourceAs<GeoJsonSource>("preview-pts-src")
    if (ptSrc == null) {
        style.addSource(GeoJsonSource("preview-pts-src", pointsGeo))
        style.addLayer(
            CircleLayer("preview-pts-layer", "preview-pts-src").withProperties(
                PropertyFactory.circleColor("#6335A8"),
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
        )
    } else {
        ptSrc.setGeoJson(pointsGeo)
    }
}

@Composable
fun KaunasLiveMapView(
    layerType: MapLayerType,
    seedData: KaunasSeedData?,
    vehicles: List<LiveVehicle>,
    alerts: List<RoadAlertItem>,
    showVehicles: Boolean,
    showStops: Boolean,
    showRoutes: Boolean,
    showEismo: Boolean,
    focusLatLon: LatLon?,
    userLatLon: LatLon?,
    retryTrigger: Int = 0,
    onLoadingStateChanged: (Boolean) -> Unit = {},
    onMapErrorChanged: (Boolean) -> Unit = {},
    onFocusConsumed: () -> Unit,
    onStopClicked: (TransitStop) -> Unit,
    onVehicleClicked: (LiveVehicle) -> Unit,
    onAlertClicked: (RoadAlertItem) -> Unit,
    onMapLocationTapped: (Double, Double) -> Unit = { _, _ -> },
    onMapReady: (MapLibreMap) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val isPreviewOrTest = androidx.compose.ui.platform.LocalInspectionMode.current ||
        android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)
    if (isPreviewOrTest) {
        LaunchedEffect(retryTrigger) {
            onLoadingStateChanged(false)
            onMapErrorChanged(false)
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LavenderCanvas),
        )
        return
    }
    val mapView = rememberLifecycleMapView()
    if (mapView == null) {
        LaunchedEffect(Unit) {
            onLoadingStateChanged(false)
            onMapErrorChanged(true)
        }
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(LavenderCanvas),
        )
        return
    }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var currentLayerApplied by remember { mutableStateOf<MapLayerType?>(null) }
    var lastRetryApplied by remember { mutableIntStateOf(retryTrigger) }
    var styleReady by remember { mutableStateOf(false) }

    val latestSeed by rememberUpdatedState(seedData)
    val latestVehicles by rememberUpdatedState(vehicles)
    val latestAlerts by rememberUpdatedState(alerts)
    val latestShowVehicles by rememberUpdatedState(showVehicles)
    val latestShowStops by rememberUpdatedState(showStops)
    val latestShowRoutes by rememberUpdatedState(showRoutes)
    val latestShowEismo by rememberUpdatedState(showEismo)
    val latestUserLatLon by rememberUpdatedState(userLatLon)
    val onStopCb by rememberUpdatedState(onStopClicked)
    val onVehicleCb by rememberUpdatedState(onVehicleClicked)
    val onAlertCb by rememberUpdatedState(onAlertClicked)
    val onMapTappedCb by rememberUpdatedState(onMapLocationTapped)
    val onLoadingCb by rememberUpdatedState(onLoadingStateChanged)
    val onErrorCb by rememberUpdatedState(onMapErrorChanged)

    // Watchdog timeout: if style takes >14s without loading, allow clean Retry UX instead of spinning forever
    LaunchedEffect(retryTrigger, layerType, styleReady) {
        if (!styleReady) {
            onLoadingCb(true)
            onErrorCb(false)
            delay(14_000L)
            if (!styleReady) {
                onLoadingCb(false)
                onErrorCb(true)
            }
        }
    }

    val onMapReadyCb by rememberUpdatedState(onMapReady)

    AndroidView(
        factory = {
            mapView.apply {
                addOnDidFailLoadingMapListener {
                    styleReady = false
                    onLoadingCb(false)
                    onErrorCb(true)
                }
                addOnDidFinishLoadingStyleListener {
                    styleReady = true
                    onLoadingCb(false)
                    onErrorCb(false)
                }
                addOnDidFinishLoadingMapListener {
                    styleReady = true
                    onLoadingCb(false)
                    onErrorCb(false)
                }

                getMapAsync { map ->
                    mapRef = map
                    onMapReadyCb(map)
                    map.uiSettings.apply {
                        isAttributionEnabled = false
                        isLogoEnabled = false
                        isZoomGesturesEnabled = true
                        isScrollGesturesEnabled = true
                        isRotateGesturesEnabled = true
                        isTiltGesturesEnabled = true
                        isDoubleTapGesturesEnabled = true
                        isQuickZoomGesturesEnabled = true
                    }
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(54.8985, 23.9036))
                        .zoom(12.8)
                        .build()

                    map.addOnMapClickListener { latLng ->
                        val screenPt: PointF = map.projection.toScreenLocation(latLng)
                        val vFeatures = map.queryRenderedFeatures(screenPt, "vehicles-layer")
                        if (vFeatures.isNotEmpty()) {
                            val id = vFeatures.first().getStringProperty("entityId")
                            latestVehicles.firstOrNull { it.entityId == id }?.let {
                                onVehicleCb(it)
                                return@addOnMapClickListener true
                            }
                        }
                        val eFeatures = map.queryRenderedFeatures(screenPt, "eismo-layer")
                        if (eFeatures.isNotEmpty()) {
                            val id = eFeatures.first().getStringProperty("alertId")
                            latestAlerts.firstOrNull { it.id == id }?.let {
                                onAlertCb(it)
                                return@addOnMapClickListener true
                            }
                        }
                        val sFeatures = map.queryRenderedFeatures(screenPt, "stops-layer")
                        if (sFeatures.isNotEmpty()) {
                            val id = sFeatures.first().getStringProperty("stopId")
                            latestSeed?.stopsById?.get(id)?.let {
                                onStopCb(it)
                                return@addOnMapClickListener true
                            }
                        }
                        // Fallback: snap to nearest stop within 120m or allow selecting arbitrary map spot
                        val nearest = latestSeed?.stops?.minByOrNull { stop ->
                            distanceMetersApprox(latLng.latitude, latLng.longitude, stop.latitude, stop.longitude)
                        }
                        if (nearest != null && distanceMetersApprox(latLng.latitude, latLng.longitude, nearest.latitude, nearest.longitude) <= 120.0) {
                            onStopCb(nearest)
                            return@addOnMapClickListener true
                        }
                        onMapTappedCb(latLng.latitude, latLng.longitude)
                        true
                    }

                    styleReady = false
                    onLoadingCb(true)
                    onErrorCb(false)
                    applyMapStyle(map, layerType) { style ->
                        currentLayerApplied = layerType
                        styleReady = true
                        onLoadingCb(false)
                        onErrorCb(false)
                        syncAllGeoJsonLayers(
                            style = style,
                            seedData = latestSeed,
                            vehicles = latestVehicles,
                            alerts = latestAlerts,
                            userLatLon = latestUserLatLon,
                            showVehicles = latestShowVehicles,
                            showStops = latestShowStops,
                            showRoutes = latestShowRoutes,
                            showEismo = latestShowEismo,
                        )
                    }
                }
            }
        },
        update = {
            val map = mapRef ?: return@AndroidView
            val needsReload = currentLayerApplied != layerType || lastRetryApplied != retryTrigger
            if (needsReload) {
                currentLayerApplied = layerType
                lastRetryApplied = retryTrigger
                styleReady = false
                onLoadingCb(true)
                onErrorCb(false)
                applyMapStyle(map, layerType) { style ->
                    styleReady = true
                    onLoadingCb(false)
                    onErrorCb(false)
                    syncAllGeoJsonLayers(
                        style = style,
                        seedData = seedData,
                        vehicles = vehicles,
                        alerts = alerts,
                        userLatLon = userLatLon,
                        showVehicles = showVehicles,
                        showStops = showStops,
                        showRoutes = showRoutes,
                        showEismo = showEismo,
                    )
                }
            } else {
                map.getStyle { style ->
                    syncAllGeoJsonLayers(
                        style = style,
                        seedData = seedData,
                        vehicles = vehicles,
                        alerts = alerts,
                        userLatLon = userLatLon,
                        showVehicles = showVehicles,
                        showStops = showStops,
                        showRoutes = showRoutes,
                        showEismo = showEismo,
                    )
                }
            }

            if (focusLatLon != null) {
                map.animateCamera(
                    CameraUpdateFactory.newCameraPosition(
                        CameraPosition.Builder()
                            .target(LatLng(focusLatLon.lat, focusLatLon.lon))
                            .zoom(14.5)
                            .build(),
                    ),
                )
                onFocusConsumed()
            }
        },
        modifier = modifier.fillMaxSize(),
    )
}

private fun distanceMetersApprox(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
        kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
        kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
    return 6371000.0 * 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
}

private fun applyMapStyle(
    map: MapLibreMap,
    layerType: MapLayerType,
    onLoaded: (Style) -> Unit,
) {
    val builder = when (layerType) {
        MapLayerType.NORMAL -> Style.Builder().fromUri(STYLE_OPENFREEMAP_LIBERTY)
        MapLayerType.SATELLITE -> Style.Builder().fromJson(STYLE_EOX_SATELLITE)
        MapLayerType.TERRAIN -> Style.Builder().fromJson(STYLE_OPENTOPO_TERRAIN)
    }
    map.setStyle(builder, onLoaded)
}

private fun syncAllGeoJsonLayers(
    style: Style,
    seedData: KaunasSeedData?,
    vehicles: List<LiveVehicle>,
    alerts: List<RoadAlertItem>,
    userLatLon: LatLon?,
    showVehicles: Boolean,
    showStops: Boolean,
    showRoutes: Boolean,
    showEismo: Boolean,
) {
    val routeLinesGeo = buildSeedRoutesGeoJson(seedData)
    val routesSrc = style.getSourceAs<GeoJsonSource>("routes-src")
    if (routesSrc == null) {
        style.addSource(GeoJsonSource("routes-src", routeLinesGeo))
        style.addLayer(
            LineLayer("routes-layer", "routes-src").withProperties(
                PropertyFactory.lineColor(Expression.get("color")),
                PropertyFactory.lineWidth(2.2f),
                PropertyFactory.lineOpacity(0.55f),
                PropertyFactory.visibility(if (showRoutes) Property.VISIBLE else Property.NONE),
            ),
        )
    } else {
        routesSrc.setGeoJson(routeLinesGeo)
        style.getLayer("routes-layer")?.setProperties(
            PropertyFactory.visibility(if (showRoutes) Property.VISIBLE else Property.NONE),
        )
    }

    val stopsGeo = buildStopsGeoJson(seedData?.stops.orEmpty())
    val stopsSrc = style.getSourceAs<GeoJsonSource>("stops-src")
    if (stopsSrc == null) {
        style.addSource(GeoJsonSource("stops-src", stopsGeo))
        style.addLayer(
            CircleLayer("stops-layer", "stops-src").withProperties(
                PropertyFactory.circleColor("#6335A8"),
                PropertyFactory.circleRadius(4.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(1.4f),
                PropertyFactory.visibility(if (showStops) Property.VISIBLE else Property.NONE),
            ),
        )
    } else {
        stopsSrc.setGeoJson(stopsGeo)
        style.getLayer("stops-layer")?.setProperties(
            PropertyFactory.visibility(if (showStops) Property.VISIBLE else Property.NONE),
        )
    }

    val eismoLinesGeo = buildRestrictionLinesGeoJson(alerts)
    val eismoLinesSrc = style.getSourceAs<GeoJsonSource>("eismo-lines-src")
    if (eismoLinesSrc == null) {
        style.addSource(GeoJsonSource("eismo-lines-src", eismoLinesGeo))
        style.addLayer(
            LineLayer("eismo-lines-layer", "eismo-lines-src").withProperties(
                PropertyFactory.lineColor("#EE6C5B"),
                PropertyFactory.lineWidth(4.0f),
                PropertyFactory.visibility(if (showEismo) Property.VISIBLE else Property.NONE),
            ),
        )
    } else {
        eismoLinesSrc.setGeoJson(eismoLinesGeo)
        style.getLayer("eismo-lines-layer")?.setProperties(
            PropertyFactory.visibility(if (showEismo) Property.VISIBLE else Property.NONE),
        )
    }

    val eismoPtsGeo = buildAlertsGeoJson(alerts)
    val eismoSrc = style.getSourceAs<GeoJsonSource>("eismo-src")
    if (eismoSrc == null) {
        style.addSource(GeoJsonSource("eismo-src", eismoPtsGeo))
        style.addLayer(
            CircleLayer("eismo-layer", "eismo-src").withProperties(
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.0f),
                PropertyFactory.visibility(if (showEismo) Property.VISIBLE else Property.NONE),
            ),
        )
    } else {
        eismoSrc.setGeoJson(eismoPtsGeo)
        style.getLayer("eismo-layer")?.setProperties(
            PropertyFactory.visibility(if (showEismo) Property.VISIBLE else Property.NONE),
        )
    }

    val vehiclesGeo = buildVehiclesGeoJson(vehicles)
    val vehiclesSrc = style.getSourceAs<GeoJsonSource>("vehicles-src")
    if (vehiclesSrc == null) {
        style.addSource(GeoJsonSource("vehicles-src", vehiclesGeo))
        style.addLayer(
            CircleLayer("vehicles-layer", "vehicles-src").withProperties(
                PropertyFactory.circleColor(Expression.get("color")),
                PropertyFactory.circleRadius(10.5f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(2.5f),
                PropertyFactory.visibility(if (showVehicles) Property.VISIBLE else Property.NONE),
            ),
        )
        style.addLayer(
            SymbolLayer("vehicles-label-layer", "vehicles-src").withProperties(
                PropertyFactory.textField(Expression.get("shortName")),
                PropertyFactory.textSize(10.5f),
                PropertyFactory.textColor("#FFFFFF"),
                PropertyFactory.textAllowOverlap(true),
                PropertyFactory.textIgnorePlacement(true),
                PropertyFactory.visibility(if (showVehicles) Property.VISIBLE else Property.NONE),
            ),
        )
    } else {
        vehiclesSrc.setGeoJson(vehiclesGeo)
        val vis = if (showVehicles) Property.VISIBLE else Property.NONE
        style.getLayer("vehicles-layer")?.setProperties(PropertyFactory.visibility(vis))
        style.getLayer("vehicles-label-layer")?.setProperties(PropertyFactory.visibility(vis))
    }

    val userGeo = buildSimplePointsGeoJson(listOfNotNull(userLatLon))
    val userSrc = style.getSourceAs<GeoJsonSource>("user-loc-src")
    if (userSrc == null) {
        style.addSource(GeoJsonSource("user-loc-src", userGeo))
        style.addLayer(
            CircleLayer("user-loc-layer", "user-loc-src").withProperties(
                PropertyFactory.circleColor("#8651CC"),
                PropertyFactory.circleRadius(8f),
                PropertyFactory.circleStrokeColor("#FFFFFF"),
                PropertyFactory.circleStrokeWidth(3f),
            ),
        )
    } else {
        userSrc.setGeoJson(userGeo)
    }
}

private fun buildLinesGeoJson(lines: List<List<LatLon>>, colorHex: String): String {
    val features = JSONArray()
    lines.forEach { pts ->
        if (pts.size < 2) return@forEach
        val coords = JSONArray()
        pts.forEach { p -> coords.put(JSONArray().apply { put(p.lon); put(p.lat) }) }
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put("properties", JSONObject().put("color", colorHex))
                put("geometry", JSONObject().apply {
                    put("type", "LineString")
                    put("coordinates", coords)
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildSimplePointsGeoJson(points: List<LatLon>): String {
    val features = JSONArray()
    points.forEach { p ->
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put("properties", JSONObject())
                put("geometry", JSONObject().apply {
                    put("type", "Point")
                    put("coordinates", JSONArray().apply { put(p.lon); put(p.lat) })
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildSeedRoutesGeoJson(seed: KaunasSeedData?): String {
    if (seed == null) return """{"type":"FeatureCollection","features":[]}"""
    val features = JSONArray()
    seed.patterns.take(45).forEach { pattern ->
        val shape = seed.shapes[pattern.shapeId] ?: return@forEach
        if (shape.size < 2) return@forEach
        val route = seed.routesById[pattern.routeId]
        val color = if (route?.mode == VehicleMode.TROLLEYBUS) "#34B883" else "#48A8E8"
        val coords = JSONArray()
        shape.forEachIndexed { i, p ->
            if (i % 2 == 0 || i == shape.lastIndex) {
                coords.put(JSONArray().apply { put(p.lon); put(p.lat) })
            }
        }
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put("properties", JSONObject().put("color", color))
                put("geometry", JSONObject().apply {
                    put("type", "LineString")
                    put("coordinates", coords)
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildStopsGeoJson(stops: List<TransitStop>): String {
    val features = JSONArray()
    stops.forEach { s ->
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put("properties", JSONObject().put("stopId", s.stopId).put("name", s.name))
                put("geometry", JSONObject().apply {
                    put("type", "Point")
                    put("coordinates", JSONArray().apply { put(s.longitude); put(s.latitude) })
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildVehiclesGeoJson(vehicles: List<LiveVehicle>): String {
    val features = JSONArray()
    vehicles.forEach { v ->
        val color = if (v.mode == VehicleMode.TROLLEYBUS) "#34B883" else "#48A8E8"
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put(
                    "properties",
                    JSONObject()
                        .put("entityId", v.entityId)
                        .put("shortName", v.routeShortName.take(4))
                        .put("color", color),
                )
                put("geometry", JSONObject().apply {
                    put("type", "Point")
                    put("coordinates", JSONArray().apply { put(v.longitude); put(v.latitude) })
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildAlertsGeoJson(alerts: List<RoadAlertItem>): String {
    val features = JSONArray()
    alerts.forEach { a ->
        val color = when (a.type) {
            RoadAlertType.RESTRICTION -> "#EE6C5B"
            RoadAlertType.WEATHER_STATION -> "#F29D38"
            RoadAlertType.METEO_FORECAST -> "#8651CC"
            RoadAlertType.TRANSIT_DELAY -> "#48A8E8"
        }
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put(
                    "properties",
                    JSONObject()
                        .put("alertId", a.id)
                        .put("color", color),
                )
                put("geometry", JSONObject().apply {
                    put("type", "Point")
                    put("coordinates", JSONArray().apply { put(a.longitude); put(a.latitude) })
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}

private fun buildRestrictionLinesGeoJson(alerts: List<RoadAlertItem>): String {
    val features = JSONArray()
    alerts.filter { it.polylinePoints.size >= 2 }.forEach { a ->
        val coords = JSONArray()
        a.polylinePoints.forEach { p -> coords.put(JSONArray().apply { put(p.lon); put(p.lat) }) }
        features.put(
            JSONObject().apply {
                put("type", "Feature")
                put("properties", JSONObject().put("alertId", a.id))
                put("geometry", JSONObject().apply {
                    put("type", "LineString")
                    put("coordinates", coords)
                })
            },
        )
    }
    return JSONObject().put("type", "FeatureCollection").put("features", features).toString()
}
