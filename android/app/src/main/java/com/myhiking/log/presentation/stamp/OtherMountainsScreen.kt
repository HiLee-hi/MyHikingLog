package com.myhiking.log.presentation.stamp

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.domain.model.VisitedMountain
import com.myhiking.log.presentation.adaptive.AdaptiveDimens
import com.myhiking.log.presentation.adaptive.constrainedWidth
import com.myhiking.log.presentation.mountain.formatMeters
import com.myhiking.log.presentation.ui.rememberDateTimeFormatter
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua

// mountains outside the top 100, latest climb first
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherMountainsScreen(
    onBack: () -> Unit,
    onOpenMountain: (mountainId: String, name: String) -> Unit,
    viewModel: StampsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val others = state.board.others
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.others_title), fontFamily = Jua, fontSize = 26.sp) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            if (others.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.others_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AcornColors.InkMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp)
                    )
                }
            } else {
                item {
                    Text(
                        stringResource(R.string.others_summary, others.size, state.board.otherRecordCount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AcornColors.InkMuted,
                        modifier = Modifier.constrainedWidth(AdaptiveDimens.ReadableMaxWidth).padding(bottom = 2.dp)
                    )
                }
                items(others, key = { it.mountainId }) { mountain ->
                    OtherMountainCard(mountain, onClick = { onOpenMountain(mountain.mountainId, mountain.name) })
                }
            }
        }
    }
}

@Composable
private fun OtherMountainCard(mountain: VisitedMountain, onClick: () -> Unit) {
    val dateFormatter = rememberDateTimeFormatter(R.string.summit_date_pattern)
    val details = listOfNotNull(
        mountain.provinces.joinToString(" · ").takeIf { it.isNotEmpty() },
        mountain.heightMeters?.takeIf { it > 0 }?.let(::formatMeters),
        stringResource(R.string.others_last_climbed, mountain.lastClimbedOn.format(dateFormatter))
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .constrainedWidth(AdaptiveDimens.ReadableMaxWidth)
            .card()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        StampDisc(collected = true, size = 44.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    mountain.name,
                    fontFamily = Jua,
                    fontSize = 20.sp,
                    lineHeight = 26.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(R.string.mountain_my_summits_count, mountain.count),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = AcornColors.Forest
                )
            }
            Text(details.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
        }
    }
}
