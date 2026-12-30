package com.myhiking.log.presentation.profile.license

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myhiking.log.R
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import com.myhiking.log.util.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// keep text readable on tablets
private val ContentMaxWidth = 640.dp
private val CardShape = RoundedCornerShape(18.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SubScreenTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title, fontFamily = Jua, fontSize = 22.sp) },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

@Composable
fun LicensesScreen(onBack: () -> Unit, onOpen: (String) -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(stringResource(R.string.licenses_title), onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Text(
                    stringResource(R.string.licenses_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()
                )
            }
            items(openSourceLicenseGroups, key = { it.title }) { group ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()
                ) {
                    GroupTitle(stringResource(group.title))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CardShape)
                            .background(AcornColors.Surface)
                            .border(1.dp, AcornColors.Outline, CardShape)
                    ) {
                        group.items.forEachIndexed { i, license ->
                            if (i > 0) HorizontalDivider(color = AcornColors.Outline)
                            LicenseRow(license, onClick = { onOpen(license.id) })
                        }
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.licenses_data_source),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(start = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun GroupTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun LicenseRow(license: OpenSourceLicense, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(start = 18.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(license.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                license.owner + " · " + stringResource(license.licenseName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun LicenseDetailScreen(licenseId: String, onBack: () -> Unit) {
    val license = findOpenSourceLicense(licenseId)
    val context = LocalContext.current
    // null = loading
    val paragraphs by produceState<List<String>?>(null, license) {
        value = license?.let { withContext(Dispatchers.IO) { licenseParagraphs(context.readLicense(it.text)) } } ?: emptyList()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubScreenTopBar(license?.name ?: stringResource(R.string.licenses_title), onBack)
        if (license == null) return@Column
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(bottom = 4.dp)
                ) {
                    Text(license.copyright, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stringResource(license.licenseName),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AcornColors.MossLight)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            val loaded = paragraphs
            if (loaded == null) {
                item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else {
                items(loaded) { paragraph ->
                    Text(
                        paragraph,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth()
                    )
                }
            }
        }
    }
}

private fun Context.readLicense(text: LicenseText): String = runCatching {
    when (text) {
        is LicenseText.Raw -> resources.openRawResource(text.id).bufferedReader().use { it.readText() }
        is LicenseText.Assets -> text.paths.joinToString("\n\n") { path -> assets.open(path).bufferedReader().use { it.readText() } }
    }
}.getOrElse { e ->
    AppLogger.e("LICENSES", "Failed to read license text", e)
    ""
}
