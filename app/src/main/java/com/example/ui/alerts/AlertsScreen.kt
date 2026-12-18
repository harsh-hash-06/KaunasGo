package com.example.ui.alerts

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.RoadAlertItem
import com.example.data.model.RoadAlertType
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.BusBlue
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite

private enum class AlertFilter {
    ALL,
    WEATHER,
    RESTRICTIONS,
    TRANSIT,
}

@Composable
fun AlertsScreen(
    alerts: List<RoadAlertItem>,
    onViewOnMap: (RoadAlertItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedFilter by remember { mutableStateOf(AlertFilter.ALL) }

    val filtered = remember(alerts, selectedFilter) {
        alerts.filter { item ->
            when (selectedFilter) {
                AlertFilter.ALL -> true
                AlertFilter.WEATHER -> item.type == RoadAlertType.WEATHER_STATION || item.type == RoadAlertType.METEO_FORECAST
                AlertFilter.RESTRICTIONS -> item.type == RoadAlertType.RESTRICTION
                AlertFilter.TRANSIT -> item.type == RoadAlertType.TRANSIT_DELAY
            }
        }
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(R.string.alerts_title),
                style = MaterialTheme.typography.headlineMedium,
                color = CharcoalText,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    AlertFilter.ALL to R.string.alerts_filter_all,
                    AlertFilter.WEATHER to R.string.alerts_filter_weather,
                    AlertFilter.RESTRICTIONS to R.string.alerts_filter_hazards,
                    AlertFilter.TRANSIT to R.string.alerts_filter_transit,
                ).forEach { (filter, labelRes) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(stringResource(labelRes)) },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = SurfaceWhite,
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = SurfaceWhite,
                            labelColor = CharcoalText,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("alerts_filter_${filter.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.alerts_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MutedSlate,
                        modifier = Modifier.padding(24.dp),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val (icon, tint, sourceRes) = when (item.type) {
                            RoadAlertType.WEATHER_STATION -> Triple(Icons.Filled.Thermostat, AmberWarn, R.string.alerts_source_eismo_weather)
                            RoadAlertType.RESTRICTION -> Triple(Icons.Filled.Construction, AlertCoral, R.string.alerts_source_eismo_hazard)
                            RoadAlertType.METEO_FORECAST -> Triple(Icons.Filled.Cloud, PrimaryPurple, R.string.alerts_source_meteo)
                            RoadAlertType.TRANSIT_DELAY -> Triple(Icons.Filled.DirectionsBus, BusBlue, R.string.alerts_source_gtfs)
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = SurfaceWhite,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(sourceRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tint,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CharcoalText,
                                )
                                if (item.subtitle.isNotBlank()) {
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlate,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CharcoalText,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "%.4f, %.4f".format(item.latitude, item.longitude),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedSlate,
                                    )
                                    TextButton(onClick = { onViewOnMap(item) }) {
                                        Icon(Icons.Filled.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.alerts_view_on_map))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
