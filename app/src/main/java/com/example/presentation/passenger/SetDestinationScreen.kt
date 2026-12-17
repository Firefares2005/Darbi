package com.example.presentation.passenger

import android.location.Address
import android.location.Geocoder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.utils.RouteUtils
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

// ───────────────────────────── نظام التصميم ─────────────────────────────

private data class DestPalette(
    val sheet: Color,
    val group: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color
)

private val DestDark = DestPalette(
    sheet = Color(0xFF1C1C1E),
    group = Color(0xFF262628),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111)
)

private val DestLight = DestPalette(
    sheet = Color(0xFFFFFFFF),
    group = Color(0xFFF3F3F4),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF)
)

private val pal: DestPalette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DestDark else DestLight

private val FieldShape = RoundedCornerShape(16.dp)

// ───────────────────────────── تسمية المكان ─────────────────────────────

/**
 * اسم المكان الحقيقي: اسم المعلم/الشارع ثم الحي/البلدية.
 * لا نضيف الولاية (adminArea) ولا الدولة، ونتجاهل الأرقام وأكواد Plus Code.
 */
private fun placeName(a: Address, fallback: String): String {
    fun ok(s: String?) = !s.isNullOrBlank() &&
            !s.contains("+") &&
            !s.all { it.isDigit() || it == '-' || it == ' ' || it == '/' }

    val street = a.thoroughfare
    val feature = a.featureName
    val first: String? = when {
        ok(feature) && feature != street -> feature
        ok(street) -> street
        else -> null
    }
    val second: String? = listOf(a.subLocality, a.locality, a.subAdminArea)
        .firstOrNull { ok(it) && it != first }

    val parts = listOfNotNull(first, second)
    return if (parts.isNotEmpty()) parts.joinToString("، ") else fallback
}

