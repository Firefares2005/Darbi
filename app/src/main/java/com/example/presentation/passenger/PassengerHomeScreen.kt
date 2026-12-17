package com.example.presentation.passenger

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.config.SessionManager
import com.example.core.utils.LocationUtils
import com.example.data.models.Delivery
import com.example.data.models.DeliveryPackage
import com.example.data.models.DriverOffer
import com.example.data.models.RideRequest
import com.example.data.repository.TarikiRepository
import com.example.presentation.components.TarikiMapView
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

// ───────────────────────────── Design system ─────────────────────────────

private data class Palette(
    val sheet: Color,
    val group: Color,
    val selected: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color,
    val danger: Color
)

private val DarkPalette = Palette(
    sheet = Color(0xFF1C1C1E),
    group = Color(0xFF262628),
    selected = Color(0xFF3A3A3D),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111),
    danger = Color(0xFFFF6B6B)
)

private val LightPalette = Palette(
    sheet = Color(0xFFFFFFFF),
    group = Color(0xFFF3F3F4),
    selected = Color(0xFFFFFFFF),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF),
    danger = Color(0xFFD13438)
)

private val palette: Palette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkPalette else LightPalette

private val GroupShape = RoundedCornerShape(16.dp)
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

@Composable
private fun SheetContainer(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SheetShape,
        color = palette.sheet,
        shadowElevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            content = content
        )
    }
}

@Composable
private fun SheetTitle(title: String, subtitle: String? = null) {
    Column {
        Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 13.sp, color = palette.muted)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        color = palette.muted,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun InfoGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(palette.group),
        content = content
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 14.sp, color = palette.text)
        Text(value, fontSize = 14.sp, color = palette.muted)
    }
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(palette.divider)
    )
}

@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.action,
            contentColor = palette.onAction,
            disabledContainerColor = palette.group,
            disabledContentColor = palette.muted
        )
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = palette.text
) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.group,
            contentColor = contentColor
        )
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

// ───────────────────────────── Screen ─────────────────────────────

sealed class DeliveryFlowState {
    object Idle : DeliveryFlowState()
    object EnterPackageDetails : DeliveryFlowState()
    object ProposePrice : DeliveryFlowState()
    data class WaitingForOffers(val rideRequest: RideRequest, val direction: String, val packageType: String) : DeliveryFlowState()
    data class RideAccepted(val rideRequest: RideRequest, val acceptedOffer: DriverOffer) : DeliveryFlowState()
    data class ActiveRide(val rideRequest: RideRequest) : DeliveryFlowState()
    data class Completed(val rideRequest: RideRequest) : DeliveryFlowState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassengerHomeScreen(
    phone: String,
    onLogout: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var flowState by remember { mutableStateOf<DeliveryFlowState>(DeliveryFlowState.Idle) }

    var passengerName by remember { mutableStateOf("") }
    var passengerAvatar by remember { mutableStateOf("") }

    // Delivery parameters
    var direction by remember { mutableStateOf("send") } // "send" or "receive"
    var packageType by remember { mutableStateOf("small") } // documents, food, small, medium, large, other
    var packageDescription by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }

    val myLocStr = stringResource(R.string.my_location)
    var pickupAddress by remember { mutableStateOf("") }
    var destinationAddress by remember { mutableStateOf("") }
    var proposedPrice by remember { mutableStateOf(200) }
    var distanceKm by remember { mutableStateOf(4.5) }

    var pickupLat by remember { mutableStateOf(36.7538) }
    var pickupLng by remember { mutableStateOf(3.0588) }
    var destinationLat by remember { mutableStateOf(36.76) }
    var destinationLng by remember { mutableStateOf(3.07) }

    val context = LocalContext.current
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var hasLocationPermission by remember { mutableStateOf(false) }

