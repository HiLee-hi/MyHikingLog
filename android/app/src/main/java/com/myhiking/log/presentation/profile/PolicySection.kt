package com.myhiking.log.presentation.profile

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.myhiking.log.BuildConfig
import com.myhiking.log.R
import com.myhiking.log.presentation.profile.license.GroupTitle
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.util.AppLogger

private sealed interface PolicyTarget {
    // opens in the browser, url differs per locale
    data class Web(@StringRes val url: Int) : PolicyTarget
    data object Licenses : PolicyTarget
}

private data class PolicyItem(@StringRes val label: Int, val target: PolicyTarget)

// terms, other policies -> add rows here
private val policyItems = listOf(
    PolicyItem(R.string.policy_privacy, PolicyTarget.Web(R.string.policy_privacy_url)),
    PolicyItem(R.string.policy_licenses, PolicyTarget.Licenses)
)

private val CardShape = RoundedCornerShape(18.dp)

// shown signed in and signed out, reviewers check it without an account
@Composable
internal fun PolicySection(onOpenLicenses: () -> Unit, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .widthIn(max = PolicyMaxWidth)
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
    ) {
        GroupTitle(stringResource(R.string.policy_title))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(CardShape)
                .background(AcornColors.Surface)
                .border(1.dp, AcornColors.Outline, CardShape)
        ) {
            policyItems.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(color = AcornColors.Outline)
                val url = (item.target as? PolicyTarget.Web)?.let { stringResource(it.url) }
                PolicyRow(
                    label = stringResource(item.label),
                    external = url != null,
                    onClick = {
                        if (url == null) {
                            onOpenLicenses()
                        } else {
                            // no browser -> ActivityNotFoundException
                            runCatching { uriHandler.openUri(url) }
                                .onFailure { AppLogger.e("PROFILE", "Failed to open policy page", it) }
                        }
                    }
                )
            }
        }
        Text(
            stringResource(R.string.profile_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)
        )
    }
}

@Composable
private fun PolicyRow(label: String, external: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        Icon(
            if (external) Icons.AutoMirrored.Filled.OpenInNew else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = if (external) stringResource(R.string.policy_opens_browser) else null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(if (external) 20.dp else 24.dp)
        )
    }
}

private val PolicyMaxWidth = 640.dp
