package com.example.ui.details

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.JourneyLeg
import com.example.data.model.JourneyOption
import com.example.data.model.LegMode
import com.example.data.model.PlaceLocation
import com.example.ui.components.KaunasMiniMapPreview
import com.example.ui.theme.BusBlue
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TrolleyGreen
import com.example.ui.theme.WalkPurple

@Composable
fun JourneyDetailsScreen(
    origin: PlaceLocation,
    destination: PlaceLocation?,
    option: JourneyOption?,
    isSaved: Boolean,
    onBack: () -> Unit,
    onEditRoute: () -> Unit,
    onSaveJourney: () -> Unit,
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LavenderCanvas),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (option == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.results_empty), color = MutedSlate)
            }
            return@Box
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("details_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.picker_back_cd),
                        tint = CharcoalText,
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onSaveJourney,
                        modifier = Modifier.testTag("details_save_button"),
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = stringResource(R.string.results_save_favourite),
                            tint = PrimaryPurple,
                        )
                    }
                    TextButton(onClick = onEditRoute) {
                        Text(
                            text = stringResource(R.string.results_edit_route),
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryPurple,
                        )
                    }
                }
            }

            // Header Origin/Dest + Leaves at
            Column(modifier = Modifier.padding(horizontal = 6.dp)) {
                Text(
                    text = "${origin.displayName(languageCode)}  →  ${destination?.displayName(languageCode).orEmpty()}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalText,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.results_leaves_at, option.leavesAtText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PrimaryPurple,
                    )
                    Text(
                        text = stringResource(R.string.results_arrives_at, option.arrivesAtText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Route polyline mini map
            val polylines = option.legs.mapNotNull { leg ->
                leg.polylinePoints.takeIf { it.size >= 2 }
            }
            val markers = listOfNotNull(
                polylines.firstOrNull()?.firstOrNull(),
                polylines.lastOrNull()?.lastOrNull(),
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 4.dp,
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(145.dp),
            ) {
                KaunasMiniMapPreview(
                    centerLat = origin.latitude,
                    centerLon = origin.longitude,
                    routePolylines = polylines,
                    markers = markers,
                    zoom = 12.2,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // White step-by-step vertical rail sheet matching Screen 3
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = SurfaceWhite,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // START node
                    TimelineNodeRow(
                        dotColor = PrimaryPurple,
                        hollow = false,
                        dashedLineBelow = true,
                        lineColor = MutedSlate.copy(alpha = 0.45f),
                    ) {
                        Text(
                            text = stringResource(R.string.details_start),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate,
                        )
                        Text(
                            text = origin.displayName(languageCode),
                            style = MaterialTheme.typography.titleLarge,
                            color = CharcoalText,
                        )
                    }

                    option.legs.forEachIndexed { idx, leg ->
                        TimelineLegBlock(
                            leg = leg,
                            isLast = idx == option.legs.lastIndex,
                        )
                    }

                    // DESTINATION node
                    TimelineNodeRow(
                        dotColor = PrimaryPurple,
                        hollow = true,
                        dashedLineBelow = false,
                        lineColor = Color.Transparent,
                    ) {
                        Text(
                            text = stringResource(R.string.details_destination),
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate,
                        )
                        Text(
                            text = destination?.displayName(languageCode).orEmpty(),
                            style = MaterialTheme.typography.titleLarge,
                            color = CharcoalText,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun TimelineNodeRow(
    dotColor: Color,
    hollow: Boolean,
    dashedLineBelow: Boolean,
    lineColor: Color,
    content: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier.width(38.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Canvas(
                modifier = Modifier
                    .width(24.dp)
                    .height(52.dp),
            ) {
                val cx = size.width / 2f
                val cy = 12.dp.toPx()
                if (hollow) {
                    drawCircle(color = SurfaceWhite, radius = 6.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(
                        color = dotColor,
                        radius = 6.dp.toPx(),
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                } else {
                    drawCircle(color = dotColor, radius = 6.dp.toPx(), center = Offset(cx, cy))
                }
                if (dashedLineBelow) {
                    drawLine(
                        color = lineColor,
                        start = Offset(cx, cy + 9.dp.toPx()),
                        end = Offset(cx, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f).padding(bottom = 12.dp)) {
            content()
        }
    }
}

@Composable
private fun TimelineLegBlock(
    leg: JourneyLeg,
    isLast: Boolean,
) {
    if (leg.mode == LegMode.WALK) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.width(38.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.DirectionsWalk,
                    contentDescription = null,
                    tint = WalkPurple,
                    modifier = Modifier.size(20.dp),
                )
                Canvas(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp),
                ) {
                    drawLine(
                        color = MutedSlate.copy(alpha = 0.45f),
                        start = Offset(size.width / 2f, 2.dp.toPx()),
                        end = Offset(size.width / 2f, size.height),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.details_walk_meters, leg.walkMeters),
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalText,
                )
                Text(
                    text = "${stringResource(R.string.details_about_min, leg.durationMin)} • ${stringResource(R.string.details_walk_estimate_tag)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                )
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = HairlineDivider)
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    } else {
        val accentColor = if (leg.mode == LegMode.TROLLEYBUS) TrolleyGreen else BusBlue
        val modeIcon = if (leg.mode == LegMode.TROLLEYBUS) Icons.Filled.ElectricBolt else Icons.Filled.DirectionsBus
        val stopTypeRes = if (leg.mode == LegMode.TROLLEYBUS) R.string.details_trolley_stop else R.string.details_bus_stop
        val lineLabel = if (leg.mode == LegMode.TROLLEYBUS) {
            stringResource(R.string.details_trolley_line, leg.lineShortName)
        } else {
            stringResource(R.string.details_bus_line, leg.lineShortName)
        }

        // Boarding stop + active transit rail + pill
        Row(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.width(38.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawCircle(color = accentColor, radius = 5.dp.toPx())
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(18.dp)
                        .background(accentColor),
                )
                Surface(
                    color = accentColor,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.width(40.dp),
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                    ) {
                        Icon(modeIcon, contentDescription = null, tint = SurfaceWhite, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = leg.lineShortName,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                            color = SurfaceWhite,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(20.dp)
                        .background(accentColor),
                )
                Canvas(modifier = Modifier.size(16.dp)) {
                    drawCircle(color = SurfaceWhite, radius = 5.dp.toPx())
                    drawCircle(color = accentColor, radius = 5.dp.toPx(), style = Stroke(width = 2.5.dp.toPx()))
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${leg.boardStopName} (${leg.departureTimeText})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalText,
                )
                Text(
                    text = stringResource(stopTypeRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = lineLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = accentColor,
                )
                Text(
                    text = "${stringResource(R.string.details_towards, leg.headsign)} • ${stringResource(R.string.details_stops_count, leg.stopsCount)} (${leg.durationMin} min)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate,
                )
                Text(
                    text = stringResource(if (leg.isLive) R.string.details_live_tag else R.string.details_scheduled_tag),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (leg.isLive) TrolleyGreen else MutedSlate,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${leg.alightStopName} (${leg.arrivalTimeText})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CharcoalText,
                )
                Text(
                    text = stringResource(R.string.details_exit_stop),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedSlate,
                )
                if (!isLast) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = HairlineDivider)
                    Spacer(modifier = Modifier.height(10.dp))
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
