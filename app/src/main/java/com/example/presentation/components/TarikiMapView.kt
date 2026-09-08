package com.example.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.TarikiColors
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberMarkerState
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.Polyline
import com.example.core.utils.RouteUtils

@Composable
fun TarikiMapView(
    modifier: Modifier = Modifier,
    pickupLat: Double? = null,
    pickupLng: Double? = null,
    destLat: Double? = null,
    destLng: Double? = null,
    pickupAddress: String? = null,
    destinationAddress: String? = null,
    showDrivers: Boolean = false,
    activeDriverAngle: Float = 0f,
    hasLocationPermission: Boolean = false,
    driverLat: Double? = null,
    driverLng: Double? = null
) {
    val defaultLat = 36.7538
    val defaultLng = 3.0588

    val context = LocalContext.current
    
    // Always use default Google Maps colors as requested by the user
    val mapStyleOptions = remember { null }

    var routePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var driverRoutePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }

    LaunchedEffect(pickupLat, pickupLng, destLat, destLng) {
        if (pickupLat != null && pickupLng != null && destLat != null && destLng != null) {
            val route = RouteUtils.fetchRoute(pickupLat, pickupLng, destLat, destLng)
            routePoints = route
        } else {
            routePoints = emptyList()
        }
    }

    LaunchedEffect(driverLat, driverLng, pickupLat, pickupLng) {
        if (driverLat != null && driverLng != null && pickupLat != null && pickupLng != null) {
            val route = RouteUtils.fetchRoute(driverLat, driverLng, pickupLat, pickupLng)
            driverRoutePoints = route
        } else {
            driverRoutePoints = emptyList()
        }
    }

    val cameraCenter = remember(pickupLat, pickupLng, destLat, destLng) {
        if (pickupLat != null && pickupLng != null) {
            LatLng(pickupLat, pickupLng)
        } else {
            LatLng(defaultLat, defaultLng)
        }
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(cameraCenter, 15f)
    }

    // Auto-center precisely when pickup changes (GPS position)
    LaunchedEffect(pickupLat, pickupLng) {
        if (pickupLat != null && pickupLng != null) {
            cameraPositionState.animate(
                com.google.android.gms.maps.CameraUpdateFactory.newLatLngZoom(
                    LatLng(pickupLat, pickupLng), 15.5f
                ), 1000
            )
        }
    }

    LaunchedEffect(cameraCenter, routePoints, driverRoutePoints, driverLat, driverLng, pickupLat, pickupLng, destLat, destLng) {
        val boundsPoints = mutableListOf<LatLng>()
        if (pickupLat != null && pickupLng != null) boundsPoints.add(LatLng(pickupLat, pickupLng))
        if (destLat != null && destLng != null) boundsPoints.add(LatLng(destLat, destLng))
        if (driverLat != null && driverLng != null) boundsPoints.add(LatLng(driverLat, driverLng))
        boundsPoints.addAll(routePoints)
        boundsPoints.addAll(driverRoutePoints)

        if (boundsPoints.isNotEmpty()) {
            try {
                val builder = com.google.android.gms.maps.model.LatLngBounds.Builder()
                boundsPoints.forEach { builder.include(it) }
                cameraPositionState.animate(
                    com.google.android.gms.maps.CameraUpdateFactory.newLatLngBounds(builder.build(), 120),
                    1000
                )
            } catch (_: Exception) {}
        }
    }

    Box(modifier = modifier.clip(RoundedCornerShape(24.dp)).background(TarikiColors.Border)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
            properties = MapProperties(
                isMyLocationEnabled = hasLocationPermission,
                mapStyleOptions = mapStyleOptions
            )
        ) {
            if (pickupLat != null && pickupLng != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(pickupLat, pickupLng)),
                    title = pickupAddress ?: stringResource(R.string.pickup_location),
                    snippet = stringResource(R.string.pickup_location)
                )
            }

            if (destLat != null && destLng != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(destLat, destLng)),
                    title = destinationAddress ?: stringResource(R.string.where_to),
                    snippet = stringResource(R.string.enter_destination)
                )
            }

            if (routePoints.isNotEmpty()) {
                Polyline(points = routePoints, color = TarikiColors.DarkCream, width = 12f)
            }

            if (driverRoutePoints.isNotEmpty()) {
                Polyline(points = driverRoutePoints, color = Color.Red.copy(alpha = 0.6f), width = 10f)
            }

            if (driverLat != null && driverLng != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(driverLat, driverLng)),
                    title = stringResource(R.string.driver),
                    snippet = stringResource(R.string.driver_arriving)
                )
            }

            if (showDrivers && !isRTL(context)) {
                // ... (existing logic for simulated drivers if any)
            }
        }
    }
}

private fun isRTL(context: android.content.Context): Boolean {
    return context.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL
}
