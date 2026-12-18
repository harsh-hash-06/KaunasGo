package com.example.ui.favourites

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.firestore.FavouriteRoute
import com.example.data.firestore.SavedPlace
import com.example.data.model.TransitStop
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.kaunasOutlinedTextFieldColors

@Composable
fun FavouritesScreen(
    savedPlaces: List<SavedPlace>,
    favouriteRoutes: List<FavouriteRoute>,
    availableStops: List<TransitStop>,
    onSavePlace: (placeType: String, name: String, address: String, lat: Double, lon: Double, nameLt: String, nameEn: String) -> Unit,
    onDeletePlace: (String) -> Unit,
    onSelectPlaceForRouting: (SavedPlace) -> Unit,
    onLaunchFavouriteRoute: (FavouriteRoute) -> Unit,
    onDeleteFavouriteRoute: (String) -> Unit,
    onFindPlace: () -> Unit = {},
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LavenderCanvas,
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddDialog = true },
                    containerColor = PrimaryPurple,
                    contentColor = SurfaceWhite,
                    modifier = Modifier.testTag("fav_add_place_fab"),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.fav_add_place))
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.fav_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CharcoalText,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceWhite,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = SurfaceWhite,
                        contentColor = PrimaryPurple,
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text(stringResource(R.string.fav_tab_places)) },
                            modifier = Modifier.testTag("fav_tab_places"),
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text(stringResource(R.string.fav_tab_routes)) },
                            modifier = Modifier.testTag("fav_tab_routes"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (selectedTab == 0) {
                    if (savedPlaces.isEmpty()) {
                        EmptySavedPlacesCard(
                            text = stringResource(R.string.fav_empty_places),
                            ctaLabel = stringResource(R.string.fav_find_place),
                            onFindPlace = onFindPlace,
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 84.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(savedPlaces, key = { it.id }) { place ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = SurfaceWhite,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onSelectPlaceForRouting(place) }
                                        .testTag("fav_place_card_${place.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        val icon = when (place.placeType) {
                                            "HOME" -> Icons.Filled.Home
                                            "WORK" -> Icons.Filled.Work
                                            else -> Icons.Filled.Place
                                        }
                                        Icon(icon, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(24.dp))
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            val primaryName = place.displayName(languageCode)
                                            val secondary = place.secondaryName(languageCode)
                                            val fallbackAddr = place.address.ifBlank {
                                                "%.4f, %.4f".format(place.latitude, place.longitude)
                                            }
                                            val subtitle = when {
                                                !secondary.isNullOrBlank() && !fallbackAddr.contains(secondary, ignoreCase = true) ->
                                                    "$secondary • $fallbackAddr"
                                                else -> fallbackAddr
                                            }
                                            Text(primaryName, style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                                            Text(
                                                text = subtitle,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MutedSlate,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeletePlace(place.id) },
                                            modifier = Modifier.testTag("fav_delete_place_${place.id}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.fav_delete_cd),
                                                tint = AlertCoral,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (favouriteRoutes.isEmpty()) {
                        EmptyFavouritesCard(text = stringResource(R.string.fav_empty_routes))
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(favouriteRoutes, key = { it.id }) { route ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = SurfaceWhite,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.DirectionsBus, contentDescription = null, tint = PrimaryPurple)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${route.originName} → ${route.destinationName}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = CharcoalText,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = route.routeSummary,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MutedSlate,
                                            )
                                        }
                                        Button(
                                            onClick = { onLaunchFavouriteRoute(route) },
                                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                            modifier = Modifier.height(48.dp),
                                        ) {
                                            Text(stringResource(R.string.fav_use_route))
                                        }
                                        IconButton(onClick = { onDeleteFavouriteRoute(route.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = stringResource(R.string.fav_delete_cd),
                                                tint = AlertCoral,
                                            )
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

    if (showAddDialog) {
        var placeType by remember { mutableStateOf("HOME") }
        var label by remember { mutableStateOf("") }
        var stopQuery by remember { mutableStateOf("") }
        val filteredStops = remember(stopQuery, availableStops) {
            com.example.domain.BilingualPlaceCatalog.searchStops(
                stops = availableStops,
                query = stopQuery,
                limit = 8,
                deduplicatePhysicalLocations = true,
            )
        }
        var explicitlyChosenStop by remember { mutableStateOf<TransitStop?>(null) }
        val chosenStop = explicitlyChosenStop?.takeIf { sel -> filteredStops.any { it.stopId == sel.stopId } }
            ?: filteredStops.firstOrNull()

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.fav_add_place)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "HOME" to R.string.fav_place_type_home,
                            "WORK" to R.string.fav_place_type_work,
                            "FAVOURITE" to R.string.fav_place_type_fav,
                        ).forEach { (type, res) ->
                            FilterChip(
                                selected = placeType == type,
                                onClick = { placeType = type },
                                label = { Text(stringResource(res)) },
                                modifier = Modifier.height(48.dp),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = label,
                        onValueChange = { label = it },
                        placeholder = { Text(stringResource(R.string.fav_place_name_hint)) },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalText),
                        colors = kaunasOutlinedTextFieldColors(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = stopQuery,
                        onValueChange = { stopQuery = it },
                        placeholder = { Text(stringResource(R.string.fav_search_stops_hint)) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = CharcoalText),
                        colors = kaunasOutlinedTextFieldColors(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fav_dialog_stop_search"),
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 170.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filteredStops, key = { it.stopId }) { stop ->
                            val secondary = stop.secondaryName(languageCode)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (chosenStop?.stopId == stop.stopId) PrimaryPurple.copy(alpha = 0.14f) else LavenderCanvas,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { explicitlyChosenStop = stop }
                                    .testTag("fav_dialog_stop_${stop.stopId}"),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = stop.displayName(languageCode),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = CharcoalText,
                                    )
                                    if (!secondary.isNullOrBlank()) {
                                        Text(
                                            text = secondary,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MutedSlate,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val customLabel = label.trim()
                        val stop = chosenStop
                        val finalName = customLabel.ifBlank { stop?.displayName(languageCode) ?: "Kaunas" }
                        val finalLt = customLabel.ifBlank { stop?.name ?: "Kaunas" }
                        val finalEn = customLabel.ifBlank { stop?.nameEn.orEmpty() }
                        val lat = stop?.latitude ?: 54.8985
                        val lon = stop?.longitude ?: 23.9036
                        val addr = stop?.name ?: "Kaunas"
                        onSavePlace(placeType, finalName, addr, lat, lon, finalLt, finalEn)
                        showAddDialog = false
                    },
                    modifier = Modifier.testTag("fav_dialog_save_button"),
                ) {
                    Text(stringResource(R.string.fav_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.fav_cancel))
                }
            },
        )
    }
}

@Composable
private fun EmptySavedPlacesCard(
    text: String,
    ctaLabel: String,
    onFindPlace: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceWhite,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = PrimaryPurple.copy(alpha = 0.7f),
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MutedSlate,
            )
            Button(
                onClick = onFindPlace,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("fav_find_place_button"),
            ) {
                Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(ctaLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun EmptyFavouritesCard(text: String) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = SurfaceWhite,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MutedSlate,
            modifier = Modifier.padding(24.dp),
        )
    }
}
