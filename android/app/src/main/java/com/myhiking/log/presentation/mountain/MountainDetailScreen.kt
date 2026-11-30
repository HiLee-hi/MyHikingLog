package com.myhiking.log.presentation.mountain

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.myhiking.log.R
import com.myhiking.log.presentation.adaptive.AdaptiveDimens
import com.myhiking.log.presentation.adaptive.constrainedWidth

// stamp board -> one mountain, same pane as the mountains tab
@Composable
fun MountainDetailScreen(
    isLoggedIn: Boolean,
    onBack: () -> Unit,
    onRecordSummit: (mountainId: String) -> Unit,
    onOpenRecord: (recordId: String) -> Unit,
    onNavigateToLogin: () -> Unit,
    viewModel: MountainDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val records by viewModel.records.collectAsStateWithLifecycle()
    val mountain = state.mountain
    when {
        mountain != null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = Modifier.constrainedWidth(AdaptiveDimens.ReadableMaxWidth)) {
                MountainDetailPane(
                    mountain = mountain,
                    photos = state.photos,
                    records = if (isLoggedIn) records.forMountain(mountain.id) else emptyList(),
                    showBack = true,
                    onBack = onBack,
                    onRecordSummit = { if (isLoggedIn) onRecordSummit(mountain.id) else onNavigateToLogin() },
                    onOpenRecord = onOpenRecord
                )
            }
        }
        else -> Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)
            ) {
                if (state.loading) {
                    CircularProgressIndicator()
                } else {
                    Text(stringResource(R.string.mountain_load_failed), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = viewModel::load) { Text(stringResource(R.string.common_retry)) }
                }
            }
        }
    }
}
