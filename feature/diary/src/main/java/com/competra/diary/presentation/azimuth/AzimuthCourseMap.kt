package com.competra.diary.presentation.azimuth

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.preference.PreferenceManager
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.competra.designsystem.colors.MapColors
import com.competra.diary.presentation.common.ColoredLine
import com.competra.domain.models.diary.azimuth.CoursePoint
import com.competra.domain.models.orienteering.DistanceMap
import com.competra.ui.map.DistanceMapRaster
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.GroundOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline

/** Цвет дистанции — пурпурный, как на спортивной карте. */
val COURSE_COLOR: Int = MapColors.azimuthCourse.toArgb()

/** Цвет выделенного перегона. */
private val HIGHLIGHT_COLOR: Int = MapColors.plainTrack.toArgb()

/**
 * Карта тренировочной дистанции на osmdroid: подложка OSM, растр карты по четырём углам
 * ([DistanceMapRaster]), точки с подписями, линии перегонов, цветной трек.
 *
 * @param mapFilePath Растр, сохранённый в файлах приложения; иначе он грузится по адресу карты.
 * @param highlightLeg Перегон, выделенный цветом и в кадре.
 * @param onMapTap Касание карты (редактор точек); null — карта только для просмотра.
 * @param onPointMoved Точка перетащена (редактор точек); null — точки не перетаскиваются.
 * @param fallbackCenter Центр карты, если нет ни карты, ни точек.
 */
@Composable
fun AzimuthCourseMap(
    points: List<CoursePoint>,
    map: DistanceMap?,
    mapFilePath: String?,
    modifier: Modifier = Modifier,
    trackLines: List<ColoredLine> = emptyList(),
    highlightLeg: Int? = null,
    onMapTap: ((Double, Double) -> Unit)? = null,
    onPointMoved: ((Int, Double, Double) -> Unit)? = null,
    fallbackCenter: GeoPoint? = null
) {
    val context = LocalContext.current
    val raster by produceState<Bitmap?>(initialValue = null, map?.url, mapFilePath) {
        value = if (map != null) DistanceMapRaster.load(context, mapFilePath, map.url) else null
    }
    val tap by rememberUpdatedState(onMapTap)
    val moved by rememberUpdatedState(onPointMoved)

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            Configuration.getInstance().load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx))
            GestureOwningMapView(ctx).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)
                zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                // Атрибуция OSM обязательна по правилам использования тайлов (Tile Usage Policy).
                overlays.add(CopyrightOverlay(ctx))
                overlays.add(
                    MapEventsOverlay(object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                            val handler = tap ?: return false
                            handler(p.latitude, p.longitude)
                            return true
                        }

                        override fun longPressHelper(p: GeoPoint): Boolean = false
                    })
                )
                tag = Holder()
            }
        },
        update = { mapView ->
            render(
                mapView = mapView,
                points = points,
                map = map,
                raster = raster,
                trackLines = trackLines,
                highlightLeg = highlightLeg,
                draggable = moved != null,
                onMoved = { index, lat, lon -> moved?.invoke(index, lat, lon) },
                fallbackCenter = fallbackCenter
            )
        },
        onRelease = { it.onDetach() }
    )
}

/**
 * [MapView], который забирает себе жесты, начатые на нём: карта стоит внутри прокручиваемых
 * экранов (подготовка, разбор), и без этого прокрутка экрана перехватывает щипок и перетаскивание
 * карты. Запрет перехвата Compose пробрасывает из `AndroidView` в свои прокручиваемые контейнеры.
 */
private class GestureOwningMapView(context: Context) : MapView(context) {
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                parent?.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent?.requestDisallowInterceptTouchEvent(false)
        }
        return super.dispatchTouchEvent(event)
    }
}

/** Наши слои на карте — чтобы при обновлении заменять только их. */
private class Holder {
    var ground: GroundOverlay? = null
    var groundBitmap: Bitmap? = null
    val layers = mutableListOf<Overlay>()
    var framedKey: Any? = null
    val icons = HashMap<String, BitmapDrawable>()
}

