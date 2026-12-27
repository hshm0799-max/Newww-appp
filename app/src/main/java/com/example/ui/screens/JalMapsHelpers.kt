package com.example.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.location.Geocoder
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SatelliteAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.JalMapsEngine
import com.example.data.MapLayerMode
import com.example.data.MapPoint
import com.example.data.RideVehicleType
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.Locale

fun openInGoogleMapsPlace(context: Context, lat: Double, lng: Double, label: String) {
    val geoUri = Uri.parse(JalMapsEngine.buildGoogleMapsGeoUri(lat, lng, label))
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    if (mapsIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(mapsIntent)
    } else {
        val webUri = Uri.parse(JalMapsEngine.buildGoogleMapsPlaceUrl(lat, lng))
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

fun openInGoogleMapsDirections(
    context: Context,
    pickup: MapPoint,
    drop: MapPoint,
    vehicle: RideVehicleType
) {
    val webUri = Uri.parse(JalMapsEngine.buildGoogleMapsDirectionsUrl(pickup, drop, vehicle))
    val mapsIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
        setPackage("com.google.android.apps.maps")
    }
    if (mapsIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(mapsIntent)
    } else {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
    }
}

fun shareMapLocation(context: Context, point: MapPoint) {
    val url = JalMapsEngine.buildGoogleMapsPlaceUrl(point.lat, point.lng)
    val shareText = "${point.label}\n${point.address}\nOpen on Google Maps: $url"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share Location")) }
}

@SuppressLint("MissingPermission")
fun fetchCurrentGpsLocation(
    context: Context,
    onSuccess: (MapPoint) -> Unit,
    onError: (String) -> Unit
) {
    val client = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()
    client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
        .addOnSuccessListener { loc ->
            if (loc != null) {
                val addressText = runCatching {
                    @Suppress("DEPRECATION")
                    val list = Geocoder(context, Locale.getDefault()).getFromLocation(loc.latitude, loc.longitude, 1)
                    list?.firstOrNull()?.getAddressLine(0)
                }.getOrNull() ?: JalMapsEngine.formatCoords(loc.latitude, loc.longitude)
                onSuccess(
                    MapPoint(
                        label = "Current GPS Location",
                        address = addressText,
                        lat = loc.latitude,
                        lng = loc.longitude
                    )
                )
            } else {
                onError("Could not acquire GPS fix. Make sure device location is turned on.")
            }
        }
        .addOnFailureListener {
            onError("GPS lookup failed. Using map pin instead.")
        }
}

/**
 * Interactive aerial-satellite canvas used cleanly when MAPS_API_KEY has not yet been
 * supplied in AI Studio Secrets. Supports pan/zoom, layer styles, traffic overlay,
 * animated route polyline, and tap-to-move drop pin.
 */
@Composable
fun InteractiveSatellitePreviewCanvas(
    mapLayer: MapLayerMode,
    trafficEnabled: Boolean,
    pickup: MapPoint,
    drop: MapPoint,
    distanceKm: Double,
    etaMins: Int,
    onTapMapPoint: (latOffset: Double, lngOffset: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1.15f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val pulse by rememberInfiniteTransition(label = "gps_pulse").animateFloat(
        initialValue = 0.5f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_scale"
    )

    val colorFilter = remember(mapLayer) {
        when (mapLayer) {
            MapLayerMode.NORMAL -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) })
            MapLayerMode.SATELLITE -> null
            MapLayerMode.HYBRID -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.15f) })
            MapLayerMode.TERRAIN -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.85f) })
        }
    }

    val routeColor = MaterialTheme.colorScheme.primary
    val dropColor = MaterialTheme.colorScheme.error
    val trafficSlow = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 3.2f)
                    val maxPan = 220f * scale
                    offset = Offset(
                        (offset.x + pan.x).coerceIn(-maxPan, maxPan),
                        (offset.y + pan.y).coerceIn(-maxPan, maxPan)
                    )
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val dx = ((tap.x / size.width) - 0.5f) * 0.06
                    val dy = (0.5f - (tap.y / size.height)) * 0.06
                    onTapMapPoint(dy, dx)
                }
            }
    ) {
        Image(
            painter = painterResource(R.drawable.img_satellite_map_preview_1798385249460),
            contentDescription = "Satellite map view",
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )

        // Subtle atmospheric layer tint for Normal/Terrain clarity
        if (mapLayer == MapLayerMode.NORMAL || mapLayer == MapLayerMode.TERRAIN) {
            val tint = if (mapLayer == MapLayerMode.NORMAL) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.36f)
            } else {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.24f)
            }
            Box(modifier = Modifier.fillMaxSize().background(tint))
        }

        // Route polyline, traffic lines, hybrid road grid, pickup & drop markers
        Canvas(modifier = Modifier.fillMaxSize()) {
            val start = Offset(size.width * 0.30f, size.height * 0.50f)
            val end = Offset(size.width * 0.72f, size.height * 0.30f)
            val ctrl = Offset(size.width * 0.52f, size.height * 0.26f)

            if (mapLayer == MapLayerMode.HYBRID || mapLayer == MapLayerMode.NORMAL) {
                val gridStroke = Stroke(width = 2f)
                val gridColor = Color.White.copy(alpha = if (mapLayer == MapLayerMode.HYBRID) 0.35f else 0.55f)
                drawLine(gridColor, Offset(0f, size.height * 0.35f), Offset(size.width, size.height * 0.42f), strokeWidth = gridStroke.width)
                drawLine(gridColor, Offset(size.width * 0.18f, 0f), Offset(size.width * 0.45f, size.height), strokeWidth = gridStroke.width)
                drawLine(gridColor, Offset(size.width * 0.65f, 0f), Offset(size.width * 0.85f, size.height), strokeWidth = gridStroke.width)
            }

            if (trafficEnabled) {
                drawLine(
                    color = trafficSlow,
                    start = Offset(size.width * 0.15f, size.height * 0.42f),
                    end = Offset(size.width * 0.48f, size.height * 0.46f),
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = dropColor,
                    start = Offset(size.width * 0.52f, size.height * 0.28f),
                    end = Offset(size.width * 0.78f, size.height * 0.36f),
                    strokeWidth = 9f,
                    cap = StrokeCap.Round
                )
            }

            val path = Path().apply {
                moveTo(start.x, start.y)
                quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
            }
            // Route glow outline
            drawPath(
                path = path,
                color = Color.White.copy(alpha = 0.85f),
                style = Stroke(width = 18f, cap = StrokeCap.Round)
            )
            // Route active stroke
            drawPath(
                path = path,
                color = routeColor,
                style = Stroke(
                    width = 11f,
                    cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(28f, 12f), 0f)
                )
            )

            // Pulsing pickup GPS ring
            drawCircle(
                color = routeColor.copy(alpha = (1.6f - pulse).coerceIn(0f, 0.35f)),
                radius = 28f * pulse,
                center = start
            )
            drawCircle(color = onPrimary, radius = 16f, center = start)
            drawCircle(color = routeColor, radius = 10f, center = start)

            // Drop pin marker
            drawCircle(color = onPrimary, radius = 18f, center = end)
            drawCircle(color = dropColor, radius = 12f, center = end)
        }

        // Route ETA pill floating above map center
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.90f),
            shadowElevation = 4.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 154.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.SatelliteAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.inversePrimary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${mapLayer.label} • $distanceKm km • $etaMins min",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }

        // Subtle honest setup hint pill
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                Text(
                    text = "Satellite Preview Mode • Add MAPS_API_KEY in Secrets for live tiles",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
