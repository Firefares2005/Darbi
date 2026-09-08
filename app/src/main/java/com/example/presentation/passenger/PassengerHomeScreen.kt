package com.example.presentation.passenger

import android.Manifest
import android.widget.Space
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.config.SessionManager
import com.example.core.utils.LocationUtils
import com.example.core.utils.RouteUtils
import com.example.data.models.DriverOffer
import com.example.data.models.RideRequest
import com.example.data.repository.TarikiRepository
import com.example.presentation.components.TarikiMapView
import com.example.ui.theme.TarikiColors
import com.google.android.gms.location.LocationServices
import android.location.Geocoder
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

sealed class PassengerFlowState {
    object Idle : PassengerFlowState()
    object EnterLocations : PassengerFlowState()
    object ProposePrice : PassengerFlowState()
    data class WaitingForOffers(val rideRequest: RideRequest) : PassengerFlowState()
    data class RideAccepted(val rideRequest: RideRequest, val acceptedOffer: DriverOffer) : PassengerFlowState()
    data class ActiveRide(val rideRequest: RideRequest) : PassengerFlowState()
    data class Completed(val rideRequest: RideRequest) : PassengerFlowState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PassengerHomeScreen(
    phone: String,
    onLogout: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    var flowState by remember { mutableStateOf<PassengerFlowState>(PassengerFlowState.Idle) }

    var passengerName by remember { mutableStateOf("") }
    var passengerRating by remember { mutableStateOf("5.0") }
    var passengerAvatar by remember { mutableStateOf("") }
    
    val myLocStr = stringResource(R.string.my_location)
    var pickupAddress by remember { mutableStateOf("") }
    var destinationAddress by remember { mutableStateOf("") }
    var proposedPrice by remember { mutableStateOf(100) }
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
                    fusedLocationClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                        null
                    ).addOnSuccessListener { loc ->
                        if (loc != null) {
                            pickupLat = loc.latitude
                            pickupLng = loc.longitude
                            pickupAddress = myLocStr
                        } else {
                            try {
                                val fineCheckInner = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                                val coarseCheckInner = androidx.core.content.ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                                if (fineCheckInner == android.content.pm.PackageManager.PERMISSION_GRANTED || coarseCheckInner == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                    fusedLocationClient.lastLocation.addOnSuccessListener { lastLoc ->
                                        if (lastLoc != null) {
                                            pickupLat = lastLoc.latitude
                                            pickupLng = lastLoc.longitude
                                            pickupAddress = myLocStr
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

    var driverOffers by remember { mutableStateOf<List<DriverOffer>>(emptyList()) }
    var activeOffer by remember { mutableStateOf<DriverOffer?>(null) }
    var ratingGiven by remember { mutableStateOf(5) }

    var driverLatState by remember { mutableStateOf<Double?>(null) }
    var driverLngState by remember { mutableStateOf<Double?>(null) }

    val defaultPassengerName = stringResource(R.string.passenger_default)
    LaunchedEffect(flowState, pickupLat, pickupLng) {
        val driverId = when (val s = flowState) {
            is PassengerFlowState.RideAccepted -> s.acceptedOffer.driverId
            is PassengerFlowState.ActiveRide -> s.rideRequest.acceptedDriverId
            else -> null
        }
        if (driverId != null && pickupLat != 0.0 && pickupLng != 0.0) {
            if (driverId == "sim_driver_ahmed") {
                driverLatState = pickupLat + 0.008
                driverLngState = pickupLng - 0.008
            } else if (driverId == "sim_driver_kamal") {
                driverLatState = pickupLat - 0.01
                driverLngState = pickupLng + 0.01
            } else {
                while (true) {
                    TarikiRepository.getDriverProfile(driverId).onSuccess { profile ->
                        if (profile != null && profile.currentLat != null && profile.currentLng != null) {
                            driverLatState = profile.currentLat
                            driverLngState = profile.currentLng
                        }
                    }
                    delay(3000) 
                }
            }
        } else {
            driverLatState = null
            driverLngState = null
        }
    }

    LaunchedEffect(Unit) {
        val details = SessionManager.getUserDetails()
        val pId = details["id"] ?: ""
        
        // Initial values from session for immediate display
        passengerName = details["name"] ?: defaultPassengerName
        passengerAvatar = details["avatar"] ?: ""
        
        if (pId.isNotEmpty()) {
            // Observe user changes from Room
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
                    "searching" -> {
                        flowState = PassengerFlowState.WaitingForOffers(activeReq)
                    }
                    "accepted", "driver_arrived" -> {
                        val acceptedOffer = TarikiRepository.getAcceptedOfferForRide(activeReq.id ?: "")
                        if (acceptedOffer != null) {
                            activeOffer = acceptedOffer
                            flowState = PassengerFlowState.RideAccepted(activeReq, acceptedOffer)
                        } else {
                            val fallbackOffer = DriverOffer(
                                rideRequestId = activeReq.id ?: "",
                                driverId = activeReq.acceptedDriverId ?: "",
                                offeredPrice = activeReq.finalPrice ?: activeReq.passengerProposedPrice,
                                status = "accepted"
                            )
                            activeOffer = fallbackOffer
                            flowState = PassengerFlowState.RideAccepted(activeReq, fallbackOffer)
                        }
                    }
                    "in_progress" -> {
                        flowState = PassengerFlowState.ActiveRide(activeReq)
                    }
                }
            }
        }
    }

    LaunchedEffect(flowState) {
        if (flowState is PassengerFlowState.WaitingForOffers) {
            val req = (flowState as PassengerFlowState.WaitingForOffers).rideRequest
            TarikiRepository.observeDriverOffers(req.id ?: "").collectLatest { offers ->
                driverOffers = offers
            }
        } else if (flowState is PassengerFlowState.RideAccepted) {
            val req = (flowState as PassengerFlowState.RideAccepted).rideRequest
            val acceptedOffer = (flowState as PassengerFlowState.RideAccepted).acceptedOffer
            TarikiRepository.observeRideRequest(req.id ?: "").collectLatest { updated ->
                if (updated != null) {
                    if (updated.status == "in_progress") {
                        flowState = PassengerFlowState.ActiveRide(updated)
                    } else if (updated.status == "cancelled" || updated.status == "completed") {
                        flowState = PassengerFlowState.Idle
                    } else {
                        flowState = PassengerFlowState.RideAccepted(updated, acceptedOffer)
                    }
                }
            }
        } else if (flowState is PassengerFlowState.ActiveRide) {
            val req = (flowState as PassengerFlowState.ActiveRide).rideRequest
            TarikiRepository.observeRideRequest(req.id ?: "").collectLatest { updated ->
                if (updated != null && (updated.status == "completed" || updated.status == "cancelled")) {
                    flowState = PassengerFlowState.Idle
                }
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
                                if (passengerAvatar.isNotBlank()) {
                                    coil.compose.AsyncImage(
                                        model = passengerAvatar,
                                        contentDescription = "Profile Photo",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                        error = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person),
                                        placeholder = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person)
                                    )
                                } else {
                                    Text(
                                        text = passengerName.take(1).uppercase(),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = passengerName.ifEmpty { stringResource(R.string.passenger) },
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                        
                        IconButton(onClick = onNavigateToProfile) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onBackground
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
                val isWaiting = flowState is PassengerFlowState.WaitingForOffers
                val isAccepted = flowState is PassengerFlowState.RideAccepted || flowState is PassengerFlowState.ActiveRide
                
                TarikiMapView(
                    modifier = Modifier
                        .weight(1f)
                        .padding(16.dp),
                    pickupLat = pickupLat,
                    pickupLng = pickupLng,
                    destLat = if (destinationAddress.isNotBlank()) destinationLat else null,
                    destLng = if (destinationAddress.isNotBlank()) destinationLng else null,
                    pickupAddress = pickupAddress,
                    destinationAddress = if (destinationAddress.isNotBlank()) destinationAddress else null,
                    showDrivers = isWaiting || isAccepted,
                    hasLocationPermission = hasLocationPermission,
                    driverLat = driverLatState,
                    driverLng = driverLngState
                )

                AnimatedContent(
                    targetState = flowState,
                    transitionSpec = {
                        slideInVertically { h -> h } + fadeIn() togetherWith slideOutVertically { h -> -h } + fadeOut()
                    },
                    label = "flowBottomContent"
                ) { state ->
                    when (state) {
                        is PassengerFlowState.Idle -> {
                            BottomIdleCard(onSearchClick = { flowState = PassengerFlowState.EnterLocations })
                        }
                        is PassengerFlowState.EnterLocations -> {
                            BottomLocationsCard(
                                pickup = pickupAddress,
                                destination = destinationAddress,
                                onPickupChange = { pickupAddress = it },
                                onDestinationChange = { destinationAddress = it },
                                onSuggestionSelect = { name, lat, lng ->
                                    destinationAddress = name
                                    destinationLat = lat
                                    destinationLng = lng
                                    val exactDist = LocationUtils.calculateDistanceKm(pickupLat, pickupLng, lat, lng)
                                    distanceKm = Math.round(exactDist * 10.0) / 10.0
                                    proposedPrice = LocationUtils.getSuggestedPrice(distanceKm)
                                },
                                onNext = {
                                    if (destinationAddress.isNotBlank()) {
                                        if (distanceKm <= 0.1 || destinationLat == 36.76) {
                                            val randomDist = 3.0 + (Math.random() * 8.0)
                                            distanceKm = Math.round(randomDist * 10.0) / 10.0
                                            proposedPrice = LocationUtils.getSuggestedPrice(distanceKm)
                                        }
                                        flowState = PassengerFlowState.ProposePrice
                                    }
                                },
                                onBack = { flowState = PassengerFlowState.Idle }
                            )
                        }
                        is PassengerFlowState.ProposePrice -> {
                            BottomPriceProposalCard(
                                suggestedPrice = LocationUtils.getSuggestedPrice(distanceKm),
                                selectionPrice = proposedPrice,
                                distance = distanceKm,
                                onPriceChange = { proposedPrice = it },
                                onSubmit = {
                                    coroutineScope.launch {
                                        val session = SessionManager.getUser()
                                        val req = RideRequest(
                                            passengerId = session?.first ?: "sim_pass",
                                            pickupLat = pickupLat,
                                            pickupLng = pickupLng,
                                            pickupAddress = pickupAddress,
                                            destinationLat = destinationLat,
                                            destinationLng = destinationLng,
                                            destinationAddress = destinationAddress,
                                            passengerProposedPrice = proposedPrice,
                                            distanceKm = distanceKm,
                                            status = "searching"
                                        )
                                        TarikiRepository.createRideRequest(req).onSuccess { saved ->
                                            driverOffers = emptyList()
                                            flowState = PassengerFlowState.WaitingForOffers(saved)
                                        }
                                    }
                                },
                                onBack = { flowState = PassengerFlowState.EnterLocations }
                            )
                        }
                        is PassengerFlowState.WaitingForOffers -> {
                            BottomWaitingCard(
                                priceProposed = proposedPrice,
                                offers = driverOffers,
                                onAccept = { offer ->
                                    coroutineScope.launch {
                                        val result = TarikiRepository.acceptDriverOffer(state.rideRequest.id ?: "", offer)
                                        result.onSuccess {
                                            activeOffer = offer
                                            flowState = PassengerFlowState.RideAccepted(state.rideRequest, offer)
                                        }
                                    }
                                },
                                onDecline = { offer ->
                                    driverOffers = driverOffers.filter { it.id != offer.id }
                                    coroutineScope.launch {
                                        TarikiRepository.rejectDriverOffer(offer.id ?: "")
                                    }
                                },
                                onCancel = {
                                    coroutineScope.launch {
                                        TarikiRepository.updateRideStatus(state.rideRequest.id ?: "", "cancelled")
                                        flowState = PassengerFlowState.Idle
                                    }
                                }
                            )
                        }
                        is PassengerFlowState.RideAccepted -> {
                            BottomAcceptedCard(
                                offer = state.acceptedOffer,
                                status = state.rideRequest.status,
                                onCancel = {
                                    coroutineScope.launch {
                                        TarikiRepository.updateRideStatus(state.rideRequest.id ?: "", "cancelled")
                                        flowState = PassengerFlowState.Idle
                                    }
                                }
                            )
                        }
                        is PassengerFlowState.ActiveRide -> {
                            BottomActiveCard(price = state.rideRequest.finalPrice ?: proposedPrice)
                        }
                        is PassengerFlowState.Completed -> {
                            BottomCompletedCard(
                                rating = ratingGiven,
                                onRatingChange = { ratingGiven = it },
                                onDone = {
                                    flowState = PassengerFlowState.Idle
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun passengerVibrate(context: Context) {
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
fun BottomIdleCard(onSearchClick: () -> Unit) {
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
                text = stringResource(R.string.where_to),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .clickable { onSearchClick() }
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "..." + stringResource(R.string.where_to),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun BottomLocationsCard(
    pickup: String,
    destination: String,
    onPickupChange: (String) -> Unit,
    onDestinationChange: (String) -> Unit,
    onSuggestionSelect: (String, Double, Double) -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var geocoderSuggestions by remember { mutableStateOf<List<Triple<String, Double, Double>>>(emptyList()) }
    val geocoder = remember { Geocoder(context) }
    val unknownStr = stringResource(R.string.unknown_place)

    LaunchedEffect(destination) {
        if (destination.length > 2) {
            val results = RouteUtils.getSearchSuggestions(destination)
            if (results.isNotEmpty()) {
                geocoderSuggestions = results
            } else {
                withContext(Dispatchers.IO) {
                    try {
                        val fallback = geocoder.getFromLocationName("$destination, Alger", 5)
                        if (!fallback.isNullOrEmpty()) {
                            val mapped = fallback.mapNotNull {
                                if (it.hasLatitude() && it.hasLongitude()) {
                                    val name = (it.featureName ?: it.locality ?: it.subAdminArea ?: it.countryName ?: unknownStr).toString()
                                    Triple(name, it.latitude, it.longitude)
                                } else null
                            }.distinctBy { it.first }
                            geocoderSuggestions = mapped
                        } else {
                            geocoderSuggestions = emptyList()
                        }
                    } catch (e: Exception) {
                        geocoderSuggestions = emptyList()
                    }
                }
            }
        } else {
            geocoderSuggestions = emptyList()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .imePadding(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.set_trip),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = pickup,
                onValueChange = onPickupChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                label = { Text(stringResource(R.string.pickup_location)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = destination,
                onValueChange = onDestinationChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                leadingIcon = { Icon(Icons.Default.PinDrop, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                label = { Text(stringResource(R.string.where_to)) },
                placeholder = { Text(stringResource(R.string.enter_destination)) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedLabelColor = MaterialTheme.colorScheme.primary,
                    unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )

            Spacer(Modifier.height(12.dp))

            if (destination.isNotBlank() && geocoderSuggestions.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .verticalScroll(rememberScrollState())
                ) {
                    geocoderSuggestions.take(8).forEach { (name, lat, lng) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSuggestionSelect(name, lat, lng)
                                    geocoderSuggestions = emptyList()
                                }
                                .padding(vertical = 12.dp, horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Visible
                            )
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    if (destination.isNotBlank() && geocoderSuggestions.isNotEmpty()) {
                        val firstSug = geocoderSuggestions.first()
                        onSuggestionSelect(firstSug.first, firstSug.second, firstSug.third)
                    }
                    onNext()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .height(56.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = stringResource(R.string.continue_btn), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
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
    val context = LocalContext.current
    val displayStr = if (selectionPrice == 0) "" else selectionPrice.toString()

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
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onSurface)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.propose_price),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(Modifier.height(4.dp))
            Text(
                text = "${String.format("%.1f", distance)} km",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(10.dp))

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

            Text(
                text = stringResource(R.string.negotiate_price) + ": $suggestedPrice " + stringResource(R.string.dzd),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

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
                                            passengerVibrate(context)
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

            Button(
                onClick = onSubmit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = stringResource(R.string.search_driver_btn), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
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
                Column {
                    Text(
                        text = stringResource(R.string.searching_drivers),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.price_received_msg, priceProposed.toString()),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }

            Spacer(Modifier.height(14.dp))

            if (offers.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.passenger_waiting_offers),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(offers) { offer ->
                        OfferRowItem(offer = offer, onAccept = { onAccept(offer) }, onDecline = { onDecline(offer) })
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text(text = stringResource(R.string.cancel), fontWeight = FontWeight.Bold)
            }
        }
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
    var carDetails by remember(offer.driverId) { mutableStateOf("...") }

    LaunchedEffect(offer.driverId) {
        if (offer.driverId != "sim_driver_ahmed" && offer.driverId != "sim_driver_kamal") {
            TarikiRepository.getUserById(offer.driverId).onSuccess { user ->
                if (user != null && !user.fullName.isNullOrBlank()) {
                    driverName = user.fullName
                }
            }
            TarikiRepository.getDriverProfile(offer.driverId).onSuccess { profile ->
                if (profile != null) {
                    carDetails = "${profile.carBrand} ${profile.carModel} • ${profile.carColor} • ⭐️ 5.0"
                }
            }
        } else {
            if (offer.driverId == "sim_driver_ahmed") {
                driverName = "Ahmed"
                carDetails = "Dacia Logan • ⭐️ 4.8"
            } else {
                driverName = "Kamal"
                carDetails = "Hyundai Atos • ⭐️ 4.9"
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = driverName,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = carDetails,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.eta_msg, (offer.etaMinutes ?: 3).toString()),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "${offer.offeredPrice} " + stringResource(R.string.dzd),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 4.dp)
            )
            Button(
                onClick = onAccept,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(text = stringResource(R.string.accept), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
            IconButton(
                onClick = onDecline,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Default.Close, contentDescription = "Decline", tint = MaterialTheme.colorScheme.error)
            }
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
    var carDetails by remember(driverId) { mutableStateOf("...") }
    var driverPhone by remember(driverId) { mutableStateOf("") }

    LaunchedEffect(driverId) {
        if (driverId.isNotEmpty() && driverId != "sim_driver_ahmed" && driverId != "sim_driver_kamal") {
            TarikiRepository.getUserById(driverId).onSuccess { user ->
                if (user != null) {
                    if (!user.fullName.isNullOrBlank()) {
                        driverName = user.fullName
                    }
                    driverPhone = user.phone
                }
            }
            TarikiRepository.getDriverProfile(driverId).onSuccess { profile ->
                if (profile != null) {
                    carDetails = "${profile.carBrand} ${profile.carModel} • ${profile.licensePlate}"
                }
            }
        } else {
            if (driverId == "sim_driver_ahmed") {
                driverName = "Ahmed"
                carDetails = "Dacia Logan • 14638 116 16"
                driverPhone = "+213555001122"
            } else if (driverId == "sim_driver_kamal") {
                driverName = "Kamal"
                carDetails = "Hyundai Atos • 28931 112 16"
                driverPhone = "+213666445566"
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
                text = if (status == "driver_arrived") stringResource(R.string.driver_arrived_msg) else stringResource(R.string.ride_accepted) + " 🎉",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (status == "driver_arrived") stringResource(R.string.driver_waiting) else stringResource(R.string.driver_arriving),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "🚗", fontSize = 22.sp)
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = driverName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = carDetails,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "${offer?.offeredPrice} " + stringResource(R.string.dzd),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        if (driverPhone.isNotEmpty()) {
                            try {
                                val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                                    data = android.net.Uri.parse("tel:$driverPhone")
                                }
                                context.startActivity(intent)
                            } catch (_: Exception) {}
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(8.dp))
                    Text(text = stringResource(R.string.call_driver), color = MaterialTheme.colorScheme.onPrimary)
                }

                OutlinedButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(text = stringResource(R.string.cancel))
                }
            }
        }
    }
}

@Composable
fun BottomActiveCard(price: Int) {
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
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = stringResource(R.string.amount_to_pay) + ":", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                Text(text = "$price " + stringResource(R.string.dzd), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            Spacer(Modifier.height(16.dp))

            Button(
                onClick = { /* SOS trigger */ },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
                Spacer(Modifier.width(8.dp))
                Text(text = "SOS", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onError)
            }
        }
    }
}

@Composable
fun BottomCompletedCard(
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
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rate_experience),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 1..5) {
                    val tint = if (i <= rating) TarikiColors.Warning else MaterialTheme.colorScheme.outline
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .size(36.dp)
                            .clickable { onRatingChange(i) }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Button(
                onClick = onDone,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = stringResource(R.string.finish), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}
