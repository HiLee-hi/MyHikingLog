package com.myhiking.log.presentation.stamp

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.domain.model.Stamp
import com.myhiking.log.domain.model.StampBoard
import com.myhiking.log.domain.model.StampFilter
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.myhiking.log.presentation.adaptive.WindowWidthClass
import com.myhiking.log.presentation.ui.LoginRequiredContent
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua

private val FILTERS = listOf(
    StampFilter.ALL to R.string.stamps_filter_all,
    StampFilter.COLLECTED to R.string.stamps_filter_collected,
    StampFilter.NOT_YET to R.string.stamps_filter_not_yet
)

// phone: one grid with the header on top. wide: side panel + grid (FoldStamps mockup)
@Composable
fun StampsScreen(
    isLoggedIn: Boolean,
    onNavigateToLogin: () -> Unit,
    onOpenMountain: (mountainId: String) -> Unit,
    onOpenOthers: () -> Unit,
    onOpenMap: () -> Unit,
    viewModel: StampsViewModel = hiltViewModel()
) {
    if (!isLoggedIn) {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            Title(modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp))
            LoginRequiredContent(
                message = stringResource(R.string.stamps_login_required),
                onNavigateToLogin = onNavigateToLogin
            )
        }
        return
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val wide = LocalAdaptiveLayoutInfo.current.widthClass != WindowWidthClass.Compact
    if (wide) {
        WideStamps(state, viewModel, onOpenMountain, onOpenOthers, onOpenMap)
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(StampCellMinWidth),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize().statusBarsPadding()
        ) {
            fullLine { TitleRow(onOpenMap) }
            // nothing to count until the top 100 list is in
            if (state.ready) {
                fullLine { ProgressCard(state.board, showGoal = false) }
                if (state.board.others.isNotEmpty()) fullLine { OthersRow(state.board, onOpenOthers) }
            }
            if (state.ready) fullLine {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FILTERS.forEach { (filter, label) ->
                        StampFilterChip(
                            label = stringResource(label),
                            selected = state.filter == filter,
                            onClick = { viewModel.onFilterChange(filter) }
                        )
                    }
                }
            }
            stampItems(state, viewModel, onOpenMountain)
        }
    }
}

@Composable
private fun WideStamps(
    state: StampsUiState,
    viewModel: StampsViewModel,
    onOpenMountain: (String) -> Unit,
    onOpenOthers: () -> Unit,
    onOpenMap: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        modifier = Modifier.fillMaxSize().statusBarsPadding().padding(start = 28.dp, end = 28.dp)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.width(240.dp).fillMaxHeight().verticalScroll(rememberScrollState()).padding(vertical = 20.dp)
        ) {
            TitleRow(onOpenMap)
            if (state.ready) {
                ProgressCard(state.board, showGoal = true)
                if (state.board.others.isNotEmpty()) OthersRow(state.board, onOpenOthers)
            }
            if (state.ready) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FILTERS.forEach { (filter, label) ->
                    StampFilterChip(
                        label = stringResource(R.string.stamps_filter_with_count, stringResource(label), state.board.filter(filter).size),
                        selected = state.filter == filter,
                        onClick = { viewModel.onFilterChange(filter) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(StampCellMinWidth + 4.dp),
            contentPadding = PaddingValues(top = 26.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            stampItems(state, viewModel, onOpenMountain)
        }
    }
}

private val StampCellMinWidth = 60.dp

private fun LazyGridScope.fullLine(content: @Composable () -> Unit) =
    item(span = { GridItemSpan(maxLineSpan) }) { content() }

// status rows + stamps
private fun LazyGridScope.stampItems(state: StampsUiState, viewModel: StampsViewModel, onOpenMountain: (String) -> Unit) {
    when {
        state.loading -> fullLine { Loading() }
        state.failed -> fullLine {
            StatusRow(stringResource(R.string.stamps_load_failed), onRetry = viewModel::load)
        }
        else -> {
            if (state.recordStatus == LoadStatus.FAILED) fullLine {
                StatusRow(stringResource(R.string.home_records_load_failed), onRetry = viewModel::retryRecords)
            }
            if (state.recordStatus == LoadStatus.LOADING && state.board.collected == 0) fullLine { Loading() }
            val shown = state.shown
            if (shown.isEmpty()) fullLine {
                Text(
                    stringResource(
                        if (state.filter == StampFilter.COLLECTED) R.string.stamps_filter_empty_collected else R.string.stamps_filter_empty_not_yet
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = AcornColors.InkMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                )
            }
            items(shown, key = { it.mountain.id }) { stamp ->
                StampCell(stamp, onClick = { onOpenMountain(stamp.mountain.id) })
            }
        }
    }
}

@Composable
private fun Title(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.stamps_title),
        fontFamily = Jua,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        modifier = modifier
    )
}

// title + map button (Step5Stamps mockup)
@Composable
private fun TitleRow(onOpenMap: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Title(modifier = Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(CircleShape)
                .background(AcornColors.Surface)
                .border(1.dp, AcornColors.Outline, CircleShape)
                .clickable(role = Role.Button, onClick = onOpenMap)
                .padding(start = 10.dp, end = 14.dp)
        ) {
            Icon(Icons.Default.Map, contentDescription = null, tint = AcornColors.Forest, modifier = Modifier.size(20.dp))
            Text(stringResource(R.string.stamps_map_open), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ProgressCard(board: StampBoard, showGoal: Boolean) {
    val total = board.stamps.size
    val collected = board.collected
    val fraction = if (total == 0) 0f else collected.toFloat() / total
    val description = stringResource(R.string.stamps_progress_description, collected)
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .card()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        val count = buildAnnotatedString {
            append("$collected ")
            withStyle(SpanStyle(fontSize = if (showGoal) 18.sp else 16.sp, color = AcornColors.InkMuted)) { append("/ $total") }
        }
        if (showGoal) {
            Label(R.string.stamps_collected_label)
            Text(count, fontFamily = Jua, fontSize = 40.sp, lineHeight = 44.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(R.string.stamps_collected_label, Modifier.weight(1f))
                Text(count, fontFamily = Jua, fontSize = 26.sp, lineHeight = 32.sp)
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(CircleShape)
                .background(AcornColors.MossLight)
                .semantics {
                    contentDescription = description
                    progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
                }
        ) {
            if (collected > 0) {
                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(AcornColors.Forest))
            }
        }
        if (showGoal && total > 0) {
            // goals every 10 mountains
            val goal = minOf((collected / 10 + 1) * 10, total)
            Text(
                if (collected >= total) stringResource(R.string.stamps_all_collected)
                else stringResource(R.string.stamps_next_goal, goal, goal - collected),
                style = MaterialTheme.typography.bodySmall,
                color = AcornColors.InkMuted
            )
        }
    }
}

@Composable
private fun Label(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(text),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = AcornColors.InkMuted,
        modifier = modifier
    )
}

@Composable
private fun OthersRow(board: StampBoard, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .card()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(36.dp).clip(CircleShape).background(AcornColors.MossLight)
        ) {
            Image(painterResource(R.drawable.ic_stamp_acorn_color), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                stringResource(R.string.stamps_others_title, board.others.size),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                stringResource(R.string.stamps_others_subtitle, board.otherRecordCount),
                style = MaterialTheme.typography.bodySmall,
                color = AcornColors.InkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = AcornColors.InkMuted)
    }
}

@Composable
private fun StampFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = CircleShape
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        shape = shape,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = AcornColors.Surface,
            selectedContainerColor = AcornColors.Moss,
            selectedLabelColor = AcornColors.Ink
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = AcornColors.Outline,
            selectedBorderColor = AcornColors.Moss
        ),
        modifier = modifier.heightIn(min = 36.dp)
    )
}