    val fetchExactLocation = remember(fusedLocationClient) {
        {
            try {
                val fineCheck = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                val coarseCheck = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (fineCheck == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseCheck == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    // 1. Instant cache acquisition for 0ms initial positioning
                    fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                        if (loc != null) {
                            pickupLat = loc.latitude
                            pickupLng = loc.longitude
                            if (pickupAddress.isBlank()) pickupAddress = myLocStr
                        }
                    }
                    // 2. Fresh GPS fix
                    fusedLocationClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).addOnSuccessListener { loc ->
                        if (loc != null) {
                            pickupLat = loc.latitude
                            pickupLng = loc.longitude
                            if (pickupAddress.isBlank()) pickupAddress = myLocStr
                        }
                    }
                }
            } catch (_: SecurityException) {}
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        hasLocationPermission = fineGranted || coarseGranted
        if (hasLocationPermission) {
            fetchExactLocation()
        }
    }

    LaunchedEffect(Unit) {
        val fineLocation = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarseLocation = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        hasLocationPermission = fineLocation == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseLocation == android.content.pm.PackageManager.PERMISSION_GRANTED

        if (hasLocationPermission) {
            fetchExactLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    var driverOffers by remember { mutableStateOf<List<DriverOffer>>(emptyList()) }
    var activeOffer by remember { mutableStateOf<DriverOffer?>(null) }
    var ratingGiven by remember { mutableStateOf(5) }
    var driverLatState by remember { mutableStateOf<Double?>(null) }
    var driverLngState by remember { mutableStateOf<Double?>(null) }
    var activeDriverAvatar by remember { mutableStateOf("") }

    val defaultPassengerName = stringResource(R.string.passenger_default)
    LaunchedEffect(Unit) {
        val details = SessionManager.getUserDetails()
        val pId = details["id"] ?: ""

        passengerName = details["name"] ?: defaultPassengerName
        passengerAvatar = details["avatar"] ?: ""

        if (pId.isNotEmpty()) {
            coroutineScope.launch {
                TarikiRepository.getUserFlow(pId).collect { user ->
                    if (user != null) {
                        passengerName = user.fullName ?: defaultPassengerName
                        passengerAvatar = user.profilePhotoUrl ?: ""
                    }
                }
            }

            val activeReq = TarikiRepository.getActiveRideRequestForPassenger(pId)
            if (activeReq != null) {
                proposedPrice = activeReq.finalPrice ?: activeReq.passengerProposedPrice
                distanceKm = activeReq.distanceKm ?: distanceKm
                pickupLat = activeReq.pickupLat
                pickupLng = activeReq.pickupLng
                pickupAddress = activeReq.pickupAddress
                destinationLat = activeReq.destinationLat
                destinationLng = activeReq.destinationLng
                destinationAddress = activeReq.destinationAddress

                when (activeReq.status) {
                    "searching" -> flowState = DeliveryFlowState.WaitingForOffers(activeReq, direction, packageType)
                    "accepted", "driver_arrived" -> {
                        val acceptedOffer = TarikiRepository.getAcceptedOfferForRide(activeReq.id)
                        if (acceptedOffer != null) {
                            activeOffer = acceptedOffer
                            flowState = DeliveryFlowState.RideAccepted(activeReq, acceptedOffer)
                        } else {
                            val fallbackOffer = DriverOffer(
                                rideRequestId = activeReq.id,
                                driverId = activeReq.acceptedDriverId ?: "",
                                offeredPrice = activeReq.finalPrice ?: activeReq.passengerProposedPrice,
                                status = "accepted"
                            )
                            activeOffer = fallbackOffer
                            flowState = DeliveryFlowState.RideAccepted(activeReq, fallbackOffer)
                        }
                    }
                    "picked_up", "in_progress" -> flowState = DeliveryFlowState.ActiveRide(activeReq)
                }
            }
        }
    }

    // Stream driver's real-time position and profile photo
    LaunchedEffect(flowState) {
        val targetDriverId = when (val s = flowState) {
            is DeliveryFlowState.RideAccepted -> s.acceptedOffer.driverId
            is DeliveryFlowState.ActiveRide -> s.rideRequest.acceptedDriverId ?: activeOffer?.driverId ?: ""
            else -> ""
        }
        if (targetDriverId.isNotEmpty()) {
            coroutineScope.launch {
                TarikiRepository.observeDriverLocation(targetDriverId).collect { loc ->
                    if (loc != null) {
                        driverLatState = loc.first
                        driverLngState = loc.second
                    }
                }
            }
            coroutineScope.launch {
                TarikiRepository.getUserById(targetDriverId).onSuccess { u ->
                    if (u != null && !u.profilePhotoUrl.isNullOrBlank()) {
                        activeDriverAvatar = u.profilePhotoUrl
                    }
                }
            }
        }
    }

    LaunchedEffect(flowState) {
        if (flowState is DeliveryFlowState.WaitingForOffers) {
            val req = (flowState as DeliveryFlowState.WaitingForOffers).rideRequest
            TarikiRepository.observeDriverOffers(req.id).collectLatest { offers ->
                driverOffers = offers
            }
        } else if (flowState is DeliveryFlowState.RideAccepted) {
            val req = (flowState as DeliveryFlowState.RideAccepted).rideRequest
            val acceptedOffer = (flowState as DeliveryFlowState.RideAccepted).acceptedOffer
            TarikiRepository.observeRideRequest(req.id).collectLatest { updated ->
                if (updated != null) {
                    if (updated.status == "picked_up" || updated.status == "in_progress") {
                        flowState = DeliveryFlowState.ActiveRide(updated)
                    } else if (updated.status == "cancelled" || updated.status == "completed") {
                        flowState = DeliveryFlowState.Idle
                    } else {
                        flowState = DeliveryFlowState.RideAccepted(updated, acceptedOffer)
                    }
                }
            }
        } else if (flowState is DeliveryFlowState.ActiveRide) {
            val req = (flowState as DeliveryFlowState.ActiveRide).rideRequest
            TarikiRepository.observeRideRequest(req.id).collectLatest { updated ->
                if (updated != null) {
                    if (updated.status == "completed") {
                        flowState = DeliveryFlowState.Completed(updated)
                    } else if (updated.status == "cancelled") {
                        flowState = DeliveryFlowState.Idle
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.group),
                            contentAlignment = Alignment.Center
                        ) {
                            if (passengerAvatar.isNotBlank()) {
                                coil.compose.AsyncImage(
                                    model = passengerAvatar,
                                    contentDescription = "Profile Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = passengerName.take(1).uppercase(),
                                    color = palette.text,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = passengerName.ifEmpty { stringResource(R.string.passenger) },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onNavigateToProfile) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (flowState is DeliveryFlowState.EnterPackageDetails) {
                SetDestinationScreen(
                    initialPickupAddress = pickupAddress,
                    initialPickupLat = pickupLat,
                    initialPickupLng = pickupLng,
                    currentLat = pickupLat,
                    currentLng = pickupLng,
                    hasLocationPermission = hasLocationPermission,
                    onBack = { flowState = DeliveryFlowState.Idle },
                    onLocationsSelected = { pName, pLat, pLng, dName, dLat, dLng ->
                        pickupAddress = pName
                        pickupLat = pLat
                        pickupLng = pLng
                        destinationAddress = dName
                        destinationLat = dLat
                        destinationLng = dLng
                        val exactDist = LocationUtils.calculateDistanceKm(pLat, pLng, dLat, dLng)
                        val calcDist = Math.round(exactDist * 10.0) / 10.0
                        distanceKm = if (calcDist <= 0.1) 3.5 else calcDist
                        proposedPrice = LocationUtils.getSuggestedPrice(distanceKm)
                        flowState = DeliveryFlowState.ProposePrice
                    }
                )
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    val isWaiting = flowState is DeliveryFlowState.WaitingForOffers
                    val isAccepted = flowState is DeliveryFlowState.RideAccepted || flowState is DeliveryFlowState.ActiveRide

                    TarikiMapView(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 180.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(20.dp)),
                        pickupLat = pickupLat,
                        pickupLng = pickupLng,
                        destLat = if (destinationAddress.isNotBlank()) destinationLat else null,
                        destLng = if (destinationAddress.isNotBlank()) destinationLng else null,
                        pickupAddress = pickupAddress,
                        destinationAddress = if (destinationAddress.isNotBlank()) destinationAddress else null,
                        showDrivers = isWaiting || isAccepted,
                        hasLocationPermission = hasLocationPermission,
                        driverLat = driverLatState,
                        driverLng = driverLngState,
                        driverAvatar = activeDriverAvatar
                    )

                    AnimatedContent(
                        targetState = flowState,
                        transitionSpec = {
                            slideInVertically { h -> h / 4 } + fadeIn() togetherWith fadeOut()
                        },
                        contentKey = { it::class },
                        label = "deliveryBottomContent"
                    ) { state ->
                        when (state) {
                            is DeliveryFlowState.Idle -> {
                                BottomParcelSelectorCard(
                                    direction = direction,
                                    packageType = packageType,
                                    packageDescription = packageDescription,
                                    contactPhone = contactPhone,
                                    onDirectionChange = { direction = it },
                                    onPackageTypeChange = { packageType = it },
                                    onDescriptionChange = { packageDescription = it },
                                    onContactPhoneChange = { contactPhone = it },
                                    onStartOrder = { flowState = DeliveryFlowState.EnterPackageDetails }
                                )
                            }
                            is DeliveryFlowState.EnterPackageDetails -> {}
                            is DeliveryFlowState.ProposePrice -> {
                                BottomPriceProposalCard(
                                    suggestedPrice = LocationUtils.getSuggestedPrice(distanceKm),
                                    selectionPrice = proposedPrice,
                                    distance = distanceKm,
                                    onPriceChange = { proposedPrice = it },
                                    onSubmit = {
                                        coroutineScope.launch {
                                            val session = SessionManager.getUser()
                                            val custId = session?.first ?: "sim_cust"

                                            val deliveryObj = Delivery(
                                                customerId = custId,
                                                direction = direction,
                                                pickupLat = pickupLat,
                                                pickupLng = pickupLng,
                                                pickupAddress = pickupAddress,
                                                dropoffLat = destinationLat,
                                                dropoffLng = destinationLng,
                                                dropoffAddress = destinationAddress,
                                                proposedPrice = proposedPrice,
                                                distanceKm = distanceKm,
                                                status = "searching"
                                            )
                                            val pkgObj = DeliveryPackage(
                                                deliveryId = "",
                                                packageType = packageType,
                                                description = packageDescription,
                                                pickupContactPhone = if (direction == "send") "" else contactPhone,
                                                dropoffContactPhone = if (direction == "send") contactPhone else ""
                                            )

                                            TarikiRepository.createDelivery(deliveryObj, pkgObj).onSuccess { saved ->
                                                val req = RideRequest(
                                                    id = saved.id,
                                                    passengerId = saved.customerId,
                                                    pickupLat = saved.pickupLat,
                                                    pickupLng = saved.pickupLng,
                                                    pickupAddress = saved.pickupAddress ?: "",
                                                    destinationLat = saved.dropoffLat,
                                                    destinationLng = saved.dropoffLng,
                                                    destinationAddress = saved.dropoffAddress ?: "",
                                                    passengerProposedPrice = saved.proposedPrice ?: proposedPrice,
                                                    distanceKm = saved.distanceKm,
                                                    status = saved.status
                                                )
                                                driverOffers = emptyList()
                                                flowState = DeliveryFlowState.WaitingForOffers(req, direction, packageType)
                                            }
                                        }
                                    },
                                    onBack = { flowState = DeliveryFlowState.Idle }
                                )
                            }
                            is DeliveryFlowState.WaitingForOffers -> {
                                BottomWaitingCard(
                                    priceProposed = proposedPrice,
                                    offers = driverOffers,
                                    onAccept = { offer ->
                                        coroutineScope.launch {
                                            val result = TarikiRepository.acceptDriverOffer(state.rideRequest.id, offer)
                                            result.onSuccess {
                                                activeOffer = offer
                                                flowState = DeliveryFlowState.RideAccepted(state.rideRequest, offer)
                                            }
                                        }
                                    },
                                    onDecline = { offer ->
                                        driverOffers = driverOffers.filter { it.id != offer.id }
                                        coroutineScope.launch {
                                            TarikiRepository.rejectDriverOffer(offer.id)
                                        }
                                    },
                                    onCancel = {
                                        coroutineScope.launch {
                                            TarikiRepository.updateRideStatus(state.rideRequest.id, "cancelled")
                                            flowState = DeliveryFlowState.Idle
                                        }
                                    }
                                )
                            }
                            is DeliveryFlowState.RideAccepted -> {
                                BottomAcceptedCard(
                                    offer = state.acceptedOffer,
                                    status = state.rideRequest.status,
                                    onCancel = {
                                        coroutineScope.launch {
                                            TarikiRepository.updateRideStatus(state.rideRequest.id, "cancelled")
                                            flowState = DeliveryFlowState.Idle
                                        }
                                    }
                                )
                            }
                            is DeliveryFlowState.ActiveRide -> {
                                BottomActiveCard(price = state.rideRequest.finalPrice ?: proposedPrice)
                            }
                            is DeliveryFlowState.Completed -> {
                                BottomCompletedCard(
                                    rating = ratingGiven,
                                    onRatingChange = { ratingGiven = it },
                                    onDone = { flowState = DeliveryFlowState.Idle }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Sheets ─────────────────────────────

@Composable
fun BottomParcelSelectorCard(
    direction: String,
    packageType: String,
    packageDescription: String,
    contactPhone: String,
    onDirectionChange: (String) -> Unit,
    onPackageTypeChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onContactPhoneChange: (String) -> Unit,
    onStartOrder: () -> Unit
) {
    val directions = listOf("send" to "إرسال", "receive" to "استقبال")
    val packageTypes = listOf(
        Triple("documents", "وثائق", "أوراق ومستندات"),
        Triple("food", "طعام", "وجبات وأطعمة"),
        Triple("small", "طرد صغير", "حتى 3 كغ"),
        Triple("medium", "طرد متوسط", "حتى 10 كغ"),
        Triple("large", "طرد كبير", "أجهزة وحقائب"),
        Triple("other", "أخرى", "أغراض متعددة")
    )

    SheetContainer {
        // Segmented control
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(CircleShape)
                .background(palette.group)
                .padding(4.dp)
        ) {
            directions.forEach { (key, label) ->
                val isSelected = direction == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(if (isSelected) palette.selected else Color.Transparent)
                        .clickable { onDirectionChange(key) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) palette.text else palette.muted
                    )
                }
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionLabel("نوع الطرد")

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            packageTypes.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.forEach { (key, title, hint) ->
                        val isSelected = packageType == key
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(GroupShape)
                                .background(palette.group)
                                .border(
                                    BorderStroke(1.5.dp, if (isSelected) palette.text else Color.Transparent),
                                    GroupShape
                                )
                                .clickable { onPackageTypeChange(key) }
                                .padding(horizontal = 6.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1)
                            Spacer(Modifier.height(2.dp))
                            Text(hint, fontSize = 10.sp, color = palette.muted, maxLines = 1)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        PrimaryButton(
            text = "تحديد عنوان الاستلام والتسليم",
            onClick = onStartOrder,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun BottomPriceProposalCard(
    suggestedPrice: Int,
    selectionPrice: Int,
    distance: Double,
    onPriceChange: (Int) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    val displayStr = if (selectionPrice == 0) "" else selectionPrice.toString()
    val currency = stringResource(R.string.dzd)

    SheetContainer {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = palette.text)
            }
            Spacer(Modifier.width(4.dp))
            SheetTitle(stringResource(R.string.propose_price))
        }

        Spacer(Modifier.height(4.dp))

        Text(
            text = "${displayStr.ifEmpty { "0" }} $currency",
            fontSize = 36.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = stringResource(R.string.negotiate_price) + ": $suggestedPrice $currency  ·  " +
                "${String.format("%.1f", distance)} km",
            fontSize = 12.sp,
            color = palette.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        val keys = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("", "0", "⌫")
        )
        // Keep the keypad left-to-right even when the app is in Arabic
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                keys.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .clip(CircleShape)
                                    .then(
                                        if (key.isNotEmpty()) Modifier.clickable {
                                            if (key == "⌫") {
                                                onPriceChange(displayStr.dropLast(1).toIntOrNull() ?: 0)
                                            } else {
                                                val newVal = (displayStr + key).toIntOrNull() ?: return@clickable
                                                if (newVal <= 99999) onPriceChange(newVal)
                                            }
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (key == "⌫") {
                                    Icon(
                                        imageVector = Icons.Default.Backspace,
                                        contentDescription = "Delete",
                                        tint = palette.text,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Text(key, fontSize = 22.sp, color = palette.text)
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        PrimaryButton(
            text = "البحث عن مندوب",
            onClick = onSubmit,
            enabled = selectionPrice > 0,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun BottomWaitingCard(
    priceProposed: Int,
    offers: List<DriverOffer>,
    onAccept: (DriverOffer) -> Unit,
    onDecline: (DriverOffer) -> Unit,
    onCancel: () -> Unit
) {
    SheetContainer {
        SheetTitle(
            title = "جاري البحث عن مندوب",
            subtitle = stringResource(R.string.price_received_msg, priceProposed.toString())
        )
        Spacer(Modifier.height(14.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp),
            color = palette.text,
            trackColor = palette.group
        )
        Spacer(Modifier.height(14.dp))

        if (offers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(GroupShape)
                    .background(palette.group),
                contentAlignment = Alignment.Center
            ) {
                Text("في انتظار عروض المندوبين", color = palette.muted, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(offers) { offer ->
                    OfferRowItem(offer = offer, onAccept = { onAccept(offer) }, onDecline = { onDecline(offer) })
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        SecondaryButton(
            text = stringResource(R.string.cancel),
            onClick = onCancel,
            contentColor = palette.danger,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun OfferRowItem(
    offer: DriverOffer,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val driverDefaultStr = stringResource(R.string.driver_default)
    var driverName by remember(offer.driverId) { mutableStateOf(driverDefaultStr) }
    var vehicleDetails by remember(offer.driverId) { mutableStateOf("...") }

    LaunchedEffect(offer.driverId) {
        TarikiRepository.getUserById(offer.driverId).onSuccess { user ->
            if (user != null && !user.fullName.isNullOrBlank()) {
                driverName = user.fullName
            }
        }
        TarikiRepository.getDriverProfile(offer.driverId).onSuccess { profile ->
            if (profile != null) {
                vehicleDetails = "${profile.carBrand} ${profile.carModel}"
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(palette.group)
            .padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(driverName, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1)
            Text(vehicleDetails, fontSize = 12.sp, color = palette.muted, maxLines = 1)
        }

        Text(
            text = "${offer.offeredPrice} " + stringResource(R.string.dzd),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.text,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Button(
            onClick = onAccept,
            colors = ButtonDefaults.buttonColors(containerColor = palette.action, contentColor = palette.onAction),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.height(34.dp),
            shape = CircleShape
        ) {
            Text(stringResource(R.string.accept), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = onDecline, modifier = Modifier.size(36.dp)) {
            Icon(
                Icons.Default.Close,
                contentDescription = "Decline",
                tint = palette.muted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun BottomAcceptedCard(
    offer: DriverOffer?,
    status: String = "accepted",
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    val driverId = offer?.driverId ?: ""
    val driverDefaultStr = stringResource(R.string.driver_default)
    var driverName by remember(driverId) { mutableStateOf(driverDefaultStr) }
    var driverPhone by remember(driverId) { mutableStateOf("") }

    LaunchedEffect(driverId) {
        if (driverId.isNotEmpty()) {
            TarikiRepository.getUserById(driverId).onSuccess { user ->
                if (user != null) {
                    if (!user.fullName.isNullOrBlank()) driverName = user.fullName
                    driverPhone = user.phone
                }
            }
        }
    }

    SheetContainer {
        SheetTitle(
            title = "تم قبول الطلب",
            subtitle = if (status == "driver_arrived") "وصل المندوب لاستلام الطرد"
            else "المندوب في الطريق لاستلام الطرد"
        )
        Spacer(Modifier.height(16.dp))

        InfoGroup {
            InfoRow("المندوب", driverName)
            RowDivider()
            InfoRow("السعر", "${offer?.offeredPrice ?: 0} " + stringResource(R.string.dzd))
        }

        Spacer(Modifier.height(16.dp))

        PrimaryButton(
            text = "الاتصال بالمندوب",
            enabled = driverPhone.isNotEmpty(),
            onClick = {
                try {
                    val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                        data = android.net.Uri.parse("tel:$driverPhone")
                    }
                    context.startActivity(intent)
                } catch (_: Exception) {}
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = stringResource(R.string.cancel),
            onClick = onCancel,
            contentColor = palette.danger,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun BottomActiveCard(price: Int) {
    SheetContainer {
        SheetTitle(
            title = "الطرد في الطريق",
            subtitle = "المندوب متجه إلى وجهة التسليم"
        )
        Spacer(Modifier.height(16.dp))
        InfoGroup {
            InfoRow("المبلغ المطلوب دفعه", "$price " + stringResource(R.string.dzd))
        }
    }
}

@Composable
fun BottomCompletedCard(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    onDone: () -> Unit
) {
    SheetContainer {
        SheetTitle(
            title = "تم تسليم الطرد",
            subtitle = "قيّم تجربتك مع المندوب"
        )
        Spacer(Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            for (i in 1..5) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "$i",
                    tint = if (i <= rating) palette.text else palette.divider,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .clickable { onRatingChange(i) }
                )
            }
        }

        Spacer(Modifier.height(20.dp))

        PrimaryButton(text = "إنهاء", onClick = onDone, modifier = Modifier.fillMaxWidth())
    }
}