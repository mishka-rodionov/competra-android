package com.competra.ui.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.competra.domain.models.orienteering.DistanceMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.GroundOverlay
import java.io.File

/**
 * Растровая карта дистанции на osmdroid: загрузка растра и наложение по четырём углам ([GroundOverlay]).
 * Общая для онлайн-треков (`:core:eventdetails`) и тренировки азимута (`:feature:diary`).
 */
object DistanceMapRaster {

    /** Предел стороны растра, px: крупные карты ужимаются, чтобы не упереться в память. */
    const val MAX_RASTER_PX = 4096

    /** Растр по адресу [url] через Coil (кэш Coil), ужатый до [MAX_RASTER_PX]; `null` — не удалось загрузить. */
    suspend fun load(context: Context, url: String): Bitmap? = runCatching {
        val request = ImageRequest.Builder(context)
            .data(url)
            .size(MAX_RASTER_PX)
            .allowHardware(false)
            .build()
        (context.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
    }.getOrNull()

    /**
     * Растр из файла приложения [path] (скачан заранее для работы без интернета), иначе — по [url].
     */
    suspend fun load(context: Context, path: String?, url: String?): Bitmap? {
        val fromFile = path?.let { loadFile(it) }
        if (fromFile != null) return fromFile
        return url?.let { load(context, it) }
    }

    /** Растр из файла, ужатый до [MAX_RASTER_PX]. */
    suspend fun loadFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists()) return@runCatching null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, bounds)
            var sample = 1
            while (bounds.outWidth / sample > MAX_RASTER_PX || bounds.outHeight / sample > MAX_RASTER_PX) sample *= 2
            BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    /** Слой растра [bitmap] по четырём углам карты [map] (поддерживает повёрнутые карты). */
    fun overlay(map: DistanceMap, bitmap: Bitmap): GroundOverlay {
        val corners = map.corners()
        return GroundOverlay().apply {
            image = bitmap
            setPosition(
                GeoPoint(corners.topLeft.latitude, corners.topLeft.longitude),
                GeoPoint(corners.topRight.latitude, corners.topRight.longitude),
                GeoPoint(corners.bottomRight.latitude, corners.bottomRight.longitude),
                GeoPoint(corners.bottomLeft.latitude, corners.bottomLeft.longitude)
            )
        }
    }

    /** Углы карты — для начального кадра. */
    fun bounds(map: DistanceMap): BoundingBox {
        val c = map.corners()
        return BoundingBox.fromGeoPoints(
            listOf(c.topLeft, c.topRight, c.bottomRight, c.bottomLeft).map { GeoPoint(it.latitude, it.longitude) }
        )
    }

    /**
     * Ставит растр под остальные слои карты, заменяя прежний [previous]. Возвращает новый слой
     * (или `null`, если растра нет).
     */
    fun replace(mapView: MapView, previous: GroundOverlay?, map: DistanceMap?, bitmap: Bitmap?): GroundOverlay? {
        previous?.let { mapView.overlays.remove(it) }
        if (map == null || bitmap == null) return null
        return overlay(map, bitmap).also { mapView.overlays.add(0, it) }
    }
}
