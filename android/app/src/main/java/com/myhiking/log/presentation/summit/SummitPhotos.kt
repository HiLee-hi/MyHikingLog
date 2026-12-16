package com.myhiking.log.presentation.summit

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.DisposableEffect
import androidx.activity.compose.BackHandler
import android.app.Activity
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.core.view.WindowCompat
import androidx.compose.ui.platform.LocalView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.zIndex
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.myhiking.log.R
import com.myhiking.log.domain.model.SummitPhoto
import com.myhiking.log.domain.model.SummitRecord
import com.myhiking.log.presentation.mountain.MountainArt
import com.myhiking.log.presentation.ui.UiText
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.presentation.ui.theme.Jua
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

// file not on this device yet -> mountain art stand-in
@Composable
fun SummitPhotoImage(photo: SummitPhoto, seed: Int, contentDescription: String?, modifier: Modifier = Modifier) {
    if (photo.uri == null) {
        MountainArt(seed = seed, modifier = modifier)
    } else {
        AsyncImage(
            model = photo.uri,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }
}

// editor: thumbnails + add tile, long-press drag to reorder
@Composable
fun EditorPhotoSection(
    photos: List<SummitPhoto>,
    importing: Boolean,
    enabled: Boolean,
    seed: Int,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onMove: (from: Int, to: Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.summit_photos),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Text(
                stringResource(R.string.summit_photos_count, photos.size, SummitRecord.MAX_PHOTOS),
                style = MaterialTheme.typography.bodyMedium,
                color = AcornColors.InkMuted
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 5 tiles always fit in one row -> no scroll fighting the drag
            val gap = 8.dp
            val tile = min(TileMax, (maxWidth - gap * (SummitRecord.MAX_PHOTOS - 1)) / SummitRecord.MAX_PHOTOS)
            PhotoRow(photos, importing, enabled, seed, tile, gap, onAdd, onRemove, onMove)
        }
        Text(stringResource(R.string.summit_photos_hint), style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
    }
}

private val TileMax = 76.dp

@Composable
private fun PhotoRow(
    photos: List<SummitPhoto>,
    importing: Boolean,
    enabled: Boolean,
    seed: Int,
    tile: Dp,
    gap: Dp,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit,
    onMove: (from: Int, to: Int) -> Unit
) {
    val stepPx = with(LocalDensity.current) { (tile + gap).toPx() }
    val haptics = LocalHapticFeedback.current
    val current by rememberUpdatedState(photos)
    val move by rememberUpdatedState(onMove)
    var dragging by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val shape = RoundedCornerShape(14.dp)

    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        photos.forEachIndexed { index, photo ->
            // keyed -> the dragged item keeps its gesture while it moves
            key(photo.id) {
                val isDragged = dragging == photo.id
                val label = stringResource(R.string.summit_photo_item, index + 1)
                val moveEarlier = stringResource(R.string.summit_photo_move_earlier)
                val moveLater = stringResource(R.string.summit_photo_move_later)
                Box(
                    modifier = Modifier
                        .size(tile)
                        .zIndex(if (isDragged) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (isDragged) offset else 0f
                            val lift = if (isDragged) 1.06f else 1f
                            scaleX = lift
                            scaleY = lift
                            shadowElevation = if (isDragged) 8.dp.toPx() else 0f
                            this.shape = shape
                            clip = true
                        }
                        .semantics {
                            contentDescription = label
                            // talkback has no drag -> move actions
                            customActions = buildList {
                                if (index > 0) add(CustomAccessibilityAction(moveEarlier) { move(index, index - 1); true })
                                if (index < photos.lastIndex) add(CustomAccessibilityAction(moveLater) { move(index, index + 1); true })
                            }
                        }
                        .pointerInput(photo.id, enabled) {
                            if (!enabled) return@pointerInput
                            // own index copy: list state lags a frame behind the moves
                            var at = 0
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    dragging = photo.id
                                    offset = 0f
                                    at = current.indexOfFirst { it.id == photo.id }
                                },
                                onDrag = { change, amount ->
                                    change.consume()
                                    offset += amount.x
                                    // past half a slot -> swap, keep the finger offset. loop: fast flings skip slots
                                    while (offset > stepPx / 2 && at in 0 until current.lastIndex) {
                                        move(at, at + 1)
                                        offset -= stepPx
                                        at++
                                    }
                                    while (offset < -stepPx / 2 && at > 0) {
                                        move(at, at - 1)
                                        offset += stepPx
                                        at--
                                    }
                                },
                                onDragEnd = { dragging = null; offset = 0f },
                                onDragCancel = { dragging = null; offset = 0f }
                            )
                        }
                ) {
                    SummitPhotoImage(photo, seed + index, contentDescription = null, modifier = Modifier.fillMaxSize())
                    if (index == 0) {
                        Text(
                            stringResource(R.string.summit_photo_cover),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = AcornColors.Ink,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(AcornColors.Moss)
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    // 36dp touch area, 24dp dot
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(36.dp)
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.summit_photo_remove, index + 1)
                            ) { onRemove(photo.id) }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(24.dp).clip(CircleShape).background(AcornColors.Ink.copy(alpha = 0.72f))
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.summit_photo_remove, index + 1),
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
        if (photos.size < SummitRecord.MAX_PHOTOS) {
            AddTile(tile, importing, enabled, onAdd)
        }
    }
}

