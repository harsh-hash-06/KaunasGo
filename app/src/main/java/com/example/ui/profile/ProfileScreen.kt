package com.example.ui.profile

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DataUsage
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.BudgetStats
import com.example.data.model.MapLayerType
import com.example.ui.components.KaunasGoLogo
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.LavenderCanvas
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SurfaceWhite
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProfileScreen(
    displayName: String,
    email: String,
    languageCode: String,
    defaultMapLayer: MapLayerType,
    budgetStats: BudgetStats,
    onLanguageChange: (String) -> Unit,
    onMapLayerChange: (MapLayerType) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showTechnicalInfo by remember { mutableStateOf(false) }

    val nowSec = System.currentTimeMillis() / 1000L
    val lastUpdatedText = when {
        budgetStats.lastSyncEpochSec <= 0L -> stringResource(R.string.profile_not_updated_yet)
        (nowSec - budgetStats.lastSyncEpochSec) < 90L -> stringResource(R.string.profile_updated_just_now)
        else -> {
            val formattedTime = SimpleDateFormat("HH:mm", Locale.getDefault())
                .format(Date(budgetStats.lastSyncEpochSec * 1000L))
            stringResource(R.string.profile_updated_at, formattedTime)
        }
    }
    val rawSyncTime = if (budgetStats.lastSyncEpochSec > 0L) {
        SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(budgetStats.lastSyncEpochSec * 1000L))
    } else {
        "--:--"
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                KaunasGoLogo(size = 38.dp, withPurpleBadge = true)
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = CharcoalText,
                )
            }

            // User card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(PrimaryPurple.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(28.dp))
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(displayName, style = MaterialTheme.typography.titleLarge, color = CharcoalText)
                        if (email.isNotBlank()) {
                            Text(email, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
                        }
                    }
                }
            }

            // Language switcher
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = PrimaryPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_language), style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = languageCode == "en",
                            onClick = { onLanguageChange("en") },
                            label = { Text(stringResource(R.string.profile_lang_en)) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lang_chip_en"),
                        )
                        FilterChip(
                            selected = languageCode == "lt",
                            onClick = { onLanguageChange("lt") },
                            label = { Text(stringResource(R.string.profile_lang_lt)) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("lang_chip_lt"),
                        )
                    }
                }
            }

            // Map Appearance (plain user-friendly wording)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Layers, contentDescription = null, tint = PrimaryPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_default_layer), style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    listOf(
                        Triple(MapLayerType.NORMAL, R.string.map_base_normal, R.string.map_base_normal_desc),
                        Triple(MapLayerType.SATELLITE, R.string.map_base_satellite, R.string.map_base_satellite_desc),
                        Triple(MapLayerType.TERRAIN, R.string.map_base_terrain, R.string.map_base_terrain_desc),
                    ).forEach { (layer, titleRes, descRes) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onMapLayerChange(layer) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = defaultMapLayer == layer, onClick = { onMapLayerChange(layer) })
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(stringResource(titleRes), style = MaterialTheme.typography.bodyLarge, color = CharcoalText)
                                Text(stringResource(descRes), style = MaterialTheme.typography.bodySmall, color = MutedSlate)
                            }
                        }
                    }
                }
            }

            // Data Usage (plain consumer wording)
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DataUsage, contentDescription = null, tint = PrimaryPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_cache_stats), style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.profile_updates_today, budgetStats.pollsToday),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CharcoalText,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.profile_last_updated, lastUpdatedText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CharcoalText,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = HairlineDivider)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.profile_refresh_settings_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryPurple,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.profile_refresh_settings_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                    )
                }
            }

            // About KaunasGo
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = PrimaryPurple)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.profile_about_title), style = MaterialTheme.typography.titleMedium, color = CharcoalText)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.profile_about_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate,
                    )
                }
            }

            // Optional collapsible Technical Information card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showTechnicalInfo = !showTechnicalInfo }
                            .testTag("profile_technical_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = MutedSlate)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.profile_tech_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = CharcoalText,
                            )
                        }
                        Icon(
                            imageVector = if (showTechnicalInfo) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            tint = MutedSlate,
                        )
                    }

                    AnimatedVisibility(visible = showTechnicalInfo) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 6.dp)
                                .testTag("profile_technical_details"),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            HorizontalDivider(color = HairlineDivider)
                            Text(
                                text = stringResource(
                                    R.string.profile_cache_detail,
                                    budgetStats.pollsToday,
                                    budgetStats.dailyCap,
                                    rawSyncTime,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = CharcoalText,
                            )
                            Text(
                                text = if (budgetStats.usingProxyBackend) {
                                    stringResource(R.string.profile_backend_mode_proxy, BuildConfig.BACKEND_BASE_URL)
                                } else {
                                    stringResource(R.string.profile_backend_mode_direct)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedSlate,
                            )
                            Text(
                                text = stringResource(R.string.profile_tech_sources),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlate,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = AlertCoral,
                    contentColor = SurfaceWhite,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.profile_sign_out), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
