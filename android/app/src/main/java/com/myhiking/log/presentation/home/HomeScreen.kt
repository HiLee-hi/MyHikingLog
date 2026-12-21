package com.myhiking.log.presentation.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.NextMountain
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.myhiking.log.presentation.mountain.MountainArt
import com.myhiking.log.presentation.summit.SummitPhotoImage
import com.myhiking.log.presentation.mountain.formatMeters
import com.myhiking.log.presentation.stamp.StampDisc
import com.myhiking.log.presentation.stats.labelRes
import com.myhiking.log.presentation.summit.formatDuration
import com.myhiking.log.presentation.ui.rememberDateTimeFormatter
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import com.myhiking.log.presentation.ui.theme.acornButtonColors

// HomeNew / HomeFoldNew mockups. phone: one column, wide: content + summary side panel
@Composable
fun HomeScreen(
    isLoggedIn: Boolean,
    onFindMountain: () -> Unit,
    onOpenRecord: (String) -> Unit,
    onOpenRecords: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenStamps: () -> Unit,
    onOpenMountain: (mountainId: String) -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    LaunchedEffect(isLoggedIn) { viewModel.onSignedIn(isLoggedIn) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = HomeActions(onFindMountain, onOpenRecord, onOpenRecords, onOpenCalendar, onOpenStats, onOpenStamps, onOpenMountain, onNavigateToLogin, viewModel::retry)

    // width left after the nav rail, not the window class -> fold portrait (~590dp) gets the phone layout
    val contentWidth = LocalAdaptiveLayoutInfo.current.contentWidth
    val wide = contentWidth >= WIDE_MIN_WIDTH
    // paddings, and on wide the summary panel + gap
    val nextWidth = if (wide) contentWidth - 380.dp else contentWidth - 40.dp
    val nextColumns = if (nextWidth >= GRID_MIN_WIDTH) 2 else 1

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())) {
        Header(onOpenCalendar, horizontal = if (wide) 28.dp else 20.dp)
        if (wide) {
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(start = 28.dp, end = 28.dp, bottom = 24.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.weight(1f)) {
                    RecentSection(isLoggedIn, state, actions, horizontal = 0.dp)
                    NextSection(state, actions, horizontal = 0.dp, columns = nextColumns)
                }
                SummaryPanel(isLoggedIn, state, actions, Modifier.width(300.dp))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(24.dp), modifier = Modifier.padding(bottom = 24.dp)) {
                if (isLoggedIn) SummaryCards(state, actions, Modifier.padding(horizontal = 20.dp))
                RecentSection(isLoggedIn, state, actions, horizontal = 20.dp)
                NextSection(state, actions, horizontal = 20.dp, columns = nextColumns)
            }
        }
    }
}

// summary panel 300 + gap 24 + padding 56 -> left column >= ~300dp
private val WIDE_MIN_WIDTH = 680.dp
// 2 cols only when each card fits name, place and reason chip (~295dp)
private val GRID_MIN_WIDTH = 600.dp

private class HomeActions(
    val findMountain: () -> Unit,
    val openRecord: (String) -> Unit,
    val openRecords: () -> Unit,
    val openCalendar: () -> Unit,
    val openStats: () -> Unit,
    val openStamps: () -> Unit,
    val openMountain: (String) -> Unit,
    val login: () -> Unit,
    val retry: () -> Unit
)

// title row + greeting below it in small text
@Composable
private fun Header(onOpenCalendar: () -> Unit, horizontal: Dp) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(start = horizontal, end = horizontal, top = 20.dp, bottom = 8.dp)
    ) {
        Image(painterResource(R.drawable.ic_acorn_mark), contentDescription = null, modifier = Modifier.size(30.dp, 36.dp))
        Text(stringResource(R.string.app_name), fontFamily = Jua, fontSize = 26.sp, lineHeight = 32.sp, modifier = Modifier.weight(1f))
        IconButton(
            onClick = onOpenCalendar,
            modifier = Modifier.size(44.dp).clip(CircleShape).background(AcornColors.Surface).border(1.dp, AcornColors.Outline, CircleShape)
        ) {
            Icon(Icons.Default.CalendarMonth, contentDescription = stringResource(R.string.calendar_open), tint = AcornColors.Ink)
        }
    }
    Text(
        stringResource(R.string.home_greeting),
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = AcornColors.InkMuted,
        modifier = Modifier.padding(start = horizontal, end = horizontal, bottom = 16.dp)
    )
}

