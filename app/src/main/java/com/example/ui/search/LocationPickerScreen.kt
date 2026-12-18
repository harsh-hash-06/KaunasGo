package com.example.ui.search

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.firestore.SavedPlace
import com.example.data.model.PlaceLocation
import com.example.data.model.TransitStop
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.kaunasOutlinedTextFieldColors
import com.google.android.gms.location.LocationServices
import kotlin.math.abs

@Composable
fun LocationPickerScreen(
    query: String,
    stops: List<TransitStop>,
    recentSearches: List<PlaceLocation>,
    savedPlaces: List<SavedPlace> = emptyList(),
    onQueryChange: (String) -> Unit,
    onSelectStop: (TransitStop) -> Unit,
    onSelectRecent: (PlaceLocation) -> Unit,
    onToggleFavouriteStop: (TransitStop) -> Unit = {},
    onUseGpsLocation: (Double, Double) -> Unit,
    onBack: () -> Unit,
    languageCode: String = "en",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var permissionDenied by remember { mutableStateOf(false) }

    @SuppressLint("MissingPermission")
    fun fetchCurrentLocation() {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        fused.lastLocation.addOnSuccessListener { loc ->
            if (loc != null) {
                onUseGpsLocation(loc.latitude, loc.longitude)
            } else {
                onUseGpsLocation(54.8985, 23.9036)
            }
        }.addOnFailureListener {
            onUseGpsLocation(54.8985, 23.9036)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            permissionDenied = false
            fetchCurrentLocation()
        } else {
            permissionDenied = true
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
                .padding(16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("picker_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.picker_back_cd),
                        tint = CharcoalText,
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.picker_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = CharcoalText,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.picker_hint)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = CharcoalText),
                colors = kaunasOutlinedTextFieldColors(),
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("picker_search_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SurfaceWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable {
                        val hasFine = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        val hasCoarse = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasFine || hasCoarse) {
                            fetchCurrentLocation()
                        } else {
                            permissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                ),
                            )
                        }
                    }
                    .testTag("picker_use_gps"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.MyLocation,
                        contentDescription = null,
                        tint = PrimaryPurple,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.picker_use_current),
                        style = MaterialTheme.typography.titleMedium,
                        color = PrimaryPurple,
                    )
                }
            }

            if (permissionDenied) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.map_location_denied),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AlertCoral,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (query.isBlank() && recentSearches.isNotEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.picker_recent),
                                style = MaterialTheme.typography.labelMedium,
                                color = MutedSlate,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            )
                        }
                        items(recentSearches, key = { "recent_${it.name}_${it.latitude}" }) { recent ->
                            val secondaryRecent = recent.secondaryName(languageCode)
                            val subtitleRecent = listOfNotNull(
                                secondaryRecent,
                                recent.subtitle.takeIf { it.isNotBlank() && !it.equals(secondaryRecent, ignoreCase = true) },
                            ).joinToString(" • ")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectRecent(recent) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = MutedSlate, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(recent.displayName(languageCode), style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                                    Text(subtitleRecent, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
                                }
                            }
                            HorizontalDivider(color = HairlineDivider)
                        }
                    }

                    if (stops.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.picker_empty),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MutedSlate,
                                modifier = Modifier.padding(20.dp),
                            )
                        }
                    } else {
                        items(stops, key = { it.stopId }) { stop ->
                            val isSaved = savedPlaces.any {
                                com.example.domain.BilingualPlaceCatalog.matchesSamePlace(
                                    aLat = it.latitude,
                                    aLon = it.longitude,
                                    aNameLt = it.nameLt.ifBlank { it.name },
                                    aNameEn = it.nameEn,
                                    bLat = stop.latitude,
                                    bLon = stop.longitude,
                                    bNameLt = stop.name,
                                    bNameEn = stop.nameEn,
                                )
                            }
                            val secondary = stop.secondaryName(languageCode)
                            val coordText = "%.4f, %.4f".format(stop.latitude, stop.longitude)
                            val subtitleText = if (!secondary.isNullOrBlank()) "$secondary • $coordText" else coordText
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectStop(stop) }
                                    .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
                                    .testTag("picker_stop_${stop.stopId}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsBus,
                                    contentDescription = null,
                                    tint = PrimaryPurple,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stop.displayName(languageCode),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CharcoalText,
                                    )
                                    Text(
                                        text = subtitleText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MutedSlate,
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavouriteStop(stop) },
                                    modifier = Modifier.testTag("picker_fav_${stop.stopId}"),
                                ) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                        contentDescription = stringResource(
                                            if (isSaved) R.string.map_saved_in_favourites else R.string.map_add_to_favourites,
                                        ),
                                        tint = if (isSaved) AlertCoral else PrimaryPurple,
                                    )
                                }
                            }
                            HorizontalDivider(color = HairlineDivider)
                        }
                    }
                }
            }
        }
    }
}
