package com.competra.diary.presentation.track

import android.preference.PreferenceManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ShareCompat
import androidx.core.content.FileProvider
import com.competra.designsystem.colors.MapColors
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers
import com.competra.diary.data.track.WorkoutTrackAction
import com.competra.diary.presentation.common.formatWorkoutDuration
import android.graphics.Paint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.competra.diary.data.track.WorkoutTrackState
import com.competra.diary.presentation.common.ColoredLine
import com.competra.diary.presentation.common.TrackColorMode
import com.competra.diary.presentation.common.heartRateLevelColor
import com.competra.diary.presentation.common.heartRateLines
import com.competra.diary.presentation.common.speedLevelColor
import com.competra.diary.presentation.common.speedLines
import com.competra.diary.presentation.common.workoutSpeedProfile
import com.competra.domain.diary.HEART_RATE_COLOR_STEPS
import com.competra.domain.diary.HeartRateZones
import com.competra.domain.diary.TrackPoint
import com.competra.domain.diary.heartRateTrackColoring
import com.competra.domain.models.livetrack.SPEED_COLOR_STEPS
import com.competra.resources.R
import kotlinx.coroutines.flow.collectLatest
import org.koin.androidx.compose.koinViewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Polyline
import java.io.File

@Composable
fun WorkoutTrackScreen(
    workoutId: Long,
    viewModel: WorkoutTrackViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(workoutId) {
        viewModel.load(workoutId)
    }

    LaunchedEffect(Unit) {
        viewModel.exportGpxEvent.collectLatest { (fileName, content) ->
            val file = File(context.cacheDir, fileName)
            file.writeText(content, Charsets.UTF_8)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = ShareCompat.IntentBuilder(context)
                .setType("application/gpx+xml")
                .addStream(uri)
                .setChooserTitle("Экспорт трека")
                .createChooserIntent()
            context.startActivity(intent)
        }
    }

    val lines = remember(
        state.points,
        state.heartRateSamples,
        state.heartRateZones,
        state.colorMode
    ) { trackLines(state) }

    Surface(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxSize()) {
            val workout = state.workout

            if (workout != null && state.points.isNotEmpty()) {
                FullTrackMap(points = state.points, lines = lines)

                Card(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(start = 72.dp, end = Dimens.SIZE_BASE.dp, top = Dimens.SIZE_BASE.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(Dimens.SIZE_BASE.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        workout.workout.distanceMeters?.let {
                            StatColumn(label = "Дистанция", value = "%.2f км".format(it / 1000.0))
                        }
                        workout.workout.durationSeconds?.let {
                            StatColumn(label = "Время", value = formatWorkoutDuration(it))
                        }
                        workout.workout.elevationGainMeters?.let {
                            StatColumn(label = "Набор", value = "$it м")
                        }
                        workout.workout.avgHeartRate?.let {
                            StatColumn(label = "Пульс", value = "$it")
                        }
                    }
                }

                if (state.heartRateSamples.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(Dimens.SIZE_BASE.dp),
                        verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
                    ) {
                        TrackLegend(state)
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
                            FilterChip(
                                selected = state.colorMode == TrackColorMode.SPEED,
                                onClick = { viewModel.onAction(WorkoutTrackAction.SetColorMode(TrackColorMode.SPEED)) },
                                label = { Text("Скорость") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                            FilterChip(
                                selected = state.colorMode == TrackColorMode.HEART_RATE,
                                onClick = { viewModel.onAction(
                                    WorkoutTrackAction.SetColorMode(TrackColorMode.HEART_RATE)
                                ) },
                                label = { Text("Пульс") },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                )
                            )
                        }
                    }
                }
            }

            FilledIconButton(
                onClick = { viewModel.onAction(WorkoutTrackAction.BackClick) },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(Dimens.SIZE_BASE.dp)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                    contentDescription = stringResource(R.string.cd_back)
                )
            }

            if (state.points.isNotEmpty()) {
                FilledIconButton(
                    onClick = { viewModel.onAction(WorkoutTrackAction.ExportGpxClick) },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = Dimens.SIZE_BASE.dp)
                        .padding(top = 100.dp)
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_share_24px),
                        contentDescription = stringResource(R.string.cd_export_gpx)
                    )
                }
            }
        }
    }
}