@Composable
private fun SummaryCards(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier.height(IntrinsicSize.Min)) {
        YearCard(state, actions.openStats, Modifier.weight(1f).fillMaxHeight())
        AcornCard(state, actions.openStamps, Modifier.weight(1f).fillMaxHeight(), withBar = false)
    }
}

// wide: summary on the right (FoldHome mockup)
@Composable
private fun SummaryPanel(isLoggedIn: Boolean, state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = modifier) {
        SectionTitle(stringResource(R.string.home_summary))
        if (isLoggedIn) {
            YearCard(state, actions.openStats, Modifier.fillMaxWidth())
            AcornCard(state, actions.openStamps, Modifier.fillMaxWidth(), withBar = true)
            OutlinedButton(onClick = actions.openCalendar, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = AcornColors.AcornBrown, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_open_calendar), color = AcornColors.Ink, fontWeight = FontWeight.Bold)
            }
        } else {
            EmptyCard(stringResource(R.string.home_recent_signed_out), stringResource(R.string.login_required_action), actions.login)
        }
    }
}

@Composable
private fun YearCard(state: HomeUiState, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(CardShape)
            .background(AcornColors.Moss)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(stringResource(R.string.stats_done_this_year), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Text(stringResource(R.string.stats_mountains, state.yearMountains), fontFamily = Jua, fontSize = 30.sp, lineHeight = 38.sp)
        Text(stringResource(R.string.stats_records, state.yearRecords), style = MaterialTheme.typography.bodySmall, color = AcornColors.ForestDeep)
    }
}

@Composable
private fun AcornCard(state: HomeUiState, onClick: () -> Unit, modifier: Modifier = Modifier, withBar: Boolean) {
    val total = state.top100Total.takeIf { it > 0 } ?: 100
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(CardShape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, CardShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Text(stringResource(R.string.stats_acorns), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = AcornColors.InkMuted)
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${state.collected} ", fontFamily = Jua, fontSize = 30.sp, lineHeight = 38.sp)
            Text("/ $total", fontFamily = Jua, fontSize = 18.sp, lineHeight = 30.sp, color = AcornColors.InkMuted)
        }
        if (withBar) {
            Box(Modifier.padding(top = 6.dp).fillMaxWidth().height(10.dp).clip(CircleShape).background(AcornColors.MossLight)) {
                if (state.collected > 0) {
                    Box(Modifier.fillMaxWidth(state.collected.toFloat() / total).fillMaxHeight().clip(CircleShape).background(AcornColors.Forest))
                }
            }
        } else {
            Text(stringResource(R.string.home_top100), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
        }
    }
}

@Composable
private fun RecentSection(isLoggedIn: Boolean, state: HomeUiState, actions: HomeActions, horizontal: Dp) {
    val records = state.records
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = horizontal)) {
            SectionTitle(stringResource(R.string.home_recent), Modifier.weight(1f))
            if (state.recent.isNotEmpty()) {
                TextButton(onClick = actions.openRecords) { Text(stringResource(R.string.home_see_all), color = AcornColors.AcornBrown) }
            }
        }
        val pad = Modifier.padding(horizontal = horizontal)
        when {
            state.recent.isNotEmpty() -> {
                val listState = rememberLazyListState()
                LazyRow(
                    state = listState,
                    flingBehavior = rememberSnapFlingBehavior(listState),
                    contentPadding = PaddingValues(horizontal = horizontal),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.recent, key = { it.id }) { record -> RecentCard(record, onClick = { actions.openRecord(record.id) }) }
                }
                if (records.status == LoadStatus.FAILED) RetryRow(actions.retry, pad)
            }
            !isLoggedIn -> Box(pad) { EmptyCard(stringResource(R.string.home_recent_signed_out), stringResource(R.string.login_required_action), actions.login) }
            records.status in setOf(LoadStatus.IDLE, LoadStatus.LOADING) ->
                Box(pad.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            records.status == LoadStatus.FAILED -> Box(pad) {
                EmptyCard(stringResource(R.string.home_records_load_failed), stringResource(R.string.common_retry), actions.retry)
            }
            else -> Box(pad) { EmptyCard(stringResource(R.string.home_recent_empty), stringResource(R.string.home_find_mountain), actions.findMountain) }
        }
    }
}

