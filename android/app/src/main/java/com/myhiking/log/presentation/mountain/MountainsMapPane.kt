package com.myhiking.log.presentation.mountain

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhiking.log.BuildConfig
import com.myhiking.log.R
import com.myhiking.log.domain.model.Mountain
import com.myhiking.log.domain.model.MountainFilter
import com.myhiking.log.domain.model.SummitRecords
import com.myhiking.log.domain.model.point
import com.myhiking.log.presentation.map.AcornMap
import com.myhiking.log.presentation.map.AcornMapState
import com.myhiking.log.presentation.map.MapPin
import com.myhiking.log.presentation.map.MapStyle
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua

// every filter result with a location gets a pin. cards below follow the pins
@Composable
internal fun MountainsMapPane(
    state: MountainsUiState,
    map: MountainsMapState,
    records: SummitRecords,
    isLoggedIn: Boolean,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onOpenMountain: (Mountain) -> Unit,
    onShowList: () -> Unit,
    mapState: AcornMapState,
    modifier: Modifier = Modifier
) {
    val located = remember(state.results, map.locations) {
        state.results.mapNotNull { m -> (m.point ?: map.locations[m.id])?.let { m to it } }
    }
    val pins = remember(located) { located.map { (m, p) -> MapPin(m.id, m.name, p) } }
    val cards = remember(located) { located.map { it.first } }
    val cardState = rememberLazyListState()
    // search box keeps focus otherwise -> keyboard covers the cards
    val focusManager = LocalFocusManager.current

    // pin tapped -> its card into view
    LaunchedEffect(selectedId, cards) {
        val index = cards.indexOfFirst { it.id == selectedId }
        if (index >= 0) cardState.animateScrollToItem(index)
    }

    Box(modifier = modifier.fillMaxSize().background(MapBackground)) {
        if (BuildConfig.NAVER_MAP_CLIENT_ID.isBlank()) {
            Text(
                stringResource(R.string.map_unavailable),
                color = AcornColors.InkMuted,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            AcornMap(
                pins = pins,
                style = MapStyle.FINDER,
                selectedId = selectedId,
                // new filter or newly geocoded pins -> fit again
                fitKey = state.filter.copy(query = state.filter.query.trim()) to pins.size,
                onPinClick = {
                    focusManager.clearFocus()
                    onSelect(it)
                },
                onMapClick = {
                    focusManager.clearFocus()
                    onSelect(null)
                },
                state = mapState,
                contentPadding = PaddingValues(top = 56.dp, bottom = if (cards.isEmpty()) 0.dp else CardsHeight),
                modifier = Modifier.fillMaxSize()
            )
        }

        StatusPill(
            state = state,
            map = map,
            shown = pins.size,
            isLoggedIn = isLoggedIn,
            onShowList = onShowList,
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp, start = 16.dp, end = 16.dp)
        )

        if (cards.isNotEmpty()) {
            LazyRow(
                state = cardState,
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp)
            ) {
                itemsIndexed(cards, key = { _, m -> m.id }) { i, mountain ->
                    MapCard(
                        mountain = mountain,
                        index = i + 1,
                        total = cards.size,
                        summits = records.forMountain(mountain.id).size,
                        selected = mountain.id == selectedId,
                        onClick = { onOpenMountain(mountain) }
                    )
                }
            }
        }
    }
}

// API search > geocoding > missing > all shown
@Composable
private fun StatusPill(
    state: MountainsUiState,
    map: MountainsMapState,
    shown: Int,
    isLoggedIn: Boolean,
    onShowList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val total = state.results.size
    val missing = total - shown
    val busy = state.others.searching || map.locating
    val text = when {
        state.isLoading -> return
        state.others.searching -> stringResource(R.string.mountains_others_searching)
        map.locating -> stringResource(R.string.map_status_locating)
        total == 0 -> stringResource(R.string.mountains_empty)
        // signed out -> other mountains aren't geocoded at all
        missing > 0 && !isLoggedIn -> stringResource(R.string.map_status_signed_out, total, shown)
        missing > 0 -> stringResource(R.string.map_status_missing, total, shown, missing)
        else -> stringResource(R.string.map_status_all, total)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .background(AcornColors.Ink)
            .padding(start = 14.dp, end = if (missing > 0 && !busy) 4.dp else 14.dp)
            .padding(vertical = 8.dp)
    ) {
        if (busy) CircularProgressIndicator(strokeWidth = 2.dp, color = AcornColors.Moss, modifier = Modifier.size(12.dp))
        Text(
            text,
            color = AcornColors.Cream,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (missing > 0 && !busy && total > 0) {
            TextButton(onClick = onShowList) {
                Text(stringResource(R.string.map_status_show_list), color = AcornColors.Moss, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MapCard(
    mountain: Mountain,
    index: Int,
    total: Int,
    summits: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .width(290.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(AcornColors.Cream)
            .border(if (selected) BorderStroke(2.dp, AcornColors.Forest) else BorderStroke(1.dp, AcornColors.Outline), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(12.dp)
    ) {
        MountainArt(seed = mountain.name.hashCode(), modifier = Modifier.size(60.dp).clip(RoundedCornerShape(14.dp)))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    mountain.name,
                    fontFamily = Jua,
                    fontSize = 19.sp,
                    lineHeight = 24.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).widthIn(max = 160.dp)
                )
                Text(
                    stringResource(R.string.map_card_index, index, total),
                    style = MaterialTheme.typography.labelSmall,
                    color = AcornColors.InkMuted
                )
            }
            Text(
                cardLocation(mountain),
                style = MaterialTheme.typography.bodySmall,
                color = AcornColors.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            when {
                summits > 0 -> Text(
                    stringResource(R.string.mountain_my_summits_count, summits),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = AcornColors.Forest
                )
                !mountain.isTop100 -> Text(
                    stringResource(R.string.map_located_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = AcornColors.InkMuted
                )
            }
        }
    }
}

private val CardsHeight = 132.dp
// naver base map water tone, shown before tiles load
private val MapBackground = Color(0xFFE7EEF0)