// ───────────────────────────── الشاشة ─────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetDestinationScreen(
    initialPickupAddress: String = "",
    currentLat: Double = 36.7538,
    currentLng: Double = 3.0588,
    initialPickupLat: Double = currentLat,
    initialPickupLng: Double = currentLng,
    hasLocationPermission: Boolean = false,
    onBack: () -> Unit,
    onLocationsSelected: (
        pickupName: String,
        pickupLat: Double,
        pickupLng: Double,
        destinationName: String,
        destLat: Double,
        destLng: Double
    ) -> Unit
) {
    val context = LocalContext.current
    val destFocusRequester = remember { FocusRequester() }
    val unknownStr = stringResource(R.string.unknown_place)
    val myLocStr = stringResource(R.string.my_location)

    var pickupAddress by remember {
        mutableStateOf(if (initialPickupAddress.isBlank()) myLocStr else initialPickupAddress)
    }
    var pickupLat by remember { mutableStateOf(initialPickupLat) }
    var pickupLng by remember { mutableStateOf(initialPickupLng) }

    var destinationInput by remember { mutableStateOf("") }
    var destLat by remember { mutableStateOf<Double?>(null) }
    var destLng by remember { mutableStateOf<Double?>(null) }

    // الحقل النشط: "pickup" أو "destination"
    var activeField by remember { mutableStateOf("destination") }
    // عند عدم null تظهر شاشة تحديد الموقع على الخريطة
    var pinPickerTarget by remember { mutableStateOf<String?>(null) }

    var geocoderSuggestions by remember { mutableStateOf<List<Triple<String, Double, Double>>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    val geocoder = remember { Geocoder(context, Locale.getDefault()) }

    val activeQuery = if (activeField == "pickup") pickupAddress else destinationInput

    LaunchedEffect(Unit) {
        destFocusRequester.requestFocus()
    }

    LaunchedEffect(activeQuery, activeField) {
        if (activeQuery.length > 2 && activeQuery != myLocStr) {
            isSearching = true
            val results = RouteUtils.getSearchSuggestions(activeQuery)
            if (results.isNotEmpty()) {
                geocoderSuggestions = results
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        @Suppress("DEPRECATION")
                        val fallback = geocoder.getFromLocationName("$activeQuery, Alger", 5)
                        if (!fallback.isNullOrEmpty()) {
                            val mapped = fallback.mapNotNull {
                                if (it.hasLatitude() && it.hasLongitude()) {
                                    Triple(placeName(it, unknownStr), it.latitude, it.longitude)
                                } else null
                            }.distinctBy { it.first }
                            geocoderSuggestions = mapped
                        } else {
                            geocoderSuggestions = emptyList()
                        }
                    } catch (_: Exception) {
                        geocoderSuggestions = emptyList()
                    }
                }
            }
            isSearching = false
        } else {
            geocoderSuggestions = emptyList()
            isSearching = false
        }
    }

    if (pinPickerTarget != null) {
        val target = pinPickerTarget!!
        val startLat = if (target == "pickup") pickupLat else (destLat ?: currentLat)
        val startLng = if (target == "pickup") pickupLng else (destLng ?: currentLng)

        MapPinPickerOverlay(
            title = if (target == "pickup") "حدّد مكان الاستلام" else "حدّد مكان التسليم",
            initialLat = startLat,
            initialLng = startLng,
            currentLat = currentLat,
            currentLng = currentLng,
            hasLocationPermission = hasLocationPermission,
            pinColor = pal.action,
            onDismiss = { pinPickerTarget = null },
            onConfirm = { pickedName, pickedLat, pickedLng ->
                if (target == "pickup") {
                    pickupAddress = pickedName
                    pickupLat = pickedLat
                    pickupLng = pickedLng
                } else {
                    destinationInput = pickedName
                    destLat = pickedLat
                    destLng = pickedLng
                }
                geocoderSuggestions = emptyList()
                pinPickerTarget = null
            }
        )
        return
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            // ───── الشريط العلوي ─────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(pal.group)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.ArrowBack, "Back", tint = pal.text, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "عنوان الطرد",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(Modifier.height(8.dp))

            // ───── بطاقة العنوانين (مسار: نقطة ← مربع) ─────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(pal.sheet)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(pal.text))
                    Box(Modifier.width(1.5.dp).height(44.dp).background(pal.divider))
                    Box(Modifier.size(10.dp).background(pal.text))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddressField(
                        value = pickupAddress,
                        placeholder = "من أين نستلم الطرد؟",
                        active = activeField == "pickup",
                        onValueChange = {
                            pickupAddress = it
                            activeField = "pickup"
                        },
                        onFocus = { activeField = "pickup" },
                        onMyLocation = {
                            pickupAddress = myLocStr
                            pickupLat = currentLat
                            pickupLng = currentLng
                            geocoderSuggestions = emptyList()
                        },
                        onPin = { pinPickerTarget = "pickup" },
                        onClear = {
                            pickupAddress = ""
                            activeField = "pickup"
                        }
                    )
                    AddressField(
                        value = destinationInput,
                        placeholder = "إلى أين نوصّله؟",
                        active = activeField == "destination",
                        modifier = Modifier.focusRequester(destFocusRequester),
                        onValueChange = {
                            destinationInput = it
                            destLat = null
                            destLng = null
                            activeField = "destination"
                        },
                        onFocus = { activeField = "destination" },
                        onMyLocation = {
                            destinationInput = myLocStr
                            destLat = currentLat
                            destLng = currentLng
                            geocoderSuggestions = emptyList()
                        },
                        onPin = { pinPickerTarget = "destination" },
                        onClear = {
                            destinationInput = ""
                            destLat = null
                            destLng = null
                            activeField = "destination"
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ───── اختصارات سريعة للحقل النشط ─────
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickChip(
                    text = "موقعي الحالي",
                    icon = Icons.Default.MyLocation,
                    onClick = {
                        if (activeField == "pickup") {
                            pickupAddress = myLocStr
                            pickupLat = currentLat
                            pickupLng = currentLng
                        } else {
                            destinationInput = myLocStr
                            destLat = currentLat
                            destLng = currentLng
                        }
                        geocoderSuggestions = emptyList()
                    }
                )
                QuickChip(
                    text = "على الخريطة",
                    icon = Icons.Default.Map,
                    onClick = { pinPickerTarget = activeField }
                )
            }

            Spacer(Modifier.height(16.dp))

            // ───── الاقتراحات ─────
            if (geocoderSuggestions.isNotEmpty()) {
                Text(
                    text = if (activeField == "pickup") "أماكن للاستلام" else "أماكن للتسليم",
                    fontSize = 13.sp,
                    color = pal.muted,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.sheet),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(geocoderSuggestions) { (name, lat, lng) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (activeField == "pickup") {
                                        pickupAddress = name
                                        pickupLat = lat
                                        pickupLng = lng
                                        geocoderSuggestions = emptyList()
                                        if (destinationInput.isBlank()) {
                                            activeField = "destination"
                                            destFocusRequester.requestFocus()
                                        }
                                    } else {
                                        destinationInput = name
                                        destLat = lat
                                        destLng = lng
                                        if (pickupAddress.isNotBlank()) {
                                            onLocationsSelected(
                                                pickupAddress, pickupLat, pickupLng,
                                                name, lat, lng
                                            )
                                        }
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(pal.group),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Place, null, tint = pal.text, modifier = Modifier.size(19.dp))
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = name,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = pal.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                Icons.Default.ChevronLeft,
                                null,
                                tint = pal.muted.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = pal.divider,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(pal.group),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (isSearching) Icons.Default.Search else Icons.Default.Inventory2,
                                null,
                                tint = pal.muted,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (isSearching) "جاري البحث..." else "ابحث عن عنوان أو حدّده على الخريطة",
                            fontSize = 14.sp,
                            color = pal.muted
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // ───── زر المتابعة ─────
            if (pickupAddress.isNotBlank() && destinationInput.isNotBlank()) {
                Button(
                    onClick = {
                        val finalDestLat: Double
                        val finalDestLng: Double
                        val finalDestName: String
                        if (destLat != null && destLng != null) {
                            finalDestName = destinationInput
                            finalDestLat = destLat!!
                            finalDestLng = destLng!!
                        } else {
                            val first = geocoderSuggestions.firstOrNull()
                            if (first != null) {
                                finalDestName = first.first
                                finalDestLat = first.second
                                finalDestLng = first.third
                            } else {
                                finalDestName = destinationInput
                                finalDestLat = currentLat
                                finalDestLng = currentLng
                            }
                        }
                        onLocationsSelected(
                            pickupAddress,
                            pickupLat,
                            pickupLng,
                            finalDestName,
                            finalDestLat,
                            finalDestLng
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pal.action,
                        contentColor = pal.onAction
                    )
                ) {
                    Text("متابعة", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

// ───────────────────────────── المكونات ─────────────────────────────

@Composable
private fun AddressField(
    value: String,
    placeholder: String,
    active: Boolean,
    onValueChange: (String) -> Unit,
    onFocus: () -> Unit,
    onMyLocation: () -> Unit,
    onPin: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(FieldShape)
            .background(pal.group)
            .border(
                BorderStroke(1.5.dp, if (active) pal.text else Color.Transparent),
                FieldShape
            )
            .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) {
                Text(placeholder, fontSize = 14.sp, color = pal.muted, maxLines = 1)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = pal.text
                ),
                cursorBrush = SolidColor(pal.text),
                modifier = modifier
                    .fillMaxWidth()
                    .onFocusChanged { if (it.isFocused) onFocus() }
            )
        }
        if (value.isNotEmpty()) {
            SmallIconButton(Icons.Default.Close, "Clear", onClear)
        }
        SmallIconButton(Icons.Default.MyLocation, "My location", onMyLocation)
        SmallIconButton(Icons.Default.Map, "Pin on map", onPin)
    }
}

@Composable
private fun SmallIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(34.dp)) {
        Icon(icon, description, tint = pal.muted, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun QuickChip(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(pal.group)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = pal.text, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = pal.text)
    }
}

// ───────────────────────────── تحديد الموقع على الخريطة ─────────────────────────────

@Composable
private fun MapPinPickerOverlay(
    title: String,
    initialLat: Double,
    initialLng: Double,
    currentLat: Double,
    currentLng: Double,
    hasLocationPermission: Boolean,
    pinColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (address: String, lat: Double, lng: Double) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val geocoder = remember { Geocoder(context, Locale.getDefault()) }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(initialLat, initialLng), 16f)
    }

    var resolvedAddress by remember { mutableStateOf("حرّك الخريطة لتحديد الموقع") }
    var isResolving by remember { mutableStateOf(false) }

    LaunchedEffect(cameraPositionState.isMoving) {
        if (!cameraPositionState.isMoving) {
            val target = cameraPositionState.position.target
            isResolving = true
            val coords = "${String.format(Locale.US, "%.4f", target.latitude)}, ${String.format(Locale.US, "%.4f", target.longitude)}"
            val addr = withContext(Dispatchers.IO) {
                try {
                    @Suppress("DEPRECATION")
                    val list = geocoder.getFromLocation(target.latitude, target.longitude, 1)
                    val first = list?.firstOrNull()
                    if (first != null) placeName(first, first.getAddressLine(0) ?: coords) else coords
                } catch (_: Exception) {
                    coords
                }
            }
            resolvedAddress = addr
            isResolving = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            uiSettings = MapUiSettings(zoomControlsEnabled = false, myLocationButtonEnabled = false),
            properties = MapProperties(isMyLocationEnabled = hasLocationPermission)
        )

        // دبوس ثابت في المنتصف (رأسه عند مركز الخريطة)
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.LocationOn,
                contentDescription = "Pin",
                tint = pinColor,
                modifier = Modifier.size(48.dp)
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.25f))
            )
            Spacer(Modifier.height(28.dp))
        }

        // زر الرجوع
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(pal.sheet)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.ArrowBack, "Back", tint = pal.text, modifier = Modifier.size(20.dp))
        }

        // زر موقعي
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 190.dp)
                .navigationBarsPadding()
                .size(46.dp)
                .clip(CircleShape)
                .background(pal.sheet)
                .clickable {
                    scope.launch {
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(LatLng(currentLat, currentLng), 16f),
                            500
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.MyLocation, "My Location", tint = pal.text, modifier = Modifier.size(22.dp))
        }

        // بطاقة التأكيد
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = pal.sheet,
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp)
            ) {
                Text(title, fontSize = 13.sp, color = pal.muted)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(pal.group),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Place, null, tint = pal.text, modifier = Modifier.size(19.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = if (isResolving) "جاري تحديد العنوان..." else resolvedAddress,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = pal.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val target = cameraPositionState.position.target
                        onConfirm(resolvedAddress, target.latitude, target.longitude)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = pal.action,
                        contentColor = pal.onAction
                    )
                ) {
                    Text("تأكيد العنوان", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}