// first photo (cover) when the record has one
@Composable
private fun RecentCard(record: SummitRecord, onClick: () -> Unit) {
    val dateFormatter = rememberDateTimeFormatter(R.string.home_recent_date_pattern)
    val shape = RoundedCornerShape(14.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.width(140.dp).clip(shape).clickable(role = Role.Button, onClick = onClick)
    ) {
        val cover = record.photos.firstOrNull()
        Box(Modifier.size(140.dp, 112.dp).clip(shape)) {
            if (cover != null) {
                SummitPhotoImage(cover, record.mountainName.hashCode(), contentDescription = null, modifier = Modifier.fillMaxSize())
            } else {
                MountainArt(seed = record.mountainName.hashCode(), modifier = Modifier.fillMaxSize())
            }
            Text(
                record.mountainName,
                fontFamily = Jua,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    // photos need a darker scrim for the white name
                    .drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (cover != null) 0.45f else 0.25f)))) }
                    .padding(start = 10.dp, end = 10.dp, bottom = 8.dp, top = 12.dp)
            )
        }
        Text(
            listOfNotNull(record.mountainName, record.mountainHeightMeters?.takeIf { it > 0 }?.let(::formatMeters)).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            listOfNotNull(record.climbedOn.format(dateFormatter), record.durationMinutes?.let { formatDuration(it) }).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = AcornColors.InkMuted
        )
    }
}

@Composable
private fun NextSection(state: HomeUiState, actions: HomeActions, horizontal: Dp, columns: Int) {
    if (state.next.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(horizontal = horizontal)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SectionTitle(stringResource(R.string.home_next), Modifier.weight(1f))
            TextButton(onClick = actions.openStamps) { Text(stringResource(R.string.nav_stamps), color = AcornColors.AcornBrown) }
        }
        Text(
            stringResource(if (state.allCollected) R.string.home_next_all_done else R.string.home_next_note),
            style = MaterialTheme.typography.bodySmall,
            color = AcornColors.InkMuted
        )
        state.next.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { NextCard(it, state.allCollected, actions.openMountain, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun NextCard(pick: NextMountain, visitedIcon: Boolean, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    val mountain = pick.mountain
    val reason = when (val r = pick.reason) {
        is NextMountain.Reason.Near -> stringResource(R.string.home_next_near, r.fromName, r.km)
        is NextMountain.Reason.InSeason -> stringResource(R.string.home_next_season, stringResource(r.season.labelRes), r.keyword)
    }
    val near = pick.reason is NextMountain.Reason.Near
    val place = listOfNotNull(
        mountain.provinces.joinToString(" · ").takeIf { it.isNotEmpty() },
        mountain.heightMeters?.let(::formatMeters)
    ).joinToString(" · ")
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .clip(CardShape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, CardShape)
            .clickable(role = Role.Button) { onOpen(mountain.id) }
            .semantics(mergeDescendants = true) { contentDescription = "${mountain.name}, $reason" }
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        StampDisc(collected = visitedIcon, size = 44.dp)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
            Text(mountain.name, fontFamily = Jua, fontSize = 18.sp, lineHeight = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (place.isNotEmpty()) Text(place, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            reason,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (near) AcornColors.Forest else SeasonInk,
            maxLines = 1,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (near) AcornColors.Surface else SeasonChip)
                .border(1.dp, if (near) AcornColors.Moss else SeasonChip, CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
private fun RetryRow(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        Text(
            stringResource(R.string.home_records_load_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

@Composable
internal fun EmptyCard(message: String, action: String, onAction: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(AcornColors.MossLight)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(colors = acornButtonColors(), onClick = onAction, modifier = Modifier.widthIn(min = 160.dp)) {
            Text(action)
        }
    }
}

private val CardShape = RoundedCornerShape(20.dp)
// season chip, same pink as the finder season tags in the mockup
private val SeasonChip = Color(0xFFF6E3E6)
private val SeasonInk = Color(0xFF7A2E4A)
