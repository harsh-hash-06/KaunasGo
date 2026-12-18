package com.example.ui.search

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firestore.SavedPlace
import com.example.data.model.JourneyTimeMode
import com.example.data.model.LatLon
import com.example.data.model.PlaceLocation
import com.example.domain.KaunasJourneyPlanner
import com.example.ui.components.KaunasMiniMapPreview
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SoftGrey
import com.example.ui.theme.SurfaceWhite

@Composable
fun JourneySearchScreen(
    origin: PlaceLocation,
    destination: PlaceLocation?,
    timeMode: JourneyTimeMode,
    offsetMinutes: Int,
    savedPlaces: List<SavedPlace>,
    onOpenMap: () -> Unit,
    onPickOrigin: () -> Unit,
    onPickDestination: () -> Unit,
    onClearDestination: () -> Unit,
    onSwapLocations: () -> Unit,
    onSelectSavedPlace: (SavedPlace) -> Unit,
    onSelectTimeMode: (JourneyTimeMode) -> Unit,
    onSelectOffsetMinutes: (Int) -> Unit,
    onPlanJourney: () -> Unit,
    onOpenFavourites: () -> Unit,
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
    var showSavedPlaces by remember { mutableStateOf(false) }
    var showMissingDestNotice by remember { mutableStateOf(false) }

    val nowLabelTime = remember(offsetMinutes) {
        val base = KaunasJourneyPlanner.currentMinutesOfDay()
        KaunasJourneyPlanner.formatMinutes(base)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LavenderCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top Map Preview card with Origin + Destination pin badges and OPEN MAP pill
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = DeepPurple.copy(alpha = 0.14f),
                        spotColor = DeepPurple.copy(alpha = 0.14f),
                    ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    val markers = listOfNotNull(
                        LatLon(origin.latitude, origin.longitude),
                        destination?.let { LatLon(it.latitude, it.longitude) },
                    )
                    val previewLines = if (destination != null) {
                        listOf(
                            listOf(
                                LatLon(origin.latitude, origin.longitude),
                                LatLon(destination.latitude, destination.longitude),
                            ),
                        )
                    } else {
                        emptyList()
                    }
                    val centerLat = if (destination != null) {
                        (origin.latitude + destination.latitude) / 2.0
                    } else {
                        origin.latitude
                    }
                    val centerLon = if (destination != null) {
                        (origin.longitude + destination.longitude) / 2.0
                    } else {
                        origin.longitude
                    }

                    KaunasMiniMapPreview(
                        centerLat = centerLat,
                        centerLon = centerLon,
                        routePolylines = previewLines,
                        markers = markers,
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Floating origin pin badge matching reference top purple pill
                    Surface(
                        color = PrimaryPurple,
                        shape = RoundedCornerShape(999.dp),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Place,
                                contentDescription = null,
                                tint = SurfaceWhite,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = origin.displayName(languageCode),
                                style = MaterialTheme.typography.labelMedium,
                                color = SurfaceWhite,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Destination pin badge when set
                    if (destination != null) {
                        Surface(
                            color = SurfaceWhite.copy(alpha = 0.94f),
                            shape = RoundedCornerShape(999.dp),
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(CharcoalText),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = destination.displayName(languageCode),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CharcoalText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    // Open Map dark pill at bottom right
                    Button(
                        onClick = onOpenMap,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CharcoalText,
                            contentColor = SurfaceWhite,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .height(48.dp)
                            .testTag("open_map_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Map,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.search_open_map),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // Origin / Destination white card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 8.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = DeepPurple.copy(alpha = 0.12f),
                        spotColor = DeepPurple.copy(alpha = 0.12f),
                    ),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Solid black dot -> dotted line -> hollow ring connector
                        Canvas(
                            modifier = Modifier
                                .width(18.dp)
                                .height(86.dp),
                        ) {
                            val cx = size.width / 2f
                            drawCircle(color = CharcoalText, radius = 5.dp.toPx(), center = Offset(cx, 12.dp.toPx()))
                            drawLine(
                                color = MutedSlate.copy(alpha = 0.55f),
                                start = Offset(cx, 20.dp.toPx()),
                                end = Offset(cx, size.height - 20.dp.toPx()),
                                strokeWidth = 2.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f),
                            )
                            drawCircle(
                                color = CharcoalText,
                                radius = 5.dp.toPx(),
                                center = Offset(cx, size.height - 12.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx()),
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            // Origin row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onPickOrigin)
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("origin_selector"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.search_origin_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSlate,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = origin.displayName(languageCode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CharcoalText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            HorizontalDivider(color = HairlineDivider)

                            // Destination row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        showMissingDestNotice = false
                                        onPickDestination()
                                    }
                                    .padding(vertical = 8.dp, horizontal = 4.dp)
                                    .testTag("destination_selector"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.search_destination_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MutedSlate,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = destination?.displayName(languageCode) ?: stringResource(R.string.search_choose_destination),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (destination != null) CharcoalText else MutedSlate,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Action icon column: Soft-grey rounded-square badges inside 48dp IconButtons
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(
                                onClick = onClearDestination,
                                modifier = Modifier.testTag("clear_destination_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SoftGrey),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = stringResource(R.string.search_clear_cd),
                                        tint = MutedSlate,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            IconButton(
                                onClick = onSwapLocations,
                                modifier = Modifier.testTag("swap_locations_button"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(LavenderCanvas),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = stringResource(R.string.search_swap_cd),
                                        tint = PrimaryPurple,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Saved places expandable row
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showSavedPlaces = !showSavedPlaces }
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("saved_places_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.search_saved_places),
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryPurple,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (showSavedPlaces) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = PrimaryPurple,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    AnimatedVisibility(visible = showSavedPlaces) {
                        Column(modifier = Modifier.padding(top = 4.dp)) {
                            if (savedPlaces.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.search_no_saved_places),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlate,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    savedPlaces.forEach { place ->
                                        val icon = when (place.placeType) {
                                            "HOME" -> Icons.Filled.Home
                                            "WORK" -> Icons.Filled.Work
                                            else -> Icons.Filled.Place
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SoftGrey,
                                            border = BorderStroke(1.dp, HairlineDivider),
                                            modifier = Modifier
                                                .height(48.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { onSelectSavedPlace(place) },
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 14.dp),
                                            ) {
                                                Icon(icon, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(place.displayName(languageCode), style = MaterialTheme.typography.labelMedium, color = CharcoalText)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // SoftGrey Departure / Arrival + time offset card matching Screen 1
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = SoftGrey,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TimeModeRadioLabel(
                            label = stringResource(R.string.search_departure),
                            selected = timeMode == JourneyTimeMode.DEPARTURE,
                            onClick = { onSelectTimeMode(JourneyTimeMode.DEPARTURE) },
                            tag = "time_mode_departure",
                        )
                        TimeModeRadioLabel(
                            label = stringResource(R.string.search_arrival),
                            selected = timeMode == JourneyTimeMode.ARRIVAL,
                            onClick = { onSelectTimeMode(JourneyTimeMode.ARRIVAL) },
                            tag = "time_mode_arrival",
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = SurfaceWhite,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp),
                            ) {
                                Text(
                                    text = nowLabelTime,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MutedSlate,
                                )
                            }
                        }

                        val offsets = listOf(
                            0 to stringResource(R.string.search_now),
                            5 to stringResource(R.string.search_plus_5m),
                            10 to stringResource(R.string.search_plus_10m),
                            15 to stringResource(R.string.search_plus_15m),
                        )
                        offsets.forEach { (min, label) ->
                            val selected = offsetMinutes == min
                            Surface(
                                color = if (selected) AlertCoral else SurfaceWhite,
                                shape = RoundedCornerShape(999.dp),
                                shadowElevation = if (selected) 4.dp else 0.dp,
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { onSelectOffsetMinutes(min) }
                                    .testTag("offset_chip_$min"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) SurfaceWhite else CharcoalText,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (showMissingDestNotice) {
                Text(
                    text = stringResource(R.string.search_select_destination_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlertCoral,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }

            // Bottom Action Row: Prominent gradient-purple Plan Journey + Favourites pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(54.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(999.dp),
                            ambientColor = DeepPurple.copy(alpha = 0.28f),
                            spotColor = DeepPurple.copy(alpha = 0.28f),
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.linearGradient(listOf(PrimaryPurple, DeepPurple)))
                        .clickable {
                            if (destination == null) {
                                showMissingDestNotice = true
                            } else {
                                showMissingDestNotice = false
                                onPlanJourney()
                            }
                        }
                        .testTag("plan_journey_button"),
                    color = androidx.compose.ui.graphics.Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarToday,
                            contentDescription = null,
                            tint = SurfaceWhite,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.search_plan_journey),
                            style = MaterialTheme.typography.labelLarge,
                            color = SurfaceWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Button(
                    onClick = onOpenFavourites,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CharcoalText,
                        contentColor = SurfaceWhite,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("search_favourites_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.search_favourites),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeModeRadioLabel(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp)
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (selected) DeepPurple else MutedSlate.copy(alpha = 0.4f)),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) CharcoalText else MutedSlate,
        )
    }
}
