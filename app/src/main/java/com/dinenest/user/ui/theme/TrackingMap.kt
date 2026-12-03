package com.dinenest.user.ui.theme

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

// Plain background used if the online map cannot load (the route and dots still show)
private const val FALLBACK_STYLE =
    """{"version":8,"sources":{},"layers":[{"id":"bg","type":"background","paint":{"background-color":"#e6edf2"}}]}"""

private val MAHARASHTRA_SW = LatLng(15.6, 72.6)
private val MAHARASHTRA_NE = LatLng(22.1, 80.9)

private fun Context.findComponentActivity(): ComponentActivity {
    var current = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    throw IllegalStateException("No activity found")
}

private fun installLayers(style: Style) {
    style.addSource(GeoJsonSource("route-src"))
    style.addSource(GeoJsonSource("hotel-src"))
    style.addSource(GeoJsonSource("user-src"))

    // Road route: a white outline under a solid blue line so it stands out on the roads
    style.addLayer(
        LineLayer("route-casing", "route-src").withProperties(
            PropertyFactory.lineColor("#FFFFFF"),
            PropertyFactory.lineWidth(10f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    style.addLayer(
        LineLayer("route-layer", "route-src").withProperties(
            PropertyFactory.lineColor("#2563EB"),
            PropertyFactory.lineWidth(6f),
            PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
            PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND)
        )
    )
    // Straight-line fallback: dashed, only shown when no road route is available
    style.addLayer(
        LineLayer("route-dash", "route-src").withProperties(
            PropertyFactory.lineColor("#2563EB"),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineDasharray(arrayOf(2f, 2f)),
            PropertyFactory.visibility(Property.NONE)
        )
    )
    style.addLayer(
        CircleLayer("hotel-layer", "hotel-src").withProperties(
            PropertyFactory.circleRadius(9f),
            PropertyFactory.circleColor("#DC2626"),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#FFFFFF")
        )
    )
    style.addLayer(
        CircleLayer("user-layer", "user-src").withProperties(
            PropertyFactory.circleRadius(8f),
            PropertyFactory.circleColor("#2563EB"),
            PropertyFactory.circleStrokeWidth(3f),
            PropertyFactory.circleStrokeColor("#FFFFFF")
        )
    )
}

private fun pointData(p: LatLng?): FeatureCollection =
    if (p == null) {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    } else {
        FeatureCollection.fromFeature(
            Feature.fromGeometry(Point.fromLngLat(p.longitude, p.latitude))
        )
    }

private fun routeData(route: List<LatLng>): FeatureCollection =
    if (route.size < 2) {
        FeatureCollection.fromFeatures(emptyList<Feature>())
    } else {
        FeatureCollection.fromFeature(
            Feature.fromGeometry(
                LineString.fromLngLats(route.map { Point.fromLngLat(it.longitude, it.latitude) })
            )
        )
    }

// A map with the customer's dot, the hotel pin and the route between them.
// estimated = true draws the route as a dashed straight line (no road route available).
@Composable
fun TrackingMap(
    user: LatLng?,
    hotel: LatLng?,
    route: List<LatLng>,
    estimated: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context, MapLibreMapOptions.createFromAttributes(context).textureMode(true))
    }

    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    var fitted by remember { mutableStateOf(false) }
    var fittedRoute by remember { mutableStateOf(false) }

    // MapView needs the activity's lifecycle events forwarded to it.
    DisposableEffect(mapView) {
        val lifecycle = activity.lifecycle
        var destroyed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    destroyed = true
                    mapView.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (!destroyed) {
                val state = lifecycle.currentState
                if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
                if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    // If the online map has not loaded after 8 seconds, switch to the plain background
    LaunchedEffect(map) {
        val m = map
        if (m != null) {
            delay(8000)
            if (style == null) {
                m.setStyle(Style.Builder().fromJson(FALLBACK_STYLE)) { s ->
                    installLayers(s)
                    style = s
                }
            }
        }
    }

    // Keep the route, the hotel pin and the customer's dot up to date
    LaunchedEffect(style, user, hotel, route, estimated) {
        val s = style
        if (s != null) {
            s.getSourceAs<GeoJsonSource>("route-src")?.setGeoJson(routeData(route))
            s.getSourceAs<GeoJsonSource>("hotel-src")?.setGeoJson(pointData(hotel))
            s.getSourceAs<GeoJsonSource>("user-src")?.setGeoJson(pointData(user))

            val solid = if (estimated) Property.NONE else Property.VISIBLE
            val dashed = if (estimated) Property.VISIBLE else Property.NONE
            s.getLayer("route-casing")?.setProperties(PropertyFactory.visibility(solid))
            s.getLayer("route-layer")?.setProperties(PropertyFactory.visibility(solid))
            s.getLayer("route-dash")?.setProperties(PropertyFactory.visibility(dashed))
        }
    }

    // Camera: show the customer and the hotel, then fit the whole road once it arrives
    LaunchedEffect(map, user, hotel, route, estimated) {
        val m = map
        if (m != null && hotel != null) {
            if (!estimated && route.size > 2) {
                if (!fittedRoute) {
                    fittedRoute = true
                    fitted = true
                    runCatching {
                        val builder = LatLngBounds.Builder()
                        route.forEach { builder.include(it) }
                        m.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 100))
                    }.onFailure {
                        m.moveCamera(CameraUpdateFactory.newLatLngZoom(hotel, 15.0))
                    }
                }
            } else if (!fitted) {
                if (user == null) {
                    m.moveCamera(CameraUpdateFactory.newLatLngZoom(hotel, 13.0))
                } else {
                    fitted = true
                    if (user.distanceTo(hotel) < 30.0) {
                        m.moveCamera(CameraUpdateFactory.newLatLngZoom(hotel, 16.0))
                    } else {
                        val bounds = LatLngBounds.Builder().include(user).include(hotel).build()
                        m.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 100))
                    }
                }
            }
        }
    }

    // No order yet: just show the customer's own location
    LaunchedEffect(map, user, hotel) {
        val m = map
        if (m != null && hotel == null && user != null && !fitted) {
            fitted = true
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(user, 15.0))
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { _ ->
            mapView.also { view ->
                view.getMapAsync { m ->
                    map = m
                    m.setLatLngBoundsForCameraTarget(
                        LatLngBounds.Builder()
                            .include(MAHARASHTRA_SW)
                            .include(MAHARASHTRA_NE)
                            .build()
                    )
                    m.setMinZoomPreference(5.5)
                    m.setMaxZoomPreference(19.0)
                    m.uiSettings.isRotateGesturesEnabled = false
                    m.uiSettings.isTiltGesturesEnabled = false
                    m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(19.0760, 72.8777), 10.0))
                    m.setStyle(STYLE_URL) { s ->
                        installLayers(s)
                        style = s
                    }
                }
            }
        }
    )
}