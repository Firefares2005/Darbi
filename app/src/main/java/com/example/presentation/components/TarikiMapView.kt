package com.example.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.utils.RouteUtils
import com.example.ui.theme.TarikiColors
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.*
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

// ───────────────────────────── الألوان ─────────────────────────────
private val PastelYellow = Color(0xFFFFE08A)
private val StrongYellow = Color(0xFFFFD04D)
private val RouteRed = Color(0xFFE5383B)
private val RouteRedDark = Color(0xFF4A0F12)
private val RouteRedGlow = Color(0xFFFF8A8F)
private val Ink = Color(0xFF1B1B1F)

// ───────────────────────────── الخريطة ─────────────────────────────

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
    driverLng: Double? = null,
    driverAvatar: String? = null
) {
    val defaultLat = 36.7538
    val defaultLng = 3.0588

    var routePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }
    var driverRoutePoints by remember { mutableStateOf<List<LatLng>>(emptyList()) }

    LaunchedEffect(pickupLat, pickupLng, destLat, destLng) {
        routePoints = if (pickupLat != null && pickupLng != null && destLat != null && destLng != null) {
            RouteUtils.fetchRoute(pickupLat, pickupLng, destLat, destLng)
        } else emptyList()
    }

    LaunchedEffect(driverLat, driverLng, pickupLat, pickupLng) {
        driverRoutePoints = if (driverLat != null && driverLng != null && pickupLat != null && pickupLng != null) {
            RouteUtils.fetchRoute(driverLat, driverLng, pickupLat, pickupLng)
        } else emptyList()
    }

    val cameraCenter = remember(pickupLat, pickupLng, destLat, destLng) {
        if (pickupLat != null && pickupLng != null) LatLng(pickupLat, pickupLng)
        else LatLng(defaultLat, defaultLng)
    }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(cameraCenter, 15f)
    }

    var hasSnappedToInitialLocation by remember { mutableStateOf(false) }

    LaunchedEffect(pickupLat, pickupLng, destLat, driverLat, driverLng) {
        val targetLat = pickupLat ?: driverLat
        val targetLng = pickupLng ?: driverLng
        if (targetLat != null && targetLng != null && destLat == null) {
            val isDefaultAlgiers = abs(targetLat - defaultLat) < 0.0001 &&
                    abs(targetLng - defaultLng) < 0.0001
            if (!hasSnappedToInitialLocation && !isDefaultAlgiers) {
                hasSnappedToInitialLocation = true
                cameraPositionState.move(
                    CameraUpdateFactory.newLatLngZoom(LatLng(targetLat, targetLng), 15.8f)
                )
            } else {
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(targetLat, targetLng), 15.5f),
                    350
                )
            }
        }
    }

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
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngBounds(builder.build(), 130),
                    900
                )
            } catch (_: Exception) {}
        }
    }

    // إذا كان السائق في نفس نقطة الاستلام لا نرسم دبوسين فوق بعض
    val driverSameAsPickup = driverLat != null && driverLng != null &&
            pickupLat != null && pickupLng != null &&
            abs(driverLat - pickupLat) < 0.00005 && abs(driverLng - pickupLng) < 0.00005

    Box(modifier = modifier.clip(RoundedCornerShape(24.dp)).background(TarikiColors.Border)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
            properties = MapProperties(
                isMyLocationEnabled = hasLocationPermission
            )
        ) {
            // ───── مسار الرحلة (يبدأ من موقعي): أحمر قوي بغلاف داكن ولمعة ─────
            if (routePoints.isNotEmpty()) {
                Polyline(
                    points = routePoints, color = RouteRedDark, width = 26f,
                    startCap = RoundCap(), endCap = RoundCap(), jointType = JointType.ROUND, zIndex = 1f
                )
                Polyline(
                    points = routePoints, color = RouteRed, width = 18f,
                    startCap = RoundCap(), endCap = RoundCap(), jointType = JointType.ROUND, zIndex = 2f
                )
                Polyline(
                    points = routePoints, color = RouteRedGlow, width = 5f,
                    startCap = RoundCap(), endCap = RoundCap(), jointType = JointType.ROUND, zIndex = 3f
                )
            }

            // ───── مسار السائق إلى الاستلام (يبدأ من موقع السائق): أصفر باستيل ─────
            if (driverRoutePoints.isNotEmpty()) {
                Polyline(
                    points = driverRoutePoints, color = Ink, width = 24f,
                    startCap = RoundCap(), endCap = RoundCap(), jointType = JointType.ROUND, zIndex = 4f
                )
                Polyline(
                    points = driverRoutePoints, color = PastelYellow, width = 16f,
                    startCap = RoundCap(), endCap = RoundCap(), jointType = JointType.ROUND, zIndex = 5f
                )
                Polyline(
                    points = driverRoutePoints, color = Ink.copy(alpha = 0.5f), width = 3f,
                    pattern = listOf(Dash(18f), Gap(14f)),
                    jointType = JointType.ROUND, zIndex = 6f
                )
            }

            // ───── دبوس موقعي الحالي / الاستلام (أصفر) ─────
            if (pickupLat != null && pickupLng != null) {
                val pickupMarkerState = rememberMarkerState(position = LatLng(pickupLat, pickupLng))
                LaunchedEffect(pickupLat, pickupLng) {
                    pickupMarkerState.position = LatLng(pickupLat, pickupLng)
                }
                val label = pickupAddress?.takeIf { it.isNotBlank() } ?: stringResource(R.string.pickup_location)
                MarkerComposable(
                    state = pickupMarkerState,
                    title = label,
                    anchor = Offset(0.5f, 1f),
                    zIndex = 10f
                ) {
                    MapPin(
                        label = label,
                        labelBg = Color.White,
                        labelFg = Ink,
                        pinColor = StrongYellow
                    ) {
                        Icon(Icons.Rounded.MyLocation, null, tint = StrongYellow, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // ───── دبوس الوجهة (أحمر) ─────
            if (destLat != null && destLng != null) {
                val destMarkerState = rememberMarkerState(position = LatLng(destLat, destLng))
                LaunchedEffect(destLat, destLng) {
                    destMarkerState.position = LatLng(destLat, destLng)
                }
                val label = destinationAddress?.takeIf { it.isNotBlank() } ?: stringResource(R.string.where_to)
                MarkerComposable(
                    state = destMarkerState,
                    title = label,
                    anchor = Offset(0.5f, 1f),
                    zIndex = 9f
                ) {
                    MapPin(
                        label = label,
                        labelBg = RouteRed,
                        labelFg = Color.White,
                        pinColor = RouteRed
                    ) {
                        Icon(Icons.Rounded.Flag, null, tint = RouteRed, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // ───── دبوس السائق (دبوس أصفر بصورته، وليس سيارة) ─────
            if (driverLat != null && driverLng != null && !driverSameAsPickup) {
                val driverMarkerState = rememberMarkerState(position = LatLng(driverLat, driverLng))
                LaunchedEffect(driverLat, driverLng) {
                    driverMarkerState.position = LatLng(driverLat, driverLng)
                }
                MarkerComposable(
                    state = driverMarkerState,
                    title = stringResource(R.string.driver),
                    anchor = Offset(0.5f, 1f),
                    zIndex = 12f
                ) {
                    MapPin(label = null, labelBg = Color.White, labelFg = Ink, pinColor = StrongYellow) {
                        if (!driverAvatar.isNullOrBlank()) {
                            AsyncImage(
                                model = driverAvatar,
                                contentDescription = "Driver Photo",
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(Icons.Rounded.Person, null, tint = StrongYellow, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // ───── مفتاح الألوان ─────
        if (driverRoutePoints.isNotEmpty() || routePoints.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Ink.copy(alpha = 0.86f))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (driverRoutePoints.isNotEmpty()) LegendItem(PastelYellow, "مسار الاستلام")
                if (routePoints.isNotEmpty()) LegendItem(RouteRed, "مسار الوجهة")
            }
        }
    }
}

// ───────────────────────────── المكونات ─────────────────────────────

@Composable
private fun LegendItem(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.5.dp, Color.White, CircleShape)
        )
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

/** دبوس على شكل قطرة (حد داكن + أبيض + لون) مع دائرة داخلية للأيقونة، وبطاقة عنوان اختيارية */
@Composable
private fun MapPin(
    label: String?,
    labelBg: Color,
    labelFg: Color,
    pinColor: Color,
    inner: @Composable BoxScope.() -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!label.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .widthIn(max = 150.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(labelBg)
                    .border(2.dp, Ink, RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = label,
                    color = labelFg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(3.dp))
        }
        Box(modifier = Modifier.size(width = 44.dp, height = 58.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.38f
                drawPath(pinPath(cx, cy, 22.dp.toPx(), size.height), Ink)
                drawPath(pinPath(cx, cy, 20.dp.toPx(), size.height - 2.dp.toPx()), Color.White)
                drawPath(pinPath(cx, cy, 17.dp.toPx(), size.height - 5.dp.toPx()), pinColor)
            }
            // مركز الدائرة = cy = 0.38 * 58dp ≈ 22dp
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Ink),
                contentAlignment = Alignment.Center,
                content = inner
            )
        }
    }
}

private fun DrawScope.pinPath(cx: Float, cy: Float, r: Float, tipY: Float): Path {
    val d = tipY - cy
    val phi = Math.toDegrees(acos((r / d).toDouble().coerceIn(-1.0, 1.0))).toFloat()
    val rad = Math.toRadians(phi.toDouble())
    val lx = cx - r * sin(rad).toFloat()
    val ly = cy + r * cos(rad).toFloat()
    return Path().apply {
        moveTo(cx, tipY)
        lineTo(lx, ly)
        arcTo(Rect(cx - r, cy - r, cx + r, cy + r), 90f + phi, 360f - 2f * phi, false)
        close()
    }
}