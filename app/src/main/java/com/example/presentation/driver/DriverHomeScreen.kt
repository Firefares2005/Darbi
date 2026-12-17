package com.example.presentation.driver

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.core.config.SessionManager
import com.example.data.models.DriverOffer
import com.example.data.models.RideRequest
import com.example.data.repository.TarikiRepository
import com.example.presentation.components.TarikiMapView
import com.example.ui.theme.TarikiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

sealed class DriverFlowState {
    object Offline : DriverFlowState()
    object IdleOnline : DriverFlowState()
    data class NegotiationOffer(val rideRequest: RideRequest) : DriverFlowState()
    data class WaitingForPassenger(val rideRequest: RideRequest, val offer: DriverOffer) : DriverFlowState()
    data class RideAccepted(val rideRequest: RideRequest) : DriverFlowState()
    data class DriveInProgress(val rideRequest: RideRequest) : DriverFlowState()
    data class DriveCompleted(val rideRequest: RideRequest) : DriverFlowState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverHomeScreen(
    phone: String,
    onLogout: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var flowState by remember { mutableStateOf<DriverFlowState>(DriverFlowState.Offline) }

    var driverName by remember { mutableStateOf("") }
    var driverRating by remember { mutableStateOf("5.0") }
    var driverId by remember { mutableStateOf("") }
    var driverAvatar by remember { mutableStateOf("") }
    var isVerified by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val fusedLocationClient = remember { com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(context) }

    var driverLat by remember { mutableStateOf<Double?>(null) }
    var driverLng by remember { mutableStateOf<Double?>(null) }
    var hasLocationPermission by remember { mutableStateOf(false) }

    val fetchExactLocation = remember(fusedLocationClient, flowState, driverId) {
        {
            try {
                val fineCheck = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                val coarseCheck = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (fineCheck == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseCheck == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    fusedLocationClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).addOnSuccessListener { loc ->
                        if (loc != null) {
                            driverLat = loc.latitude
                            driverLng = loc.longitude
                            if (flowState !is DriverFlowState.Offline && driverId.isNotEmpty()) {
                                coroutineScope.launch {
                                    TarikiRepository.updateDriverLocationInDb(driverId, loc.latitude, loc.longitude)
                                }
                            }
                        } else {
                            try {
                                val fineCheckInner = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                                val coarseCheckInner = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (fineCheckInner == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseCheckInner == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                        if (lastLoc != null) {
                                            driverLat = lastLoc.latitude
                                            driverLng = lastLoc.longitude
                                            if (flowState !is DriverFlowState.Offline && driverId.isNotEmpty()) {
                                                coroutineScope.launch {
                                                    TarikiRepository.updateDriverLocationInDb(driverId, lastLoc.latitude, lastLoc.longitude)
                                                }
                                            }
                                        }
                                    }
                                }
                            } catch (e: SecurityException) {}
                        }
                    }
                }
            } catch (e: SecurityException) {}
        }
    }

    val gpsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            fetchExactLocation()
        }
    }

    val checkAndRequestGps = remember(context) {
        {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
            val isGpsEnabled = try {
                locationManager.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                locationManager.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            } catch (e: Exception) {
                false
            }
            if (!isGpsEnabled) {
                try {
                    val intent = android.content.Intent(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    val locationRequest = com.google.android.gms.location.LocationRequest.Builder(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        5000
                    ).build()

                    val builder = com.google.android.gms.location.LocationSettingsRequest.Builder()
                        .addLocationRequest(locationRequest)
                        .setAlwaysShow(true)

                    val client = com.google.android.gms.location.LocationServices.getSettingsClient(context)
                    val task = client.checkLocationSettings(builder.build())

                    task.addOnFailureListener { exception ->
                        if (exception is com.google.android.gms.common.api.ResolvableApiException) {
                            try {
                                val intentSenderRequest = androidx.activity.result.IntentSenderRequest.Builder(exception.resolution.intentSender).build()
                                gpsLauncher.launch(intentSenderRequest)
                            } catch (sendEx: Exception) {}
                        }
                    }
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        hasLocationPermission = fineGranted || coarseGranted
        if (hasLocationPermission) {
            checkAndRequestGps()
            fetchExactLocation()
        }
    }

    LaunchedEffect(Unit) {
        val fineLocation = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarseLocation = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        hasLocationPermission = fineLocation == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseLocation == android.content.pm.PackageManager.PERMISSION_GRANTED
        
        if (hasLocationPermission) {
            checkAndRequestGps()
            fetchExactLocation()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    LaunchedEffect(flowState, driverId) {
        if (driverId.isNotEmpty()) {
            fetchExactLocation() 
        }
        while (flowState !is DriverFlowState.Offline && driverId.isNotEmpty()) {
            delay(10000)
            fetchExactLocation()
        }
    }

    var availableRides by remember { mutableStateOf<List<RideRequest>>(emptyList()) }
    var activeOfferPrice by remember { mutableStateOf(200) }
    var ratingGiven by remember { mutableStateOf(5) }

    val defaultDriverName = stringResource(R.string.driver_default)
    LaunchedEffect(Unit) {
        val details = SessionManager.getUserDetails()
        driverId = details["id"] ?: "sim_driver"
        
        // Initial values from session
        driverName = details["name"] ?: defaultDriverName
        driverAvatar = details["avatar"] ?: ""

        if (driverId.isNotEmpty() && driverId != "sim_driver") {
            // Observe user changes from Room
            coroutineScope.launch {
                TarikiRepository.getUserFlow(driverId).collect { user ->
                    if (user != null) {
                        driverName = user.fullName ?: defaultDriverName
                        driverAvatar = user.profilePhotoUrl ?: ""
                        driverRating = (user.rating ?: 5.0).toString()
                    }
                }
            }

            coroutineScope.launch {
                TarikiRepository.getDriverProfileFlow(driverId).collect { profile ->
                    if (profile != null) {
                        isVerified = profile.verificationStatus == "approved"
                    }
                }
            }

            val activeReq = TarikiRepository.getActiveRideRequestForDriver(driverId)
            if (activeReq != null) {
                flowState = when (activeReq.status) {
                    "accepted", "driver_arrived" -> DriverFlowState.RideAccepted(activeReq)
                    "in_progress" -> DriverFlowState.DriveInProgress(activeReq)
                    else -> DriverFlowState.Offline
                }
            } else {
                val pendingOffer = TarikiRepository.getPendingOfferForDriver(driverId)
                if (pendingOffer != null) {
                    val rideReq = TarikiRepository.getRideRequestById(pendingOffer.rideRequestId)
                    if (rideReq != null && rideReq.status == "searching") {
                        flowState = DriverFlowState.WaitingForPassenger(rideReq, pendingOffer)
                    } else {
                        val profile = TarikiRepository.getDriverProfile(driverId).getOrNull()
                        if (profile?.isOnline == true) {
                            flowState = DriverFlowState.IdleOnline
                        }
                    }
                } else {
                    coroutineScope.launch {
                        TarikiRepository.getDriverProfileFlow(driverId).collect { profile ->
                            if (profile?.isOnline == true) {
                                flowState = DriverFlowState.IdleOnline
                            }
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(flowState, isVerified) {
        while (flowState is DriverFlowState.IdleOnline) {
            if (isVerified) {
                TarikiRepository.getAvailableRideRequests(
                    driverLat = driverLat,
                    driverLng = driverLng,
                    radiusKm = 2.0
                ).onSuccess { requests ->
                    availableRides = requests
                }
            } else {
                availableRides = emptyList()
            }
            delay(5000)
        }
    }

    LaunchedEffect(flowState, driverId) {
        if (flowState is DriverFlowState.WaitingForPassenger) {
            val state = (flowState as DriverFlowState.WaitingForPassenger)
            val offerId = state.offer.id ?: ""
            while (true) {
                try {
                    val current = TarikiRepository.getRideRequestById(state.rideRequest.id ?: "")
                    if (current != null) {
                        when {
                            current.status == "accepted" && (
                                    current.acceptedDriverId == driverId ||
                                            current.acceptedDriverId?.trim() == driverId.trim()
                                    ) -> {
                                flowState = DriverFlowState.RideAccepted(current)
                                break
                            }
                            current.status == "cancelled" -> {
                                flowState = DriverFlowState.IdleOnline
                                break
                            }
                        }
                    }
                    val isRejected = TarikiRepository.isOfferRejected(offerId)
                    if (isRejected) {
                        flowState = DriverFlowState.IdleOnline
                        break
                    }
                } catch (_: Exception) {}
                delay(2000)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                if (driverAvatar.isNotBlank()) {
                                    coil.compose.AsyncImage(
                                        model = driverAvatar,
                                        contentDescription = "Profile Photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        error = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person),
                                        placeholder = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person)
                                    )
                                } else {
                                    Text(
                                        text = driverName.take(1).uppercase(),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = driverName.ifEmpty { stringResource(R.string.driver) },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    if (isVerified) {
                                        Spacer(Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = "Verified Driver",
                                            tint = Color(0xFF1DA1F2),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(onClick = onNavigateToProfile) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            Switch(
                                checked = flowState !is DriverFlowState.Offline,
                                onCheckedChange = { isChecked ->
                                    coroutineScope.launch {
                                        TarikiRepository.setDriverOnline(driverId, isChecked).onSuccess {
                                            flowState = if (isChecked) DriverFlowState.IdleOnline else DriverFlowState.Offline
                                        }
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                                    uncheckedThumbColor = MaterialTheme.colorScheme.outline,
                                    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        }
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
            Column(modifier = Modifier.fillMaxSize()) {
                val myLocStr = stringResource(R.string.my_location)
                TarikiMapView(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    pickupLat = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.pickupLat
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.pickupLat
                        is DriverFlowState.RideAccepted -> s.rideRequest.pickupLat
                        is DriverFlowState.DriveInProgress -> s.rideRequest.pickupLat
                        is DriverFlowState.DriveCompleted -> s.rideRequest.pickupLat
                        else -> driverLat ?: 36.7538
                    },
                    pickupLng = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.pickupLng
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.pickupLng
                        is DriverFlowState.RideAccepted -> s.rideRequest.pickupLng
                        is DriverFlowState.DriveInProgress -> s.rideRequest.pickupLng
                        is DriverFlowState.DriveCompleted -> s.rideRequest.pickupLng
                        else -> driverLng ?: 3.0588
                    },
                    destLat = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.destinationLat
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.destinationLat
                        is DriverFlowState.RideAccepted -> s.rideRequest.destinationLat
                        is DriverFlowState.DriveInProgress -> s.rideRequest.destinationLat
                        is DriverFlowState.DriveCompleted -> s.rideRequest.destinationLat
                        else -> null
                    },
                    destLng = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.destinationLng
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.destinationLng
                        is DriverFlowState.RideAccepted -> s.rideRequest.destinationLng
                        is DriverFlowState.DriveInProgress -> s.rideRequest.destinationLng
                        is DriverFlowState.DriveCompleted -> s.rideRequest.destinationLng
                        else -> null
                    },
                    pickupAddress = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.pickupAddress
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.pickupAddress
                        is DriverFlowState.RideAccepted -> s.rideRequest.pickupAddress
                        is DriverFlowState.DriveInProgress -> s.rideRequest.pickupAddress
                        is DriverFlowState.DriveCompleted -> s.rideRequest.pickupAddress
                        else -> myLocStr
                    },
                    destinationAddress = when (val s = flowState) {
                        is DriverFlowState.NegotiationOffer -> s.rideRequest.destinationAddress
                        is DriverFlowState.WaitingForPassenger -> s.rideRequest.destinationAddress
                        is DriverFlowState.RideAccepted -> s.rideRequest.destinationAddress
                        is DriverFlowState.DriveInProgress -> s.rideRequest.destinationAddress
                        is DriverFlowState.DriveCompleted -> s.rideRequest.destinationAddress
                        else -> null
                    },
                    showDrivers = flowState !is DriverFlowState.Offline,
                    hasLocationPermission = hasLocationPermission,
                    driverLat = if (flowState is DriverFlowState.Offline || flowState is DriverFlowState.IdleOnline) null else driverLat,
                    driverLng = if (flowState is DriverFlowState.Offline || flowState is DriverFlowState.IdleOnline) null else driverLng
                )

                AnimatedContent(
                    targetState = flowState,
                    transitionSpec = {
                        slideInVertically { h -> h } + fadeIn() togetherWith slideOutVertically { h -> -h } + fadeOut()
                    },
                    label = "driverBottomPanel"
                ) { state ->
                    when (state) {
                        is DriverFlowState.Offline -> {
                            DriverOfflineBottomCard()
                        }
                        is DriverFlowState.IdleOnline -> {
                            DriverIdleOnlineBottomCard(
                                rides = availableRides,
                                isVerified = isVerified,
                                onSelect = { request ->
                                    activeOfferPrice = request.passengerProposedPrice
                                    flowState = DriverFlowState.NegotiationOffer(request)
                                },
                                onNavigateToDocuments = {
                                    onNavigateToProfile()
                                }
                            )
                        }
                        is DriverFlowState.NegotiationOffer -> {
                            DriverNegotiationBottomCard(
                                ride = state.rideRequest,
                                proposedPrice = activeOfferPrice,
                                onPriceChange = { activeOfferPrice = it },
                                onSend = {
                                    coroutineScope.launch {
                                        val offer = DriverOffer(
                                            rideRequestId = state.rideRequest.id ?: "",
                                            driverId = driverId,
                                            offeredPrice = activeOfferPrice,
                                            status = "pending",
                                            driverLat = 36.75,
                                            driverLng = 3.05,
                                            etaMinutes = 3
                                        )
                                        TarikiRepository.createDriverOffer(offer).onSuccess { savedOffer ->
                                            flowState = DriverFlowState.WaitingForPassenger(state.rideRequest, savedOffer)
                                        }
                                    }
                                },
                                onDecline = {
                                    flowState = DriverFlowState.IdleOnline
                                }
                            )
                        }
                        is DriverFlowState.WaitingForPassenger -> {
                            DriverWaitingForResponseBottomCard(offerPrice = state.offer.offeredPrice)
                        }
                        is DriverFlowState.RideAccepted -> {
                            DriverTripAcceptedBottomCard(
                                ride = state.rideRequest,
                                onArrive = {
                                    coroutineScope.launch {
                                        TarikiRepository.updateRideStatus(state.rideRequest.id ?: "", "driver_arrived")
                                        flowState = DriverFlowState.DriveInProgress(state.rideRequest)
                                    }
                                }
                            )
                        }
                        is DriverFlowState.DriveInProgress -> {
                            DriverTripInProgressBottomCard(
                                ride = state.rideRequest,
                                onEnd = {
                                    coroutineScope.launch {
                                        TarikiRepository.updateRideStatus(state.rideRequest.id ?: "", "completed")
                                        flowState = DriverFlowState.DriveCompleted(state.rideRequest)
                                    }
                                }
                            )
                        }
                        is DriverFlowState.DriveCompleted -> {
                            DriverCompletedBottomCard(
                                rating = ratingGiven,
                                onRatingChange = { ratingGiven = it },
                                onDone = { flowState = DriverFlowState.IdleOnline }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun driverVibrate(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator.vibrate(
                VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(40)
            }
        }
    } catch (_: Exception) {}
}

@Composable
fun DriverOfflineBottomCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.offline) + " 🔴",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.offline_msg),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DriverIdleOnlineBottomCard(
    rides: List<RideRequest>,
    isVerified: Boolean = true,
    onSelect: (RideRequest) -> Unit,
    onNavigateToDocuments: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.online) + " 🟢",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )

                if (!isVerified) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFF3E0),
                        border = BorderStroke(1.dp, Color(0xFFFFB74D))
                    ) {
                        Text(
                            text = "قيد التوثيق ⏳",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFE65100),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (!isVerified) {
                // Pending Verification Notice Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.HourglassTop,
                            contentDescription = "Pending Verification",
                            tint = Color(0xFFF57C00),
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "حسابك قيد المراجعة والتأكيد ⏳",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "عذراً، لا يمكنك رؤية أو استقبال طلبات الرحلات حتى يتم مراجعة وتأكيد وثائقك من قبل إدارة طريقي.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onNavigateToDocuments,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(text = "مراجعة / رفع الوثائق 📄", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else if (rides.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "في انتظار طلبات الركاب بالقرب منك...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rides) { ride ->
                        AvailableRideItem(ride = ride, onSelect = { onSelect(ride) })
                    }
                }
            }
        }
    }
}

@Composable
fun AvailableRideItem(
    ride: RideRequest,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .clickable { onSelect() }
            .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.passenger_label) + ": ${ride.pickupAddress.take(20)}...",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = stringResource(R.string.where_to) + ": ${ride.destinationAddress.take(20)}...",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${ride.passengerProposedPrice} " + stringResource(R.string.dzd),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = stringResource(R.string.make_offer_btn),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun DriverNegotiationBottomCard(
    ride: RideRequest,
    proposedPrice: Int,
    onPriceChange: (Int) -> Unit,
    onSend: () -> Unit,
    onDecline: () -> Unit
) {
    val context = LocalContext.current
    val displayStr = if (proposedPrice == 0) "" else proposedPrice.toString()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.negotiate_price),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = stringResource(R.string.pickup_location) + ": ${ride.pickupAddress}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.where_to) + ": ${ride.destinationAddress}",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = if (displayStr.isEmpty()) "0" else displayStr,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.dzd),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(12.dp))

            val keys = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("", "0", "⌫")
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                keys.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (key.isEmpty()) Color.Transparent
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .then(
                                        if (key.isNotEmpty()) Modifier.clickable {
                                            driverVibrate(context)
                                            if (key == "⌫") {
                                                if (displayStr.isNotEmpty()) {
                                                    val newStr = displayStr.dropLast(1)
                                                    onPriceChange(
                                                        if (newStr.isEmpty()) 0
                                                        else newStr.toIntOrNull() ?: 0
                                                    )
                                                }
                                            } else {
                                                val newStr = displayStr + key
                                                val newVal = newStr.toIntOrNull() ?: return@clickable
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
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp)
                                    )
                                } else if (key.isNotEmpty()) {
                                    Text(
                                        text = key,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onSend,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = stringResource(R.string.send_offer), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                }

                OutlinedButton(
                    onClick = onDecline,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(text = stringResource(R.string.ignore))
                }
            }
        }
    }
}

@Composable
fun DriverWaitingForResponseBottomCard(offerPrice: Int) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.price_received_msg, offerPrice.toString()),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.passenger_waiting_offers),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DriverTripAcceptedBottomCard(
    ride: RideRequest,
    onArrive: () -> Unit
) {
    val context = LocalContext.current
    val passengerDefaultName = stringResource(R.string.passenger_default)
    var passengerName by remember(ride.passengerId) { mutableStateOf(passengerDefaultName) }
    var passengerPhone by remember(ride.passengerId) { mutableStateOf("") }

    LaunchedEffect(ride.passengerId) {
        TarikiRepository.getUserById(ride.passengerId).onSuccess { user ->
            if (user != null) {
                if (!user.fullName.isNullOrBlank()) {
                    passengerName = user.fullName
                }
                passengerPhone = user.phone
            }
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.ride_accepted) + " 🎉",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.driver_waiting),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "👤", fontSize = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(text = passengerName, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                    Text(text = "${ride.pickupAddress}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onArrive,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(text = stringResource(R.string.driver_arrived_msg), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                }

                if (passengerPhone.isNotEmpty()) {
                    Button(
                        onClick = {
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                                    data = android.net.Uri.parse("tel:$passengerPhone")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .width(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = "Call"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DriverTripInProgressBottomCard(
    ride: RideRequest,
    onEnd: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.on_way_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.on_way_msg),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = onEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text(text = stringResource(R.string.finish_trip), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
            }
        }
    }
}

@Composable
fun DriverCompletedBottomCard(
    rating: Int,
    onRatingChange: (Int) -> Unit,
    onDone: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.passenger_arrived_msg),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rate_customer),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..5) {
                    val tint = if (i <= rating) TarikiColors.Warning else MaterialTheme.colorScheme.outline
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { onRatingChange(i) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = stringResource(R.string.online_for_next), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
