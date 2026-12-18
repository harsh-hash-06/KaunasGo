package com.example.ui.results

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.JourneyOption
import com.example.data.model.PlaceLocation
import com.example.data.model.UiState
import com.example.ui.components.TransitTicketCard
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite

@Composable
fun JourneyResultsScreen(
    origin: PlaceLocation,
    destination: PlaceLocation?,
    journeysState: UiState<List<JourneyOption>>,
    savedSummaries: Set<String>,
    onBack: () -> Unit,
    onEditRoute: () -> Unit,
    onSelectOption: (JourneyOption) -> Unit,
    onSaveOption: (JourneyOption) -> Unit,
    onRetry: () -> Unit,
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Top bar matching Screen 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("results_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.picker_back_cd),
                        tint = CharcoalText,
                    )
                }

                TextButton(
                    onClick = onEditRoute,
                    modifier = Modifier.testTag("edit_route_button"),
                ) {
                    Text(
                        text = stringResource(R.string.results_edit_route),
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryPurple,
                    )
                }
            }

            // Origin -> Destination summary card
            Surface(
                color = SurfaceWhite,
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 3.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(14.dp)
                            .height(42.dp),
                    ) {
                        val cx = size.width / 2f
                        drawCircle(color = CharcoalText, radius = 3.5.dp.toPx(), center = Offset(cx, 6.dp.toPx()))
                        drawLine(
                            color = MutedSlate.copy(alpha = 0.55f),
                            start = Offset(cx, 12.dp.toPx()),
                            end = Offset(cx, size.height - 12.dp.toPx()),
                            strokeWidth = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                        )
                        drawCircle(
                            color = CharcoalText,
                            radius = 3.5.dp.toPx(),
                            center = Offset(cx, size.height - 6.dp.toPx()),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = origin.displayName(languageCode),
                            style = MaterialTheme.typography.titleMedium,
                            color = CharcoalText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = destination?.displayName(languageCode) ?: "",
                            style = MaterialTheme.typography.titleMedium,
                            color = CharcoalText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (journeysState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = PrimaryPurple)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = stringResource(R.string.results_loading),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MutedSlate,
                            )
                        }
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = SurfaceWhite,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = journeysState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = AlertCoral,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = onRetry) {
                                Text(stringResource(R.string.results_retry))
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    if (journeysState.data.isEmpty()) {
                        Surface(
                            color = SurfaceWhite,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = stringResource(R.string.results_empty),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MutedSlate,
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = onEditRoute) {
                                    Text(stringResource(R.string.results_edit_route))
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            itemsIndexed(journeysState.data, key = { _, it -> it.id }) { index, option ->
                                TransitTicketCard(
                                    option = option,
                                    highlighted = index == 0,
                                    isSaved = option.routeSummary in savedSummaries,
                                    onClick = { onSelectOption(option) },
                                    onSaveClick = { onSaveOption(option) },
                                    cardTag = "journey_ticket_card_$index",
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
