package com.example.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.Icon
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
import com.example.core.utils.RouteUtils
import com.example.ui.theme.TarikiColors
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.*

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
    
    // Default Google Maps styling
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
        if (pickupLat != null && pickupLng != null && destLat == null) {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(pickupLat, pickupLng), 15.5f
                ), 800
            )
        }
    }

    // Animate camera to fit full route cleanly
    LaunchedEffect(routePoints, driverRoutePoints, pickupLat, pickupLng, destLat, destLng, driverLat, driverLng) {
        val boundsPoints = mutableListOf<LatLng>()
        if (pickupLat != null && pickupLng != null) boundsPoints.add(LatLng(pickupLat, pickupLng))
        if (destLat != null && destLng != null) boundsPoints.add(LatLng(destLat, destLng))
        if (driverLat != null && driverLng != null) boundsPoints.add(LatLng(driverLat, driverLng))
        boundsPoints.addAll(routePoints)
        boundsPoints.addAll(driverRoutePoints)

        if (boundsPoints.size >= 2) {
            try {
                val builder = LatLngBounds.Builder()
                boundsPoints.forEach { builder.include(it) }
                val bounds = builder.build()
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(bounds, 130),
                    900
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
            // Pickup Location Marker
            if (pickupLat != null && pickupLng != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(pickupLat, pickupLng)),
                    title = pickupAddress ?: stringResource(R.string.pickup_location),
                    snippet = stringResource(R.string.pickup_location)
                )
            }

            // Destination Location Marker
            if (destLat != null && destLng != null) {
                MarkerComposable(
                    state = rememberMarkerState(position = LatLng(destLat, destLng)),
                    title = destinationAddress ?: stringResource(R.string.where_to),
                    snippet = stringResource(R.string.enter_destination),
                    anchor = androidx.compose.ui.geometry.Offset(0.5f, 1.0f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE53935))
                                .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Flag,
                                    contentDescription = "Destination Flag",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = destinationAddress?.take(16) ?: stringResource(R.string.where_to),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFE53935))
                                .border(1.dp, Color.White, CircleShape)
                        )
                    }
                }
            }

            // Primary Trip Navigation Route (3D Layered High-Contrast Brown Polyline)
            if (routePoints.isNotEmpty()) {
                // Outer Casing/Shadow Polyline
                Polyline(
                    points = routePoints,
                    color = Color(0xFF3E2723), // Dark espresso brown casing
                    width = 20f
                )
                // Main Navigation Brown Polyline
                Polyline(
                    points = routePoints,
                    color = Color(0xFF8B5E34), // Vibrant warm brown
                    width = 14f
                )
            }

            // Driver-to-Pickup Route Line
            if (driverRoutePoints.isNotEmpty()) {
                Polyline(
                    points = driverRoutePoints,
                    color = Color(0xFF7F1D1D),
                    width = 16f
                )
                Polyline(
                    points = driverRoutePoints,
                    color = Color(0xFFEF4444), // High visibility red
                    width = 10f
                )
            }

            // Driver Marker
            if (driverLat != null && driverLng != null) {
                Marker(
                    state = rememberMarkerState(position = LatLng(driverLat, driverLng)),
                    title = stringResource(R.string.driver),
                    snippet = stringResource(R.string.driver_arriving)
                )
            }
        }
    }
}
