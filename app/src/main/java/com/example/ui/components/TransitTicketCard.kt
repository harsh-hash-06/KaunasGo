package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.JourneyLeg
import com.example.data.model.JourneyOption
import com.example.data.model.LegMode
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.BusBlue
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.TrolleyGreen
import com.example.ui.theme.WalkPurple

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransitTicketCard(
    option: JourneyOption,
    highlighted: Boolean,
    isSaved: Boolean,
    onClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
    cardTag: String = "ticket_card",
) {
    val contentColor = if (highlighted) SurfaceWhite else CharcoalText
    val secondaryColor = if (highlighted) SurfaceWhite.copy(alpha = 0.86f) else MutedSlate
    val dividerColor = if (highlighted) SurfaceWhite.copy(alpha = 0.35f) else HairlineDivider
    val notchColor = LavenderCanvas

    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (highlighted) 16.dp else 5.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = DeepPurple.copy(alpha = if (highlighted) 0.30f else 0.12f),
                spotColor = DeepPurple.copy(alpha = if (highlighted) 0.30f else 0.12f),
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                brush = if (highlighted) {
                    Brush.linearGradient(listOf(PrimaryPurple, DeepPurple))
                } else {
                    Brush.linearGradient(listOf(SurfaceWhite, SurfaceWhite))
                },
            )
            .drawBehind {
                val notchRadius = 11.dp.toPx()
                val notchY = size.height * 0.67f

                drawLine(
                    color = dividerColor,
                    start = Offset(notchRadius + 8.dp.toPx(), notchY),
                    end = Offset(size.width - notchRadius - 8.dp.toPx(), notchY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
                )

                val leftNotch = Path().apply {
                    addOval(
                        Rect(
                            left = -notchRadius,
                            top = notchY - notchRadius,
                            right = notchRadius,
                            bottom = notchY + notchRadius,
                        ),
                    )
                }
                val rightNotch = Path().apply {
                    addOval(
                        Rect(
                            left = size.width - notchRadius,
                            top = notchY - notchRadius,
                            right = size.width + notchRadius,
                            bottom = notchY + notchRadius,
                        ),
                    )
                }
                val cardBounds = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                        ),
                    )
                }
                drawPath(Path.combine(PathOperation.Intersect, cardBounds, leftNotch), color = notchColor)
                drawPath(Path.combine(PathOperation.Intersect, cardBounds, rightNotch), color = notchColor)
            }
            .clickable(onClick = onClick)
            .testTag(cardTag)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.results_arrives_in),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryColor,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "%02d".format(option.arrivesInMin),
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontSize = 38.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = contentColor,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.results_min_unit),
                            style = MaterialTheme.typography.titleMedium,
                            color = secondaryColor,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.results_leaves_at, option.leavesAtText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = secondaryColor,
                    )
                }

                // Vertical capsule vehicle badges matching reference
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val transitLegs = option.legs.filter { it.mode != LegMode.WALK }
                    if (transitLegs.isEmpty()) {
                        RouteLegPill(
                            leg = option.legs.first(),
                            invertedOnPurple = highlighted,
                            legIndex = 0,
                        )
                    } else {
                        transitLegs.take(3).forEachIndexed { idx, leg ->
                            RouteLegPill(
                                leg = leg,
                                invertedOnPurple = highlighted,
                                legIndex = idx,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Bottom ticket stub: Real Kaunas metrics + LIVE/Scheduled pill + Save button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val transferLabel = when (option.transfersCount) {
                    0 -> stringResource(R.string.results_transfers_zero)
                    1 -> stringResource(R.string.results_transfers_one)
                    else -> stringResource(R.string.results_transfers_count, option.transfersCount)
                }
                Text(
                    text = "$transferLabel • ${stringResource(R.string.results_walk_distance, option.walkMeters)} • ${stringResource(R.string.results_duration_total, option.totalDurationMin)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = if (option.isLive) {
                            TrolleyGreen.copy(alpha = if (highlighted) 0.95f else 0.16f)
                        } else {
                            if (highlighted) SurfaceWhite.copy(alpha = 0.22f) else HairlineDivider
                        },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (option.isLive) R.string.results_badge_live else R.string.results_badge_scheduled,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                option.isLive && highlighted -> SurfaceWhite
                                option.isLive -> Color(0xFF14754E)
                                highlighted -> SurfaceWhite
                                else -> MutedSlate
                            },
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }

                    IconButton(
                        onClick = onSaveClick,
                        modifier = Modifier.testTag("${cardTag}_save"),
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = stringResource(R.string.results_save_favourite),
                            tint = contentColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RouteLegPill(
    leg: JourneyLeg,
    invertedOnPurple: Boolean,
    legIndex: Int = 0,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (invertedOnPurple) {
        SurfaceWhite
    } else {
        when (leg.mode) {
            LegMode.BUS -> if (legIndex % 2 == 0) BusBlue else AlertCoral
            LegMode.TROLLEYBUS -> TrolleyGreen
            LegMode.WALK -> WalkPurple
        }
    }
    val fgColor = if (invertedOnPurple) DeepPurple else SurfaceWhite
    val icon = when (leg.mode) {
        LegMode.BUS -> Icons.Filled.DirectionsBus
        LegMode.TROLLEYBUS -> Icons.Filled.ElectricBolt
        LegMode.WALK -> Icons.AutoMirrored.Filled.DirectionsWalk
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(16.dp),
        border = if (invertedOnPurple) BorderStroke(1.dp, SurfaceWhite.copy(alpha = 0.4f)) else null,
        modifier = modifier.defaultMinSize(minWidth = 44.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = if (leg.mode == LegMode.WALK) "${leg.durationMin}m" else leg.lineShortName,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
            )
        }
    }
}