// forest circle when collected, dashed when not. badge only for 2+ climbs
@Composable
private fun StampCell(stamp: Stamp, onClick: () -> Unit) {
    val name = stamp.mountain.name
    val description = if (stamp.collected) {
        stringResource(R.string.stamps_stamp_collected, name, stamp.count)
    } else {
        stringResource(R.string.stamps_stamp_not_yet, name)
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description }
            .padding(vertical = 4.dp)
    ) {
        Box {
            StampDisc(collected = stamp.collected, size = 54.dp)
            if (stamp.count > 1) {
                CountBadge(stamp.count, modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp))
            }
        }
        Text(
            name,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (stamp.collected) FontWeight.Bold else FontWeight.Normal,
            color = if (stamp.collected) AcornColors.Ink else AcornColors.InkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun StampDisc(collected: Boolean, size: Dp) {
    val modifier = Modifier.size(size).clip(CircleShape)
    Box(
        contentAlignment = Alignment.Center,
        modifier = if (collected) {
            modifier.background(AcornColors.Forest)
        } else {
            modifier.drawBehind {
                val stroke = 1.5.dp.toPx()
                drawCircle(
                    color = AcornColors.StampOutline,
                    radius = (this.size.minDimension - stroke) / 2,
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())))
                )
            }
        }
    ) {
        Image(
            painterResource(if (collected) R.drawable.ic_stamp_acorn else R.drawable.ic_stamp_acorn_empty),
            contentDescription = null,
            modifier = Modifier.size(if (collected) size * 0.56f else size * 0.44f)
        )
    }
}

@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 22.dp)
            .widthIn(min = 22.dp)
            .clip(CircleShape)
            .background(AcornColors.Cream)
            .padding(2.dp)
            .clip(CircleShape)
            .background(AcornColors.AcornBrown)
            .padding(horizontal = 5.dp)
    ) {
        Text(
            if (count > 99) "99+" else count.toString(),
            color = AcornColors.Surface,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
private fun StatusRow(message: String, onRetry: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
    }
}

internal fun Modifier.card(): Modifier {
    val shape = RoundedCornerShape(20.dp)
    return clip(shape).background(AcornColors.Surface).border(1.dp, AcornColors.Outline, shape)
}