private fun render(
    mapView: MapView,
    points: List<CoursePoint>,
    map: DistanceMap?,
    raster: Bitmap?,
    trackLines: List<ColoredLine>,
    highlightLeg: Int?,
    draggable: Boolean,
    onMoved: (Int, Double, Double) -> Unit,
    fallbackCenter: GeoPoint?
) {
    val holder = mapView.tag as Holder
    if (raster !== holder.groundBitmap) {
        holder.groundBitmap = raster
        holder.ground = DistanceMapRaster.replace(mapView, holder.ground, map, raster)
    }

    mapView.overlays.removeAll(holder.layers)
    holder.layers.clear()

    trackLines.filter { it.points.size > 1 }.forEach { line ->
        holder.layers += Polyline(mapView).apply {
            setPoints(line.points.map { GeoPoint(it.lat, it.lon) })
            outlinePaint.color = line.color
            outlinePaint.strokeWidth = line.width
            outlinePaint.strokeCap = Paint.Cap.ROUND
            infoWindow = null
        }
    }

    points.zipWithNext().forEachIndexed { index, (a, b) ->
        val highlighted = index == highlightLeg
        holder.layers += Polyline(mapView).apply {
            setPoints(listOf(GeoPoint(a.latitude, a.longitude), GeoPoint(b.latitude, b.longitude)))
            outlinePaint.color = if (highlighted) HIGHLIGHT_COLOR else COURSE_COLOR
            outlinePaint.strokeWidth = if (highlighted) 8f else 5f
            infoWindow = null
        }
    }

    points.forEachIndexed { index, point ->
        holder.layers += Marker(mapView).apply {
            position = GeoPoint(point.latitude, point.longitude)
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            icon = holder.icons.getOrPut(point.label) { pointIcon(mapView.context, point.label) }
            infoWindow = null
            isDraggable = draggable
            if (draggable) {
                setOnMarkerDragListener(object : Marker.OnMarkerDragListener {
                    override fun onMarkerDrag(marker: Marker) = Unit
                    override fun onMarkerDragStart(marker: Marker) = Unit
                    override fun onMarkerDragEnd(
                        marker: Marker
                    ) = onMoved(index, marker.position.latitude, marker.position.longitude)
                })
            } else {
                setOnMarkerClickListener { _, _ -> true }
            }
        }
    }
    mapView.overlays.addAll(holder.layers)

    val frameKey = highlightLeg to (map?.url ?: points.size.coerceAtMost(2))
    if (holder.framedKey != frameKey) {
        val bounds = frameBounds(points, map, highlightLeg)
        if (bounds != null) {
            val animate = holder.framedKey != null
            holder.framedKey = frameKey
            mapView.post { mapView.zoomToBoundingBox(bounds, animate, 64) }
        } else if (fallbackCenter != null && holder.framedKey == null) {
            holder.framedKey = frameKey
            mapView.controller.setZoom(16.0)
            mapView.controller.setCenter(
                points.firstOrNull()?.let { GeoPoint(it.latitude, it.longitude) } ?: fallbackCenter
            )
        }
    }
    mapView.invalidate()
}

/** Кадр: выделенный перегон, иначе карта, иначе все точки. */
private fun frameBounds(points: List<CoursePoint>, map: DistanceMap?, highlightLeg: Int?): BoundingBox? {
    if (highlightLeg != null && highlightLeg + 1 < points.size) {
        val a = points[highlightLeg]
        val b = points[highlightLeg + 1]
        return BoundingBox.fromGeoPoints(listOf(GeoPoint(a.latitude, a.longitude), GeoPoint(b.latitude, b.longitude)))
            .increaseByScale(1.4f)
    }
    if (map != null) return DistanceMapRaster.bounds(map)
    if (points.size >= 2) return BoundingBox.fromGeoPoints(points.map { GeoPoint(it.latitude, it.longitude) })
    return null
}

/** Кружок КП с подписью; старт и финиш — как на карте, подписью «С» и «Ф». */
private fun pointIcon(context: Context, label: String): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = (30 * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
        color = COURSE_COLOR
    }
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }
    val radius = size / 2f - 2 * density
    canvas.drawCircle(size / 2f, size / 2f, radius, fill)
    canvas.drawCircle(size / 2f, size / 2f, radius, ring)
    val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = COURSE_COLOR
        textAlign = Paint.Align.CENTER
        textSize = (if (label.length > 2) 9 else 12) * density
        typeface = Typeface.DEFAULT_BOLD
    }
    canvas.drawText(label, size / 2f, size / 2f - (text.descent() + text.ascent()) / 2, text)
    return BitmapDrawable(context.resources, bitmap)
}