/**
 * Линии трека: без пульса — одна линия, как раньше; с пульсом — раскраска по скорости или по
 * пульсу (зоны или шкала от мин. до макс.).
 */
private fun trackLines(state: WorkoutTrackState): List<ColoredLine> {
    val points = state.points
    if (points.size < 2) return emptyList()
    val plain = listOf(ColoredLine(points, DEFAULT_TRACK_COLOR, 8f))
    if (state.heartRateSamples.isEmpty()) return plain
    return when (state.colorMode) {
        TrackColorMode.SPEED -> workoutSpeedProfile(points)?.let { speedLines(points, it) } ?: plain
        TrackColorMode.HEART_RATE ->
            heartRateTrackColoring(points, state.heartRateSamples, state.heartRateZones)?.let { heartRateLines(points, it) } ?: plain
    }
}

/** Цвет трека без раскраски — как у osmdroid Polyline по умолчанию. */
private val DEFAULT_TRACK_COLOR: Int = MapColors.plainTrack.toArgb()

/** Легенда раскраски: шкала скорости, зоны пульса или шкала пульса от мин. до макс. */
@Composable
private fun TrackLegend(state: WorkoutTrackState) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            when (state.colorMode) {
                TrackColorMode.SPEED -> {
                    val gradient = remember { (0 until SPEED_COLOR_STEPS).map { Color(speedLevelColor(it)) } }
                    GradientBar(gradient)
                    Row(modifier = Modifier.width(168.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("медленнее", style = MaterialTheme.typography.labelSmall)
                        Text("быстрее", style = MaterialTheme.typography.labelSmall)
                    }
                }
                TrackColorMode.HEART_RATE -> {
                    val zones = state.heartRateZones
                    if (zones != null) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (zone in 1..HeartRateZones.ZONE_COUNT) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(MapColors.heartRateZones[zone], RoundedCornerShape(2.dp))
                                )
                                Text("Z$zone", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        val gradient = remember { (0 until HEART_RATE_COLOR_STEPS).map { Color(
                            heartRateLevelColor(it)
                        ) } }
                        GradientBar(gradient)
                        Row(modifier = Modifier.width(168.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                "${state.heartRateSamples.minOf { it.bpm }}",
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                "${state.heartRateSamples.maxOf { it.bpm }} уд/мин",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradientBar(colors: List<Color>) {
    Box(
        modifier = Modifier
            .width(168.dp)
            .height(8.dp)
            .background(Brush.horizontalGradient(colors), RoundedCornerShape(4.dp))
    )
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium.tabularNumbers(), fontWeight = FontWeight.Bold)
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Полноэкранная карта трека: линии [lines] перерисовываются при смене раскраски. */
@Composable
private fun FullTrackMap(points: List<TrackPoint>, lines: List<ColoredLine>) {
    val geoPoints = remember(points) { points.map { GeoPoint(it.lat, it.lon) } }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            Configuration.getInstance().load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx))
            MapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                // Атрибуция OSM обязательна по правилам использования тайлов (Tile Usage Policy).
                overlays.add(CopyrightOverlay(ctx))
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                post {
                    zoomToBoundingBox(BoundingBox.fromGeoPoints(geoPoints), false, 64)
                }
            }
        },
        update = { mapView ->
            mapView.overlays.removeAll { it is Polyline }
            lines.forEach { line ->
                mapView.overlays.add(
                    Polyline(mapView).apply {
                        setPoints(line.points.map { GeoPoint(it.lat, it.lon) })
                        outlinePaint.color = line.color
                        outlinePaint.strokeWidth = line.width
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        infoWindow = null
                    }
                )
            }
            mapView.invalidate()
        },
        onRelease = { mapView -> mapView.onDetach() }
    )
}
