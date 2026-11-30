package com.myhiking.log.presentation.map

import android.view.View
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.myhiking.log.domain.model.GeoPoint
import com.myhiking.log.presentation.ui.theme.AcornColors
import com.myhiking.log.util.AppLogger
import com.naver.maps.geometry.LatLng
import com.naver.maps.geometry.LatLngBounds
import com.naver.maps.map.CameraAnimation
import com.naver.maps.map.CameraPosition
import com.naver.maps.map.CameraUpdate
import com.naver.maps.map.MapView
import com.naver.maps.map.NaverMap
import com.naver.maps.map.clustering.Cluster
import com.naver.maps.map.clustering.ClusterMarkerInfo
import com.naver.maps.map.clustering.Clusterer
import com.naver.maps.map.clustering.ClusteringKey
import com.naver.maps.map.clustering.DefaultThresholdStrategy
import com.naver.maps.map.clustering.LeafMarkerInfo
import com.naver.maps.map.overlay.Marker

// stamps: visited / not yet pins, group = "visited/total". finder: dots, group = count
enum class MapStyle { STAMPS, FINDER }

data class MapPin(
    val id: String,
    val name: String,
    val point: GeoPoint,
    // stamps only
    val visited: Boolean = false
)

// group sums, merged up the cluster tree
private data class PinTag(val visited: Int, val total: Int)

private class PinKey(val pin: MapPin) : ClusteringKey {
    override fun getPosition() = pin.point.toLatLng()
    override fun equals(other: Any?) = other is PinKey && other.pin.id == pin.id
    override fun hashCode() = pin.id.hashCode()
}

// camera / fit / focus kept by the screen. MapView is rebuilt on detail open, list <-> map
@Stable
class AcornMapState(camera: CameraPosition?, fittedKey: Int?, focusedId: String?) {
    var camera by mutableStateOf(camera)
    var fittedKey by mutableStateOf(fittedKey)
    var focusedId by mutableStateOf(focusedId)

    companion object {
        val Saver: Saver<AcornMapState, Any> = listSaver(
            save = { listOf(it.camera, it.fittedKey, it.focusedId) },
            restore = { AcornMapState(it[0] as CameraPosition?, it[1] as Int?, it[2] as String?) }
        )
    }
}

@Composable
fun rememberAcornMapState(): AcornMapState =
    rememberSaveable(saver = AcornMapState.Saver) { AcornMapState(null, null, null) }

// naver MapView in compose. fitKey change -> camera fits all pins
// selected pin = separate marker on top, so clusters don't need a rebuild on select
@Composable
fun AcornMap(
    pins: List<MapPin>,
    style: MapStyle,
    selectedId: String?,
    fitKey: Any?,
    onPinClick: (String) -> Unit,
    onMapClick: () -> Unit,
    state: AcornMapState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues()
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val mapView = rememberMapViewWithLifecycle()
    var map by remember { mutableStateOf<NaverMap?>(null) }
    val icons = remember(context) { PinIcons(context) }
    val currentPinClick by rememberUpdatedState(onPinClick)
    val currentMapClick by rememberUpdatedState(onMapClick)

    val clusterer = remember(style) { buildClusterer(style, icons) { currentPinClick(it) } }
    val selectedMarker = remember { Marker() }

    AndroidView(factory = { mapView }, modifier = modifier)

    LaunchedEffect(mapView) {
        mapView.getMapAsync { naverMap ->
            naverMap.uiSettings.apply {
                isZoomControlEnabled = false
                isCompassEnabled = false
                isScaleBarEnabled = false
                isTiltGesturesEnabled = false
                isRotateGesturesEnabled = false
            }
            naverMap.minZoom = MIN_ZOOM
            naverMap.extent = KoreaExtent
            naverMap.setOnMapClickListener { _, _ -> currentMapClick() }
            state.camera?.let { naverMap.moveCamera(CameraUpdate.toCameraPosition(it)) }
            naverMap.addOnCameraIdleListener { state.camera = naverMap.cameraPosition }
            map = naverMap
        }
    }

    // overlays (search box, cards) -> keep camera targets clear of them
    LaunchedEffect(map, contentPadding, density) {
        val m = map ?: return@LaunchedEffect
        with(density) {
            m.setContentPadding(
                contentPadding.calculateStartPadding(layoutDirection).roundToPx(),
                contentPadding.calculateTopPadding().roundToPx(),
                contentPadding.calculateEndPadding(layoutDirection).roundToPx(),
                contentPadding.calculateBottomPadding().roundToPx()
            )
        }
    }

    LaunchedEffect(map, pins) {
        val m = map ?: return@LaunchedEffect
        clusterer.map = m
        clusterer.clear()
        clusterer.addAll(pins.associate { PinKey(it) to PinTag(if (it.visited) 1 else 0, 1) })
    }

    LaunchedEffect(map, fitKey) {
        val m = map ?: return@LaunchedEffect
        // same pins as before the view was rebuilt -> keep the restored camera
        if (state.fittedKey == fitKey.hashCode()) return@LaunchedEffect
        state.fittedKey = fitKey.hashCode()
        // content padding already applies, this is just breathing room
        fitCamera(m, pins.map { it.point.toLatLng() }, with(density) { FIT_PADDING.roundToPx() })
    }

    LaunchedEffect(map, selectedId, pins) {
        val m = map ?: return@LaunchedEffect
        val pin = pins.firstOrNull { it.id == selectedId }
        if (pin == null) {
            selectedMarker.map = null
            state.focusedId = null
            return@LaunchedEffect
        }
        selectedMarker.apply {
            position = pin.point.toLatLng()
            icon = icons.selected(style)
            anchor = icons.anchor(style)
            captionText = pin.name
            captionTextSize = 14f
            captionColor = AcornColors.Ink.toArgb()
            captionHaloColor = AcornColors.Cream.toArgb()
            isForceShowCaption = true
            // hides the leaf pin underneath (else its name shows twice)
            isHideCollidedMarkers = true
            globalZIndex = SELECTED_Z
            setOnClickListener { true }
            this.map = m
        }
        // only for a new selection, not when the view comes back
        if (state.focusedId != pin.id) {
            state.focusedId = pin.id
            m.moveCamera(CameraUpdate.scrollTo(pin.point.toLatLng()).animate(CameraAnimation.Easing))
        }
    }

    DisposableEffect(clusterer) {
        onDispose {
            clusterer.map = null
            selectedMarker.map = null
        }
    }
}