@Composable
private fun AddTile(size: Dp, importing: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val description = stringResource(R.string.summit_photo_add_description)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(AcornColors.Surface)
            .drawBehind {
                drawRoundRect(
                    color = AcornColors.StampOutline,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))),
                    cornerRadius = CornerRadius(14.dp.toPx())
                )
            }
            .clickable(enabled = enabled && !importing, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description }
    ) {
        if (importing) {
            CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = AcornColors.AcornBrown, modifier = Modifier.size(24.dp))
            Text(stringResource(R.string.summit_photo_add), style = MaterialTheme.typography.labelMedium, color = AcornColors.InkMuted)
        }
    }
}

// camera + gallery launchers, picked uris as strings
class PhotoPickers(val openCamera: () -> Unit, val openGallery: (left: Int) -> Unit)

@Composable
fun rememberPhotoPickers(onPicked: (List<String>) -> Unit, onError: (UiText) -> Unit): PhotoPickers {
    val context = LocalContext.current
    val picked by rememberUpdatedState(onPicked)
    // survives the camera app killing us
    var shot by rememberSaveable { mutableStateOf<String?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = shot
        shot = null
        if (ok && uri != null) picked(listOf(uri))
    }
    val pickOne = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) picked(listOf(uri.toString()))
    }
    val pickMany = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(SummitRecord.MAX_PHOTOS)) { uris ->
        if (uris.isNotEmpty()) picked(uris.map(Uri::toString))
    }
    return remember(camera, pickOne, pickMany) {
        PhotoPickers(
            openCamera = {
                val uri = cameraTarget(context)
                shot = uri.toString()
                try {
                    camera.launch(uri)
                } catch (e: ActivityNotFoundException) {
                    shot = null
                    onError(UiText.Resource(R.string.summit_photo_camera_unavailable))
                }
            },
            openGallery = { left ->
                val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                // multiple picker needs max >= 2
                if (left <= 1) pickOne.launch(request) else pickMany.launch(request)
            }
        )
    }
}

// cache/camera/<uuid>.jpg, old shots cleared first
private fun cameraTarget(context: Context): Uri {
    val dir = File(context.cacheDir, "camera").apply {
        listFiles()?.forEach { it.delete() }
        mkdirs()
    }
    val file = File(dir, "${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.camera", file)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddPhotoSheet(left: Int, onCamera: () -> Unit, onGallery: () -> Unit, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    // hide animation first, then the action
    val pick: (() -> Unit) -> Unit = { action ->
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
            action()
        }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = AcornColors.Cream) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 32.dp)
        ) {
            Text(stringResource(R.string.summit_photo_sheet_title), fontFamily = Jua, style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.summit_photo_sheet_remaining, left),
                style = MaterialTheme.typography.bodyMedium,
                color = AcornColors.InkMuted,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            SheetOption(
                icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null, tint = AcornColors.Forest) },
                iconBackground = AcornColors.MossLight,
                title = stringResource(R.string.summit_photo_camera),
                body = stringResource(R.string.summit_photo_camera_description),
                onClick = { pick(onCamera) }
            )
            SheetOption(
                icon = { Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = AcornColors.AcornBrown) },
                iconBackground = AcornColors.AcornLight,
                title = stringResource(R.string.summit_photo_gallery),
                body = stringResource(R.string.summit_photo_gallery_description, left),
                onClick = { pick(onGallery) }
            )
            Text(
                stringResource(R.string.summit_photo_sheet_note),
                style = MaterialTheme.typography.bodySmall,
                color = AcornColors.InkMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
            OutlinedButton(
                onClick = { pick {} },
                border = BorderStroke(1.dp, AcornColors.OutlineStrong),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(48.dp)
            ) {
                Text(stringResource(R.string.common_cancel), color = AcornColors.Ink, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SheetOption(icon: @Composable () -> Unit, iconBackground: Color, title: String, body: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(AcornColors.Surface)
            .border(1.dp, AcornColors.Outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(CircleShape).background(iconBackground)) { icon() }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodySmall, color = AcornColors.InkMuted)
        }
    }
}

