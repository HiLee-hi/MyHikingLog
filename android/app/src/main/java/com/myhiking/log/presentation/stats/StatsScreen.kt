package com.myhiking.log.presentation.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.RegionGroup
import com.myhiking.log.domain.model.Season
import com.myhiking.log.domain.model.SummitStats
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.myhiking.log.presentation.adaptive.WindowWidthClass
import com.myhiking.log.presentation.mountain.formatMeters
import com.myhiking.log.presentation.mountain.labelRes
import com.myhiking.log.presentation.ui.LoginRequiredContent
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import java.time.LocalDate
import java.util.Locale

// phone: cards + charts stacked. wide: 3 cards in a row, charts side by side (FoldStats mockup)
@Composable
fun StatsScreen(
    isLoggedIn: Boolean,
    onNavigateToLogin: () -> Unit,
    viewModel: StatsViewModel = hiltViewModel()
) {
    if (!isLoggedIn) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Title(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp))
            LoginRequiredContent(
                message = stringResource(R.string.stats_login_required),
                onNavigateToLogin = onNavigateToLogin
            )
        }
        return
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val wide = LocalAdaptiveLayoutInfo.current.widthClass != WindowWidthClass.Compact
    val stats = state.stats

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = if (wide) 28.dp else 20.dp, vertical = 20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Title(modifier = Modifier.weight(1f))
            if (stats != null) YearChip(state, stats.year, onPick = viewModel::onPeriodChange)
        }
        when {
            stats != null -> {
                if (state.recordStatus == LoadStatus.FAILED) RetryRow(viewModel::retry)
                if (wide) WideStats(state, stats) else PhoneStats(stats)
            }
            state.recordStatus == LoadStatus.FAILED -> RetryRow(viewModel::retry)
            state.empty -> Text(
                stringResource(R.string.stats_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = AcornColors.InkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
            )
            else -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
    }
}

@Composable
private fun PhoneStats(stats: SummitStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        DoneCard(stats, Modifier.weight(1f).fillMaxHeight())
        HeightCard(stats, Modifier.weight(1f).fillMaxHeight())
    }
    SeasonCard(stats, barMaxHeight = 80.dp)
    RegionCard(stats)
}

@Composable
private fun WideStats(state: StatsUiState, stats: SummitStats) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        DoneCard(stats, Modifier.weight(1f).fillMaxHeight())
        HeightCard(stats, Modifier.weight(1f).fillMaxHeight())
        AcornCard(state.collected, state.top100Total, Modifier.weight(1f).fillMaxHeight())
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.height(IntrinsicSize.Min)) {
        SeasonCard(stats, barMaxHeight = 160.dp, modifier = Modifier.weight(1f).fillMaxHeight())
        RegionCard(stats, modifier = Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun Title(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.stats_title), fontFamily = Jua, fontSize = 26.sp, lineHeight = 32.sp, modifier = modifier)
}

// 전체 + years with records, record count on the right
@Composable
private fun YearChip(state: StatsUiState, year: Int?, onPick: (StatsPeriod) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(AcornColors.Surface)
                .border(1.dp, if (open) AcornColors.Forest else AcornColors.Outline, CircleShape)
                .clickable(role = Role.DropdownList) { open = true }
                .padding(start = 14.dp, end = 8.dp)
        ) {
            Text(periodLabel(year), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Icon(Icons.Default.ArrowDropDown, contentDescription = null, tint = AcornColors.InkMuted)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = AcornColors.Surface
        ) {
            val options = listOf<Pair<Int?, Int>>(null to state.totalRecords) + state.years.map { it to (state.yearRecords[it] ?: 0) }
            options.forEach { (option, count) ->
                val selected = option == year
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.width(120.dp)) {
                            Text(
                                periodLabel(option),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                stringResource(R.string.stats_year_records, count),
                                style = MaterialTheme.typography.bodySmall,
                                color = AcornColors.InkMuted
                            )
                        }
                    },
                    onClick = {
                        open = false
                        onPick(option?.let { StatsPeriod.Year(it) } ?: StatsPeriod.All)
                    },
                    modifier = if (selected) Modifier.background(AcornColors.MossLight) else Modifier
                )
            }
        }
    }
}

@Composable
private fun periodLabel(year: Int?): String =
    if (year == null) stringResource(R.string.stats_all) else stringResource(R.string.stats_year, year)