private fun buildClusterer(style: MapStyle, icons: PinIcons, onPinClick: (String) -> Unit): Clusterer<PinKey> =
    Clusterer.ComplexBuilder<PinKey>()
        // only pins that really sit on top of each other
        .thresholdStrategy(DefaultThresholdStrategy(style.groupDistance))
        .maxScreenDistance(style.groupDistance)
        // region zoom and closer -> no groups
        .maxClusteringZoom(MAX_GROUP_ZOOM)
        .tagMergeStrategy { cluster: Cluster ->
            cluster.children.fold(PinTag(0, 0)) { acc, node ->
                val tag = node.tag as? PinTag ?: return@fold acc
                PinTag(acc.visited + tag.visited, acc.total + tag.total)
            }
        }
        .clusterMarkerUpdater { info: ClusterMarkerInfo, marker: Marker ->
            val tag = info.tag as? PinTag ?: PinTag(0, info.size)
            marker.icon = icons.group(style, tag.visited, tag.total)
            marker.anchor = icons.groupAnchor(style)
            marker.captionText = ""
            marker.zIndex = info.size
            marker.setOnClickListener {
                val m = marker.map ?: return@setOnClickListener true
                // zoom until the group splits
                m.moveCamera(
                    CameraUpdate.scrollAndZoomTo(info.position, (m.cameraPosition.zoom + 2).coerceAtMost(MAX_GROUP_ZOOM + 1.0))
                        .animate(CameraAnimation.Easing)
                )
                true
            }
        }
        .leafMarkerUpdater { info: LeafMarkerInfo, marker: Marker ->
            val pin = (info.key as PinKey).pin
            marker.icon = icons.leaf(style, pin.visited)
            marker.anchor = icons.anchor(style)
            marker.captionText = pin.name
            marker.captionTextSize = 12f
            marker.captionColor = AcornColors.Ink.toArgb()
            marker.captionHaloColor = AcornColors.Cream.toArgb()
            // names only where they fit
            marker.isHideCollidedCaptions = true
            // stamps: names once zoomed into a region
            marker.captionMinZoom = if (style == MapStyle.STAMPS) STAMP_CAPTION_ZOOM else 0.0
            marker.zIndex = if (pin.visited) 1 else 0
            marker.setOnClickListener {
                onPinClick(pin.id)
                true
            }
        }
        .build()

private fun fitCamera(map: NaverMap, points: List<LatLng>, padding: Int) {
    val update = when (points.size) {
        0 -> CameraUpdate.scrollAndZoomTo(KoreaCenter, KOREA_ZOOM)
        1 -> CameraUpdate.scrollAndZoomTo(points[0], SINGLE_ZOOM)
        else -> CameraUpdate.fitBounds(LatLngBounds.Builder().apply { points.forEach { include(it) } }.build(), padding)
    }
    map.moveCamera(update.animate(CameraAnimation.Fly))
}

@Composable
private fun rememberMapViewWithLifecycle(): MapView {
    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            id = View.generateViewId()
            onCreate(null)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        // track what was forwarded so dispose doesn't pause / stop twice
        var started = false
        var resumed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> if (!started) { mapView.onStart(); started = true }
                Lifecycle.Event.ON_RESUME -> if (!resumed) { mapView.onResume(); resumed = true }
                Lifecycle.Event.ON_PAUSE -> if (resumed) { mapView.onPause(); resumed = false }
                Lifecycle.Event.ON_STOP -> if (started) { mapView.onStop(); started = false }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (resumed) mapView.onPause()
            if (started) mapView.onStop()
            mapView.onDestroy()
            AppLogger.d("MAP", "MapView destroyed")
        }
    }
    return mapView
}

internal fun GeoPoint.toLatLng() = LatLng(latitude, longitude)

private val KoreaCenter = LatLng(36.4, 127.9)
// mainland + jeju + ulleung, a bit of sea around
private val KoreaExtent = LatLngBounds(LatLng(32.0, 123.5), LatLng(39.5, 132.5))
private const val KOREA_ZOOM = 6.0
private const val SINGLE_ZOOM = 11.0
private const val MIN_ZOOM = 4.5
private const val STAMP_CAPTION_ZOOM = 8.0
// above this zoom every pin is on its own
private const val MAX_GROUP_ZOOM = 9
// screen distance before pins merge. small on purpose: only pins drawn on top of each other
private val MapStyle.groupDistance: Double
    get() = if (this == MapStyle.STAMPS) 12.0 else 8.0
private const val SELECTED_Z = 300_000
private val FIT_PADDING = 36.dp