// record screen: swipe through photos, tap -> full screen
@Composable
fun PhotoPager(
    photos: List<SummitPhoto>,
    seed: Int,
    pagerState: PagerState,
    onOpen: (page: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val openLabel = stringResource(R.string.record_photo_open)
    Box(modifier) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
            val photo = photos[page]
            SummitPhotoImage(
                photo,
                seed + page,
                contentDescription = stringResource(if (photo.uri == null) R.string.record_photo_missing else R.string.summit_photo_item, page + 1),
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(onClickLabel = openLabel, role = Role.Image) { onOpen(page) }
            )
        }
        if (photos.size > 1) {
            PageCount(pagerState.currentPage, photos.size, Modifier.align(Alignment.TopEnd).padding(12.dp))
            Dots(pagerState.currentPage, photos.size, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
        }
        if (photos.getOrNull(pagerState.currentPage)?.pending == true) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(AcornColors.Cream)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Outlined.CloudUpload, contentDescription = null, tint = AcornColors.AcornBrown, modifier = Modifier.size(14.dp))
                Text(stringResource(R.string.record_photo_pending), style = MaterialTheme.typography.labelMedium, color = AcornColors.Ink)
            }
        }
    }
}

@Composable
private fun PageCount(page: Int, count: Int, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.record_photo_page, page + 1, count),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        modifier = modifier
            .clip(CircleShape)
            .background(AcornColors.Ink.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun Dots(page: Int, count: Int, modifier: Modifier = Modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = modifier) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(width = if (i == page) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(if (i == page) Color.White else Color.White.copy(alpha = 0.6f))
            )
        }
    }
}

// thumbnails under the big photo (fold record, viewer)
@Composable
fun PhotoThumbs(photos: List<SummitPhoto>, seed: Int, selected: Int, ring: Color, size: Dp, onPick: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        photos.forEachIndexed { i, photo ->
            val shape = RoundedCornerShape(12.dp)
            SummitPhotoImage(
                photo,
                seed + i,
                contentDescription = stringResource(R.string.summit_photo_item, i + 1),
                modifier = Modifier
                    .size(size)
                    .clip(shape)
                    .border(2.dp, if (i == selected) ring else Color.Transparent, shape)
                    .clickable(role = Role.Tab) { onPick(i) }
            )
        }
    }
}

// full screen overlay, dark, swipe + thumbnails. back closes
@Composable
fun PhotoViewer(photos: List<SummitPhoto>, seed: Int, start: Int, caption: String, onDismiss: () -> Unit) {
    val pagerState = rememberPagerState(initialPage = start) { photos.size }
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onDismiss)
    // light bar icons on the dark background, back to dark on close
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightStatus = controller?.isAppearanceLightStatusBars
        val lightNav = controller?.isAppearanceLightNavigationBars
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            lightStatus?.let { controller.isAppearanceLightStatusBars = it }
            lightNav?.let { controller.isAppearanceLightNavigationBars = it }
        }
    }
    Surface(color = ViewerBackground, contentColor = ViewerInk, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.common_close), tint = ViewerInk)
                }
                Text(
                    stringResource(R.string.record_photo_page, pagerState.currentPage + 1, photos.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).padding(end = 48.dp)
                )
            }
            HorizontalPager(state = pagerState, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                val photo = photos[page]
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (photo.uri == null) {
                        MountainArt(seed = seed + page, modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f))
                    } else {
                        AsyncImage(
                            model = photo.uri,
                            contentDescription = stringResource(R.string.summit_photo_item, page + 1),
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)) {
                Text(caption, style = MaterialTheme.typography.bodyMedium, color = ViewerMuted)
                if (photos.size > 1) {
                    PhotoThumbs(photos, seed, pagerState.currentPage, AcornColors.Moss, 56.dp) { i ->
                        scope.launch { pagerState.animateScrollToPage(i) }
                    }
                }
            }
        }
    }
}

private val ViewerBackground = Color(0xFF1E1B15)
private val ViewerInk = Color(0xFFF3F1E8)
private val ViewerMuted = Color(0xFFC9C3AE)