@Composable
private fun DoneCard(stats: SummitStats, modifier: Modifier = Modifier) {
    val label = when (stats.year) {
        null -> stringResource(R.string.stats_done_all)
        LocalDate.now().year -> stringResource(R.string.stats_done_this_year)
        else -> stringResource(R.string.stats_done_in_year, stats.year)
    }
    NumberCard(
        label = label,
        value = stringResource(R.string.stats_mountains, stats.mountains),
        notes = listOfNotNull(
            stringResource(R.string.stats_records, stats.records),
            stats.previousYearMountains?.let { prev ->
                val diff = stats.mountains - prev
                when {
                    diff > 0 -> stringResource(R.string.stats_compare_more, diff)
                    diff < 0 -> stringResource(R.string.stats_compare_less, -diff)
                    else -> stringResource(R.string.stats_compare_same)
                }
            }
        ),
        highlight = true,
        modifier = modifier
    )
}

@Composable
private fun HeightCard(stats: SummitStats, modifier: Modifier = Modifier) {
    NumberCard(
        label = stringResource(R.string.stats_height),
        value = formatMeters(stats.heightMeters),
        notes = listOfNotNull(
            stats.everestTimes.takeIf { it >= 0.1 }?.let {
                stringResource(R.string.stats_everest, String.format(Locale.US, "%.1f", it))
            }
        ),
        modifier = modifier
    )
}

@Composable
private fun AcornCard(collected: Int, total: Int, modifier: Modifier = Modifier) {
    NumberCard(
        label = stringResource(R.string.stats_acorns),
        value = "$collected / $total",
        notes = listOf(stringResource(R.string.stats_acorns_note)),
        modifier = modifier
    )
}

@Composable
private fun NumberCard(label: String, value: String, notes: List<String>, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val noteColor = if (highlight) AcornColors.ForestDeep else AcornColors.InkMuted
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(CardShape)
            .background(if (highlight) AcornColors.Moss else AcornColors.Surface)
            .then(if (highlight) Modifier else Modifier.border(1.dp, AcornColors.Outline, CardShape))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (highlight) AcornColors.Ink else AcornColors.InkMuted
        )
        Text(value, fontFamily = Jua, fontSize = 30.sp, lineHeight = 38.sp)
        notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = noteColor) }
    }
}

@Composable
private fun SeasonCard(stats: SummitStats, barMaxHeight: Dp, modifier: Modifier = Modifier) {
    val max = stats.seasons.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    val top = stats.seasons.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
    ChartCard(title = stringResource(R.string.stats_seasons), modifier = modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.fillMaxWidth()
        ) {
            Season.entries.forEach { season ->
                val count = stats.seasons[season] ?: 0
                val label = stringResource(season.labelRes)
                val description = stringResource(R.string.stats_season_description, label, count)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f).clearAndSetSemantics { contentDescription = description }
                ) {
                    Text(count.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(barMaxHeight * (count.toFloat() / max) + MinBar)
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(if (season == top) AcornColors.Forest else AcornColors.Moss)
                    )
                    Text(label, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
                }
            }
        }
    }
}

@Composable
private fun RegionCard(stats: SummitStats, modifier: Modifier = Modifier) {
    val max = stats.regions.values.maxOrNull()?.coerceAtLeast(1) ?: 1
    ChartCard(
        title = stringResource(R.string.stats_regions),
        note = stringResource(R.string.stats_regions_note),
        modifier = modifier
    ) {
        RegionGroup.entries.forEach { group ->
            val count = stats.regions[group] ?: 0
            val ink = if (count > 0) AcornColors.Ink else AcornColors.StampOutline
            val label = stringResource(group.labelRes)
            val description = stringResource(R.string.stats_region_description, label, count)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.clearAndSetSemantics { contentDescription = description }
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = ink, modifier = Modifier.width(dimensionResource(R.dimen.stats_region_label_width)))
                Box(Modifier.weight(1f).height(12.dp).clip(CircleShape).background(AcornColors.MossLight)) {
                    if (count > 0) {
                        Box(Modifier.fillMaxWidth(count.toFloat() / max).fillMaxHeight().clip(CircleShape).background(AcornColors.Leaf))
                    }
                }
                Text(
                    stringResource(R.string.stats_region_count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(40.dp)
                )
            }
        }
    }
}

@Composable
private fun ChartCard(title: String, modifier: Modifier = Modifier, note: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, CardShape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
        }
        content()
    }
}

@Composable
private fun RetryRow(onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(
            stringResource(R.string.home_records_load_failed),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

internal val Season.labelRes: Int
    get() = when (this) {
        Season.SPRING -> R.string.season_spring
        Season.SUMMER -> R.string.season_summer
        Season.AUTUMN -> R.string.season_autumn
        Season.WINTER -> R.string.season_winter
    }

private val CardShape = RoundedCornerShape(20.dp)
// zero still shows a sliver
private val MinBar = 6.dp
