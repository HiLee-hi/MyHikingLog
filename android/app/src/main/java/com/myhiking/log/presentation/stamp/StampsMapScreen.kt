package com.myhiking.log.presentation.stamp

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.BuildConfig
import com.myhiking.log.R
import com.myhiking.log.presentation.adaptive.AdaptiveDimens
import com.myhiking.log.presentation.map.AcornMap
import com.myhiking.log.presentation.map.MapStyle
import com.myhiking.log.presentation.map.rememberAcornMapState
import com.myhiking.log.presentation.mountain.formatMeters
import com.myhiking.log.presentation.ui.rememberDateTimeFormatter
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua

// top 100 + other visited mountains on one map (Step5StampsMap mockups)
@Composable
fun StampsMapScreen(
    onBack: () -> Unit,
    onOpenMountain: (mountainId: String, name: String) -> Unit,
    viewModel: StampsMapViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = selectedId?.let { state.entries[it] }
    val mapState = rememberAcornMapState()

    Box(modifier = Modifier.fillMaxSize().background(MapBackground)) {
        if (BuildConfig.NAVER_MAP_CLIENT_ID.isBlank()) {
            Text(stringResource(R.string.map_unavailable), color = AcornColors.InkMuted, modifier = Modifier.align(Alignment.Center))
        } else {
            AcornMap(
                pins = state.pins,
                style = MapStyle.STAMPS,
                selectedId = selectedId,
                // fit once, later geocoded pins shouldn't move the camera
                fitKey = state.pins.isNotEmpty(),
                onPinClick = { selectedId = it },
                onMapClick = { selectedId = null },
                state = mapState,
                contentPadding = PaddingValues(top = 120.dp, bottom = if (selected != null) 220.dp else 110.dp),
                modifier = Modifier.fillMaxSize()
            )
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.statusBarsPadding().padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp).floating(CircleShape)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back), tint = AcornColors.Ink)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(min = 44.dp).floating(CircleShape).padding(horizontal = 16.dp)
                ) {
                    Text(stringResource(R.string.stamps_map_title), fontFamily = Jua, fontSize = 18.sp)
                    if (!state.loading) {
                        Text(stringResource(R.string.stamps_map_count, state.visited), fontSize = 13.sp, color = AcornColors.InkMuted)
                    }
                    if (state.locating) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(12.dp))
                }
            }
            if (!state.loading && !state.failed) Legend(visited = state.visited, notYet = state.notYet)
        }

        val bottom = Modifier
            .align(Alignment.BottomCenter)
            .padding(16.dp)
            .widthIn(max = AdaptiveDimens.ReadableMaxWidth)
            .fillMaxWidth()
        when {
            state.failed -> StatusCard(modifier = bottom) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.stamps_load_failed), color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                    TextButton(onClick = viewModel::load) { Text(stringResource(R.string.common_retry)) }
                }
            }
            selected != null -> SelectedCard(
                entry = selected,
                onOpen = { onOpenMountain(selected.id, selected.name) },
                modifier = bottom
            )
            !state.loading -> StatusCard(modifier = bottom) {
                Text(
                    if (state.others > 0) stringResource(R.string.stamps_map_summary, state.collected, state.top100Total, state.others)
                    else stringResource(R.string.stamps_map_summary_top100, state.collected, state.top100Total),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(stringResource(R.string.stamps_map_hint), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
                if (state.missing > 0) {
                    Text(stringResource(R.string.stamps_map_missing, state.missing), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun Legend(visited: Int, notYet: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.floating(CircleShape).padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        LegendItem(R.drawable.map_pin_visited, stringResource(R.string.stamps_map_legend_visited, visited), bold = true)
        LegendItem(R.drawable.map_pin_not_yet, stringResource(R.string.stamps_map_legend_not_yet, notYet), bold = false)
    }
}

@Composable
private fun LegendItem(icon: Int, label: String, bold: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(painterResource(icon), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(14.dp, 18.dp))
        Text(
            label,
            fontSize = 13.sp,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            color = if (bold) AcornColors.Ink else AcornColors.InkMuted
        )
    }
}

@Composable
private fun SelectedCard(entry: StampMapEntry, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val dateFormatter = rememberDateTimeFormatter(R.string.summit_date_pattern)
    StatusCard(modifier = modifier, spacing = 10.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StampDisc(collected = entry.count > 0, size = 52.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        entry.name,
                        fontFamily = Jua,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.isOther) {
                        Text(
                            stringResource(R.string.stamps_map_other_badge),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AcornColors.Forest,
                            modifier = Modifier.clip(CircleShape).background(AcornColors.MossLight).padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                val place = listOfNotNull(
                    entry.provinces.joinToString(" · ").takeIf { it.isNotEmpty() },
                    entry.heightMeters?.takeIf { it > 0 }?.let(::formatMeters)
                ).joinToString(" · ")
                if (place.isNotEmpty()) {
                    Text(place, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
                }
                val climbed = entry.lastClimbedOn
                Text(
                    if (entry.count > 0 && climbed != null) stringResource(R.string.stamps_map_climbed, climbed.format(dateFormatter), entry.count)
                    else stringResource(R.string.stamps_map_not_yet),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (entry.count > 0) FontWeight.Bold else FontWeight.Normal,
                    color = if (entry.count > 0) AcornColors.Forest else AcornColors.InkMuted
                )
            }
        }
        if (entry.isOther) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Outlined.Info, contentDescription = null, tint = AcornColors.InkMuted, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.stamps_map_approx), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
            }
        }
        Button(
            onClick = onOpen,
            colors = ButtonDefaults.buttonColors(containerColor = AcornColors.Moss, contentColor = AcornColors.Ink),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.stamps_map_open_mountain), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StatusCard(
    modifier: Modifier = Modifier,
    spacing: Dp = 4.dp,
    content: @Composable () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(spacing),
        modifier = modifier.floating(RoundedCornerShape(22.dp), AcornColors.Cream).padding(16.dp)
    ) { content() }
}

// white chip / card floating over the map
private fun Modifier.floating(shape: Shape, color: Color = AcornColors.Surface): Modifier =
    shadow(6.dp, shape).clip(shape).background(color).border(1.dp, AcornColors.Outline.copy(alpha = 0.6f), shape)

private val MapBackground = Color(0xFFE7EEF0)
