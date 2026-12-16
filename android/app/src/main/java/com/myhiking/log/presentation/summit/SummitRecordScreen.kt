package com.myhiking.log.presentation.summit

import androidx.compose.foundation.background
import kotlinx.coroutines.launch
import com.myhiking.log.presentation.adaptive.WindowWidthClass
import com.myhiking.log.presentation.adaptive.LocalAdaptiveLayoutInfo
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.presentation.adaptive.AdaptiveDimens
import com.myhiking.log.presentation.adaptive.constrainedWidth
import com.myhiking.log.presentation.mountain.formatMeters
import com.myhiking.log.presentation.ui.rememberDateTimeFormatter
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import kotlinx.coroutines.flow.first

// read-only record, edit icon -> editor
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SummitRecordScreen(
    onBack: () -> Unit,
    onEdit: (recordId: String) -> Unit,
    viewModel: SummitRecordViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // deleted from the editor -> close instead of showing "not found"
    var wasShown by rememberSaveable { mutableStateOf(false) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(state) {
        if (state is SummitRecordUiState.Shown) wasShown = true
        if (state is SummitRecordUiState.Missing && wasShown) {
            // back from the editor the entry isn't resumed yet -> onBack would be dropped
            lifecycle.currentStateFlow.first { it.isAtLeast(Lifecycle.State.RESUMED) }
            onBack()
        }
    }

    // photo index open in the full screen viewer
    var viewerStart by rememberSaveable { mutableStateOf<Int?>(null) }

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(stringResource(R.string.record_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (state is SummitRecordUiState.Shown) {
                        IconButton(onClick = { onEdit(viewModel.id) }) {
                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.record_edit))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
            when (val current = state) {
                is SummitRecordUiState.Shown -> RecordContent(current.record, onOpenPhoto = { viewerStart = it })
                SummitRecordUiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                SummitRecordUiState.Missing -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.summit_error_not_found), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        // over the top bar too -> full screen
        val shown = state as? SummitRecordUiState.Shown
        val start = viewerStart
        if (shown != null && start != null && shown.record.photos.isNotEmpty()) {
            val record = shown.record
            val dateFormatter = rememberDateTimeFormatter(R.string.summit_date_pattern)
            PhotoViewer(
                photos = record.photos,
                seed = record.mountainName.hashCode(),
                start = start.coerceIn(0, record.photos.lastIndex),
                caption = "${record.mountainName} · ${record.climbedOn.format(dateFormatter)}",
                onDismiss = { viewerStart = null }
            )
        }
    }
}

@Composable
private fun RecordContent(record: SummitRecord, onOpenPhoto: (Int) -> Unit) {
    val wide = LocalAdaptiveLayoutInfo.current.widthClass != WindowWidthClass.Compact
    val seed = record.mountainName.hashCode()
    val pagerState = rememberPagerState { record.photos.size }
    val scope = rememberCoroutineScope()

    if (wide && record.photos.isNotEmpty()) {
        // fold / tablet: photo left, record right
        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1.1f).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 32.dp)
            ) {
                PhotoPager(
                    record.photos, seed, pagerState, onOpen = onOpenPhoto,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(20.dp))
                )
                if (record.photos.size > 1) {
                    PhotoThumbs(record.photos, seed, pagerState.currentPage, AcornColors.Forest, 64.dp) { i ->
                        scope.launch { pagerState.animateScrollToPage(i) }
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 4.dp, bottom = 32.dp)
            ) {
                RecordDetails(record, factsPerRow = 2)
            }
        }
    } else {
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)
        ) {
            if (record.photos.isNotEmpty()) {
                // full width, 4:3, capped on landscape phones
                PhotoPager(
                    record.photos, seed, pagerState, onOpen = onOpenPhoto,
                    modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).heightIn(max = 420.dp)
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp)
            ) {
                RecordDetails(record, factsPerRow = 3)
            }
        }
    }
}

@Composable
private fun RecordDetails(record: SummitRecord, factsPerRow: Int) {
    val dateFormatter = rememberDateTimeFormatter(R.string.summit_date_pattern)
    val facts = listOfNotNull(
        record.mountainHeightMeters?.takeIf { it > 0 }?.let { stringResource(R.string.record_height) to formatMeters(it) },
        record.durationMinutes?.let { stringResource(R.string.summit_duration) to formatDuration(it) },
        record.weather?.let { stringResource(R.string.summit_weather) to stringResource(it.labelRes) },
        record.companion?.let { stringResource(R.string.summit_companion) to stringResource(it.labelRes) }
    )
    Column(modifier = Modifier.constrainedWidth(AdaptiveDimens.ReadableMaxWidth), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(record.mountainName, fontFamily = Jua, fontSize = 30.sp, lineHeight = 38.sp, modifier = Modifier.weight(1f, fill = false))
            if (record.isTop100) {
                Text(
                    stringResource(R.string.mountain_badge_top100),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(AcornColors.Moss).padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }
        Text(record.climbedOn.format(dateFormatter), style = MaterialTheme.typography.bodyLarge, color = AcornColors.InkMuted)
        record.rating?.let { RatingStars(rating = it, size = 22.dp) }
    }
    if (facts.isNotEmpty()) {
        // like the mountain detail cards
        Column(modifier = Modifier.constrainedWidth(AdaptiveDimens.ReadableMaxWidth), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            facts.chunked(factsPerRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (label, value) -> FactCard(label, value, Modifier.weight(1f)) }
                    repeat(factsPerRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    record.course?.let { TextSection(stringResource(R.string.summit_course), it) }
    record.comment?.let { TextSection(stringResource(R.string.summit_comment), it) }
}

@Composable
private fun FactCard(label: String, value: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(shape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, shape)
            .padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun TextSection(title: String, body: String) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier = Modifier.constrainedWidth(AdaptiveDimens.ReadableMaxWidth), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            body,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(AcornColors.Surface)
                .border(1.dp, AcornColors.Outline, shape)
                .padding(horizontal = 16.dp, vertical = 14.dp)
        )
    }
}
