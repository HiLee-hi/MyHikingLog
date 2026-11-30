package com.myhiking.log.presentation.calendar

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.LoadStatus
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import com.myhiking.log.presentation.adaptive.WindowWidthClass
import com.myhiking.log.presentation.summit.SummitRecordCard
import com.myhiking.log.presentation.ui.LoginRequiredContent
import com.myhiking.log.presentation.ui.rememberDateTimeFormatter
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

// month grid, climbed days drawn as a small mountain (Calendar mockup). wide: grid + day list side by side
@Composable
fun CalendarScreen(
    isLoggedIn: Boolean,
    onBack: () -> Unit,
    onOpenRecord: (String) -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val wide = LocalAdaptiveLayoutInfo.current.widthClass != WindowWidthClass.Compact

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 8.dp, top = 8.dp, end = 16.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(stringResource(R.string.calendar_title), fontFamily = Jua, fontSize = 24.sp, lineHeight = 30.sp)
        }
        if (!isLoggedIn) {
            LoginRequiredContent(message = stringResource(R.string.calendar_login_required), onNavigateToLogin = onNavigateToLogin)
            return
        }
        if (wide) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp)
            ) {
                MonthCard(state, viewModel, Modifier.weight(1f).widthIn(max = 480.dp).padding(top = 4.dp))
                DayRecords(state, onOpenRecord, viewModel::retry, Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 4.dp))
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp)
            ) {
                MonthCard(state, viewModel)
                DayRecords(state, onOpenRecord, viewModel::retry)
            }
        }
    }
}

@Composable
private fun MonthCard(state: CalendarUiState, viewModel: CalendarViewModel, modifier: Modifier = Modifier) {
    val monthFormatter = rememberDateTimeFormatter(R.string.calendar_month_pattern)
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, shape)
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.onMonthChange(-1) }) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.calendar_previous_month))
            }
            Text(
                state.month.atDay(1).format(monthFormatter),
                fontFamily = Jua,
                fontSize = 20.sp,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(onClick = { viewModel.onMonthChange(1) }, enabled = state.canGoNext) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.calendar_next_month))
            }
        }
        WeekHeader()
        weeks(state.month).forEach { week ->
            Row {
                week.forEach { day ->
                    Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                climbed = day in state.days,
                                selected = day == state.selected,
                                onClick = { viewModel.onDayClick(day) }
                            )
                        }
                    }
                }
            }
        }
        Text(
            stringResource(R.string.calendar_legend),
            style = MaterialTheme.typography.bodySmall,
            color = AcornColors.InkMuted,
            modifier = Modifier.padding(start = 4.dp, top = 6.dp)
        )
    }
}

@Composable
private fun WeekHeader() {
    val labels = stringResource(R.string.calendar_weekdays).split(',')
    Row(modifier = Modifier.padding(vertical = 2.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = weekdayColor(i, AcornColors.InkMuted),
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// sunday first
private fun weekdayColor(column: Int, default: Color): Color = when (column) {
    0 -> AcornColors.Sunday
    6 -> AcornColors.Saturday
    else -> default
}

@Composable
private fun DayCell(day: LocalDate, climbed: Boolean, selected: Boolean, onClick: () -> Unit) {
    val dateFormatter = rememberDateTimeFormatter(R.string.summit_date_pattern)
    val description = if (climbed) stringResource(R.string.calendar_day_climbed, day.format(dateFormatter)) else day.format(dateFormatter)
    val today = day == LocalDate.now()
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier
            .size(width = 44.dp, height = 44.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = description
                this.selected = selected
            }
    ) {
        if (climbed) {
            MountainMark(
                front = if (selected) AcornColors.Forest else AcornColors.Moss,
                back = if (selected) AcornColors.Leaf else AcornColors.MossSoft,
                modifier = Modifier.fillMaxSize()
            )
        } else if (selected) {
            Box(Modifier.align(Alignment.Center).size(34.dp).border(1.5.dp, AcornColors.Forest, CircleShape))
        }
        Text(
            day.dayOfMonth.toString(),
            fontSize = 14.sp,
            fontWeight = if (climbed || today) FontWeight.Bold else FontWeight.Normal,
            color = when {
                climbed && selected -> AcornColors.Surface
                climbed -> AcornColors.Ink
                today -> AcornColors.Forest
                else -> weekdayColor(day.dayOfWeek.sundayFirstIndex(), AcornColors.Ink)
            },
            modifier = Modifier.align(if (climbed) Alignment.BottomCenter else Alignment.Center).padding(bottom = if (climbed) 3.dp else 0.dp)
        )
    }
}

// two peaks + snow cap, 44x40 mockup path scaled to the cell
@Composable
private fun MountainMark(front: Color, back: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val sx = size.width / 44f
        val sy = size.height / 40f
        fun p(x: Float, y: Float) = Offset(x * sx, y * sy)
        // Offset is a value class, no vararg
        fun shape(points: List<Offset>) = Path().apply {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            close()
        }
        drawPath(shape(listOf(p(20f, 38f), p(31f, 14f), p(43f, 38f))), back)
        drawPath(shape(listOf(p(1f, 38f), p(17f, 6f), p(26f, 21f), p(30f, 16f), p(39f, 38f))), front)
        drawPath(shape(listOf(p(17f, 6f), p(12.8f, 14.4f), p(15.4f, 12.8f), p(17f, 14.6f), p(18.8f, 12.8f), p(20.8f, 14.2f))), AcornColors.Cream)
    }
}

@Composable
private fun DayRecords(state: CalendarUiState, onOpenRecord: (String) -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val dayFormatter = rememberDateTimeFormatter(R.string.calendar_day_pattern)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        when {
            state.recordStatus == LoadStatus.FAILED -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.home_records_load_failed),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onRetry) { Text(stringResource(R.string.common_retry)) }
            }
            state.recordStatus != LoadStatus.LOADED && state.days.isEmpty() ->
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        val selected = state.selected
        when {
            selected != null -> {
                Text(selected.format(dayFormatter), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (state.selectedRecords.isEmpty()) {
                    Text(stringResource(R.string.calendar_day_empty), style = MaterialTheme.typography.bodyMedium, color = AcornColors.InkMuted)
                }
                state.selectedRecords.forEach { record ->
                    SummitRecordCard(record = record, showMountain = true, onClick = { onOpenRecord(record.id) })
                }
            }
            state.recordStatus == LoadStatus.LOADED ->
                Text(stringResource(R.string.calendar_month_empty), style = MaterialTheme.typography.bodyMedium, color = AcornColors.InkMuted)
        }
    }
}

// rows of 7, sunday first, null = blank cell
private fun weeks(month: YearMonth): List<List<LocalDate?>> {
    val lead = month.atDay(1).dayOfWeek.sundayFirstIndex()
    val cells = List<LocalDate?>(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    return cells.chunked(7).map { it + List(7 - it.size) { null } }
}

private fun DayOfWeek.sundayFirstIndex(): Int = value % 7
