package vn.tnt.gym.feature.cycling

import android.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import vn.tnt.gym.core.model.RidePoint
import java.io.File

@Composable
internal fun RideMap(points: List<RidePoint>, live: Boolean) {
    val context = LocalContext.current
    val links = LocalUriHandler.current
    val map = remember(context) {
        Configuration.getInstance().apply {
            userAgentValue = context.packageName + "/cycling"
            osmdroidBasePath = File(context.cacheDir, "osm")
            osmdroidTileCache = File(osmdroidBasePath, "tiles")
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.0)
        }
    }
    DisposableEffect(map) { map.onResume(); onDispose { map.onPause(); map.onDetach() } }
    AndroidView(factory = { map }, modifier = Modifier.fillMaxWidth().height(280.dp).clipToBounds())
    LaunchedEffect(map, points, live) {
        map.overlays.clear()
        val route = ArrayList<GeoPoint>()
        val segments = mutableListOf<MutableList<GeoPoint>>()
        for (point in points) {
            if (point.newSegment || segments.isEmpty()) segments.add(mutableListOf())
            val position = GeoPoint(point.lat, point.lon)
            segments.last().add(position)
            route.add(position)
        }
        for (segment in segments) {
            map.overlays.add(Polyline(map).apply {
                setPoints(segment)
                outlinePaint.color = Color.rgb(0, 100, 190)
                outlinePaint.strokeWidth = 7f
            })
        }
        map.overlays.add(Marker(map).apply {
            position = route.last()
            title = if (live) "Vị trí mới nhất" else "Điểm cuối"
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        })
        if (live || route.size == 1) map.controller.setCenter(route.last())
        else map.post { map.zoomToBoundingBox(BoundingBox.fromGeoPoints(route), false, 48, 18.0, null) }
        map.invalidate()
    }
    Text("© OpenStreetMap contributors", modifier = Modifier.clickable {
        links.openUri("https://www.openstreetmap.org/copyright")
    })
}
