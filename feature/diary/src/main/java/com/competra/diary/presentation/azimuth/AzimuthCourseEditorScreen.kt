package com.competra.diary.presentation.azimuth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.azimuth.AzimuthCourseEditorAction
import com.competra.diary.data.azimuth.AzimuthCourseEditorState
import com.competra.domain.diary.azimuth.LegGeometry
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import org.osmdroid.util.GeoPoint

/**
 * Расстановка точек тренировочной дистанции касанием на карте: касание — новая точка, перетаскивание —
 * правка, «Отменить» — убрать последнюю. Подложка — OSM или растр ранее сохранённой дистанции.
 */
@Composable
fun AzimuthCourseEditorScreen(courseId: Long?, viewModel: AzimuthCourseEditorViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    LaunchedEffect(courseId) { viewModel.load(courseId) }
    Surface(modifier = Modifier.fillMaxSize()) {
        EditorContent(state, viewModel::onAction)
    }
    if (state.isBasemapPickerVisible) BasemapPicker(state, viewModel::onAction)
}

@Composable
private fun EditorContent(state: AzimuthCourseEditorState, onAction: (AzimuthCourseEditorAction) -> Unit) {
    val context = LocalContext.current
    val fallbackCenter = remember { currentLocation(context) }
    Box(modifier = Modifier.fillMaxSize()) {
        AzimuthCourseMap(
            points = state.points,
            map = state.basemapCourse?.map,
            mapFilePath = state.basemapCourse?.mapFilePath,
            modifier = Modifier.fillMaxSize(),
            onMapTap = { lat, lon -> onAction(AzimuthCourseEditorAction.MapTapped(lat, lon)) },
            onPointMoved = { i, lat, lon -> onAction(AzimuthCourseEditorAction.PointMoved(i, lat, lon)) },
            fallbackCenter = fallbackCenter
        )

        Card(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(start = 72.dp, end = Dimens.SIZE_BASE.dp, top = Dimens.SIZE_BASE.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { onAction(AzimuthCourseEditorAction.NameChanged(it)) },
                    label = { Text("Название") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                val length = state.points.zipWithNext { a, b -> LegGeometry.of(a, b).lengthMeters }.sum()
                Text(
                    when (state.points.size) {
                        0 -> "Коснитесь карты, чтобы поставить старт"
                        1 -> "Теперь — КП. Последняя точка станет финишем"
                        else -> "Точек: ${state.points.size} • перегонов: ${state.points.size - 1} • ${lengthText(
                            length
                        )}"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        FilledIconButton(
            onClick = { onAction(AzimuthCourseEditorAction.Back) },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(Dimens.SIZE_BASE.dp)
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                contentDescription = stringResource(R.string.cd_back)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(Dimens.SIZE_BASE.dp),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            OutlinedButton(
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = state.points.isNotEmpty(),
                onClick = { onAction(AzimuthCourseEditorAction.UndoLast) },
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) { Text("Отменить") }
            OutlinedButton(
                modifier = Modifier.weight(1f).height(52.dp),
                onClick = { onAction(AzimuthCourseEditorAction.ShowBasemapPicker) },
                colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) { Text("Подложка") }
            Button(
                modifier = Modifier.weight(1f).height(52.dp),
                enabled = state.canSave,
                onClick = { onAction(AzimuthCourseEditorAction.Save) }
            ) { Text("Сохранить") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BasemapPicker(state: AzimuthCourseEditorState, onAction: (AzimuthCourseEditorAction) -> Unit) {
    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = { onAction(AzimuthCourseEditorAction.HideBasemapPicker) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp).fillMaxWidth()) {
            Text("Подложка", style = MaterialTheme.typography.titleLarge)
            TextButton(
                onClick = { onAction(AzimuthCourseEditorAction.SelectBasemap(null)) }
            ) { Text("Только OpenStreetMap") }
            if (state.basemapOptions.isEmpty()) {
                Text(
                    "Карта-растр берётся из сохранённых дистанций с картой (например, с прошедшего соревнования).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.basemapOptions.forEach { course ->
                TextButton(
                    onClick = { onAction(AzimuthCourseEditorAction.SelectBasemap(course)) }
                ) { Text("Карта: ${course.name}") }
            }
            Box(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
        }
    }
}

/** Последнее известное местоположение — центр пустой карты; null — нет разрешения или данных. */
internal fun currentLocation(context: Context): GeoPoint? {
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    if (!granted) return DEFAULT_CENTER
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    val location = runCatching {
        manager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
            ?: manager.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
    }.getOrNull()
    return location?.let { GeoPoint(it.latitude, it.longitude) } ?: DEFAULT_CENTER
}

/** Центр по умолчанию (Москва), если местоположение неизвестно. */
private val DEFAULT_CENTER = GeoPoint(55.75222, 37.61556)
