package com.example.presentation.driver

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.core.utils.HapticUtils
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.R
import com.example.core.config.SessionManager
import com.example.data.models.DriverOffer
import com.example.data.models.RideRequest
import com.example.data.repository.TarikiRepository
import com.example.presentation.components.TarikiMapView
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

// ───────────────────────────── نظام التصميم ─────────────────────────────

private data class Palette(
    val sheet: Color,
    val group: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color
)

private val DarkPalette = Palette(
    sheet = Color(0xFF1C1C1E),
    group = Color(0xFF262628),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111)
)

private val LightPalette = Palette(
    sheet = Color(0xFFFFFFFF),
    group = Color(0xFFF3F3F4),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF)
)

private val palette: Palette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkPalette else LightPalette

private val GroupShape = RoundedCornerShape(18.dp)
private val SheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
private val OnlineGreen = Color(0xFF34C759)

/** تأثير ضغط ناعم (تصغير بسيط مع ارتداد) بدون ripple */
private fun Modifier.pressScale(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "pressScale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = source,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

@Composable
private fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "btnScale"
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = source,
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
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
private fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 600f),
        label = "btn2Scale"
    )
    Button(
        onClick = onClick,
        interactionSource = source,
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = CircleShape,
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = palette.group, contentColor = palette.text)
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String? = null) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(palette.group)
            .padding(horizontal = 20.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.text, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, fontSize = 13.sp, color = palette.muted, textAlign = TextAlign.Center)
        }
    }
}

// ───────────────────────────── الشاشة ─────────────────────────────

sealed class DriverFlowState {
    object Offline : DriverFlowState()
    object Dashboard : DriverFlowState()
    data class NegotiationOffer(val rideRequest: RideRequest) : DriverFlowState()
    data class WaitingForPassenger(val rideRequest: RideRequest, val offer: DriverOffer) : DriverFlowState()
    data class OfferRejected(val rideRequest: RideRequest, val message: String = "قام الزبون برفض عرض السعر") : DriverFlowState()
    data class RideAccepted(val rideRequest: RideRequest) : DriverFlowState()
    data class DriveInProgress(val rideRequest: RideRequest) : DriverFlowState()
    data class DriveCompleted(val rideRequest: RideRequest) : DriverFlowState()
}

@Composable
fun DriverHomeScreen(
    phone: String,
    onLogout: () -> Unit,
    onNavigateToProfile: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // الحالة محفوظة في الـ ViewModel حتى لا تضيع عند الذهاب لصفحة الإعدادات والرجوع
    val vm: DriverHomeViewModel = viewModel()
    var flowState by vm.flowStateHolder
    var selectedTab by remember { mutableStateOf(0) } // 0 Home(map) · 1 Orders · 2 Earnings · 3 Settings

    var driverName by remember { mutableStateOf("") }
    var driverRating by remember { mutableStateOf("5.0") }
    var driverId by remember { mutableStateOf("") }
    var driverAvatar by remember { mutableStateOf("") }
    var isVerified by remember { mutableStateOf(false) }

    var totalEarnings by remember { mutableIntStateOf(0) }
    var activeHours by remember { mutableDoubleStateOf(0.0) }
    var totalDeliveries by remember { mutableIntStateOf(0) }
    var dailyEarnings by remember {
        mutableStateOf(
            listOf(
                "إثنين" to 0, "ثلاثاء" to 0, "أربعاء" to 0, "خميس" to 0,
                "جمعة" to 0, "سبت" to 0, "أحد" to 0
            )
        )
    }

    var availableRides by remember { mutableStateOf<List<RideRequest>>(emptyList()) }
    var activeOfferPrice by vm.activeOfferPriceHolder

    // ───────── الموقع ─────────
    val fusedClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    var driverLat by remember { mutableStateOf<Double?>(null) }
    var driverLng by remember { mutableStateOf<Double?>(null) }
    var hasLocationPermission by remember { mutableStateOf(false) }

    val fetchLocation = remember(fusedClient, flowState, driverId) {
        {
            try {
                val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
                val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
                if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
                    // 1. Immediate cache lookup for zero-delay map positioning
                    fusedClient.lastLocation.addOnSuccessListener { loc ->
                        if (loc != null) {
                            driverLat = loc.latitude
                            driverLng = loc.longitude
                            if (flowState !is DriverFlowState.Offline && driverId.isNotEmpty()) {
                                scope.launch {
                                    TarikiRepository.updateDriverLocationInDb(driverId, loc.latitude, loc.longitude)
                                }
                            }
                        }
                    }
                    // 2. High accuracy fresh position update
                    fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                        .addOnSuccessListener { loc ->
                            if (loc != null) {
                                driverLat = loc.latitude
                                driverLng = loc.longitude
                                if (flowState !is DriverFlowState.Offline && driverId.isNotEmpty()) {
                                    scope.launch {
                                        TarikiRepository.updateDriverLocationInDb(driverId, loc.latitude, loc.longitude)
                                    }
                                }
                            }
                        }
                }
            } catch (_: SecurityException) {
            }
        }
    }
    val latestFetchLocation by rememberUpdatedState(fetchLocation)

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasLocationPermission = (perms[Manifest.permission.ACCESS_FINE_LOCATION] ?: false) ||
                (perms[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false)
        if (hasLocationPermission) latestFetchLocation()
    }

    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        hasLocationPermission = fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
        if (hasLocationPermission) latestFetchLocation()
        else permissionLauncher.launch(
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        )
    }

    // تحديث موقع السائق كل 10 ثوانٍ وهو متصل
    LaunchedEffect(hasLocationPermission, flowState is DriverFlowState.Offline) {
        while (hasLocationPermission && flowState !is DriverFlowState.Offline) {
            latestFetchLocation()
            delay(10_000)
        }
    }

    var activeOffer by vm.activeOfferHolder
    var acknowledgedCompletedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var acknowledgedRejectedOfferIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isCompletingDelivery by remember { mutableStateOf(false) }

    /**
     * رسالة الرفض: تُنشأ من مكان واحد فقط (المراقبة الحية لحظة حدوث الرفض)،
     * وتُسجَّل كـ "مُشاهَدة" فوراً حتى لا تظهر مرة ثانية أبداً.
     */
    val showOfferRejection: suspend (DriverFlowState.WaitingForPassenger, String) -> Unit = { waiting, message ->
        val offerId = waiting.offer.id
        if (offerId !in vm.selfCancelledOfferIds && flowState is DriverFlowState.WaitingForPassenger) {
            if (offerId in acknowledgedRejectedOfferIds) {
                flowState = DriverFlowState.Dashboard
            } else {
                acknowledgedRejectedOfferIds = acknowledgedRejectedOfferIds + offerId
                SessionManager.markOfferRejectedAcknowledged(offerId)
                activeOffer = waiting.offer
                flowState = DriverFlowState.OfferRejected(waiting.rideRequest, message)
            }
        }
    }

    /**
     * استعادة الحالة من الخادم (عند فتح التطبيق من جديد أو عند الاتصال بدون حالة محفوظة).
     * لا تُظهر رسالة رفض أبداً، ولا تغيّر الحالة إلا إذا كان السائق على الشاشة الرئيسية.
     */
    val checkAndRestoreDriverState: suspend () -> Unit = remember(driverId) {
        {
            if (driverId.isNotEmpty()) {
                val activeReq = TarikiRepository.getActiveRideRequestForDriver(driverId)
                if (activeReq != null) {
                    when (activeReq.status) {
                        "accepted", "driver_arrived" -> {
                            val offer = TarikiRepository.getAcceptedOfferForRide(activeReq.id)
                            if (flowState is DriverFlowState.Dashboard) {
                                activeOffer = offer
                                flowState = DriverFlowState.RideAccepted(activeReq)
                            }
                        }
                        "picked_up", "in_progress" -> {
                            if (flowState is DriverFlowState.Dashboard) {
                                flowState = DriverFlowState.DriveInProgress(activeReq)
                            }
                        }
                        else -> {}
                    }
                } else {
                    val latestOffer = TarikiRepository.getLatestOfferForDriver(driverId)
                    if (latestOffer != null &&
                        latestOffer.status == "pending" &&
                        latestOffer.id !in vm.selfCancelledOfferIds &&
                        !TarikiRepository.isOfferRejected(latestOffer.id)
                    ) {
                        val req = TarikiRepository.observeRideRequest(latestOffer.rideRequestId).firstOrNull()
                        if (req != null && req.status == "searching" && flowState is DriverFlowState.Dashboard) {
                            activeOffer = latestOffer
                            flowState = DriverFlowState.WaitingForPassenger(req, latestOffer)
                        }
                    }
                }
            }
        }
    }

    // ───────── بيانات السائق ─────────
    val defaultDriverName = stringResource(R.string.driver_default)
    LaunchedEffect(Unit) {
        val completedSet = SessionManager.getCompletedDeliveryIds()
        acknowledgedCompletedIds = completedSet
        val rejectedSet = SessionManager.getAcknowledgedRejectedOfferIds()
        acknowledgedRejectedOfferIds = rejectedSet

        val details = SessionManager.getUserDetails()
        driverId = details["id"] ?: "sim_driver"
        driverName = details["name"] ?: defaultDriverName
        driverAvatar = details["avatar"] ?: ""

        if (driverId.isNotEmpty()) {
            scope.launch {
                TarikiRepository.getUserFlow(driverId).collect { user ->
                    if (user != null) {
                        driverName = user.fullName ?: defaultDriverName
                        driverAvatar = user.profilePhotoUrl ?: ""
                        driverRating = (user.rating ?: 5.0).toString()
                    }
                }
            }
            scope.launch {
                TarikiRepository.getDriverWeeklyStats(driverId).onSuccess { stats ->
                    totalEarnings = stats.totalEarnings
                    totalDeliveries = stats.totalDeliveries
                    activeHours = stats.activeHours
                    dailyEarnings = stats.dailyEarnings
                }
            }
            scope.launch {
                TarikiRepository.getDriverProfileFlow(driverId).collect { profile ->
                    if (profile != null) isVerified = profile.verificationStatus == "approved"
                }
            }
        }
    }

    // رسالة الرفض لحظية: إن عاد السائق للشاشة وهي ما زالت معروضة نُغلقها
    LaunchedEffect(Unit) {
        if (flowState is DriverFlowState.OfferRejected) {
            activeOffer = null
            flowState = DriverFlowState.Dashboard
        }
    }

    // استعادة من الخادم مرة واحدة فقط عند بداية الجلسة (بعدها الحالة محفوظة في الـ ViewModel)
    LaunchedEffect(driverId) {
        if (driverId.isNotEmpty() && !vm.initialRestoreDone) {
            vm.initialRestoreDone = true
            checkAndRestoreDriverState()
        }
    }

    LaunchedEffect(flowState) {
        when (val state = flowState) {
            is DriverFlowState.WaitingForPassenger -> {
                val reqId = state.rideRequest.id
                val offerId = state.offer.id
                while (flowState is DriverFlowState.WaitingForPassenger) {
                    delay(2000)
                    if (offerId in vm.selfCancelledOfferIds) break
                    val updatedReq = TarikiRepository.observeRideRequest(reqId).firstOrNull()
                    if (updatedReq != null) {
                        if (updatedReq.status == "accepted" && updatedReq.acceptedDriverId == driverId) {
                            activeOffer = state.offer
                            flowState = DriverFlowState.RideAccepted(updatedReq)
                            break
                        } else if (updatedReq.status == "accepted" && updatedReq.acceptedDriverId != driverId) {
                            showOfferRejection(state, "قام الزبون بتكليف مندوب آخر بتوصيل الطلب")
                            break
                        } else if (updatedReq.status == "cancelled") {
                            showOfferRejection(state, "تم إلغاء الطلب من قبل الزبون")
                            break
                        }
                    }
                    if (TarikiRepository.isOfferRejected(offerId)) {
                        showOfferRejection(state, "تم رفض عرضك من قبل الزبون")
                        break
                    }
                }
            }
            is DriverFlowState.RideAccepted -> {
                val reqId = state.rideRequest.id
                TarikiRepository.observeRideRequest(reqId).collectLatest { updated ->
                    if (updated != null) {
                        if (updated.status == "picked_up" || updated.status == "in_progress") {
                            flowState = DriverFlowState.DriveInProgress(updated)
                        } else if (updated.status == "completed") {
                            flowState = if (updated.id !in acknowledgedCompletedIds) {
                                DriverFlowState.DriveCompleted(updated)
                            } else {
                                DriverFlowState.Dashboard
                            }
                        } else if (updated.status == "cancelled") {
                            flowState = DriverFlowState.Dashboard
                        }
                    }
                }
            }
            is DriverFlowState.DriveInProgress -> {
                val reqId = state.rideRequest.id
                TarikiRepository.observeRideRequest(reqId).collectLatest { updated ->
                    if (updated != null) {
                        if (updated.status == "completed") {
                            flowState = if (updated.id !in acknowledgedCompletedIds) {
                                DriverFlowState.DriveCompleted(updated)
                            } else {
                                DriverFlowState.Dashboard
                            }
                        } else if (updated.status == "cancelled") {
                            flowState = DriverFlowState.Dashboard
                        }
                    }
                }
            }
            else -> {}
        }
    }

    // جلب الطلبات القريبة
    LaunchedEffect(flowState, isVerified) {
        while (flowState is DriverFlowState.Dashboard) {
            TarikiRepository.getAvailableRideRequests(
                driverLat = driverLat,
                driverLng = driverLng,
                radiusKm = 5.0
            ).onSuccess { availableRides = it }
            delay(5000)
        }
    }

    val onToggleOnline: (Boolean) -> Unit = { checked ->
        scope.launch {
            TarikiRepository.setDriverOnline(driverId, checked).onSuccess {
                if (checked) {
                    // العودة للاتصال: نُكمل من الحالة التي كان عليها السائق (عرض معلّق / طلب جارٍ)
                    val resume = vm.pausedState
                    vm.pausedState = null
                    flowState = resume ?: DriverFlowState.Dashboard
                    if (resume == null) checkAndRestoreDriverState()
                } else {
                    // قطع الاتصال: نحتفظ بالعرض المعلّق/الطلب الجاري بدل مسحه
                    val current = flowState
                    vm.pausedState = current.takeIf {
                        it is DriverFlowState.WaitingForPassenger ||
                                it is DriverFlowState.RideAccepted ||
                                it is DriverFlowState.DriveInProgress ||
                                it is DriverFlowState.DriveCompleted
                    }
                    flowState = DriverFlowState.Offline
                }
            }
        }
    }
    val shownName = driverName.ifEmpty { stringResource(R.string.driver) }
    val isOnline = flowState !is DriverFlowState.Offline

    // آخر تبويب (طلبات/أرباح) لنحافظ على محتواه أثناء حركة الاختفاء
    val lastOverlayTab = remember { intArrayOf(1) }
    if (selectedTab != 0) lastOverlayTab[0] = selectedTab

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            DriverBottomNavigationBar(
                selectedTab = selectedTab,
                onTabSelected = { idx ->
                    if (idx == 3) onNavigateToProfile() else selectedTab = idx
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // ───────────── الخريطة: تبقى دائماً في الخلفية (بدون إعادة تحميل) ─────────────
            val activeRideReq = when (val state = flowState) {
                is DriverFlowState.NegotiationOffer -> state.rideRequest
                is DriverFlowState.WaitingForPassenger -> state.rideRequest
                is DriverFlowState.RideAccepted -> state.rideRequest
                is DriverFlowState.DriveInProgress -> state.rideRequest
                else -> null
            }

            TarikiMapView(
                modifier = Modifier.fillMaxSize(),
                pickupLat = activeRideReq?.pickupLat ?: driverLat,
                pickupLng = activeRideReq?.pickupLng ?: driverLng,
                destLat = activeRideReq?.destinationLat,
                destLng = activeRideReq?.destinationLng,
                pickupAddress = activeRideReq?.pickupAddress,
                destinationAddress = activeRideReq?.destinationAddress,
                driverLat = driverLat,
                driverLng = driverLng,
                driverAvatar = driverAvatar,
                hasLocationPermission = hasLocationPermission
            )

            AnimatedVisibility(
                visible = selectedTab == 0,
                modifier = Modifier.align(Alignment.TopCenter),
                enter = fadeIn(tween(250)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { -it / 2 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it / 2 }
            ) {
                DriverHeader(
                    name = shownName,
                    avatar = driverAvatar,
                    rating = driverRating,
                    verified = isVerified,
                    online = isOnline,
                    onToggle = onToggleOnline,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                )
            }

            AnimatedVisibility(
                visible = selectedTab == 0,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(250)) + slideInVertically(tween(340, easing = FastOutSlowInEasing)) { it / 3 },
                exit = fadeOut(tween(160)) + slideOutVertically(tween(240, easing = FastOutSlowInEasing)) { it / 3 }
            ) {
                Surface(
                    shape = SheetShape,
                    color = palette.sheet,
                    shadowElevation = 12.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 10.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier
                                .width(38.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(palette.divider)
                        )
                        Spacer(Modifier.height(16.dp))

                        AnimatedContent(
                            targetState = flowState,
                            modifier = Modifier.fillMaxWidth(),
                            contentKey = { it::class },
                            transitionSpec = {
                                (fadeIn(tween(240, delayMillis = 70)) +
                                        slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 14 }) togetherWith
                                        fadeOut(tween(120)) using SizeTransform(clip = false)
                            },
                            label = "sheetPanel"
                        ) { state ->
                            when (state) {
                                is DriverFlowState.Offline -> OfflinePanelContent()

                                is DriverFlowState.NegotiationOffer -> OfferPanelContent(
                                    ride = state.rideRequest,
                                    price = activeOfferPrice,
                                    onPriceChange = { activeOfferPrice = it.coerceAtLeast(0) },
                                    onCancel = { flowState = DriverFlowState.Dashboard },
                                    onSend = {
                                        scope.launch {
                                            val newOffer = DriverOffer(
                                                rideRequestId = state.rideRequest.id,
                                                driverId = driverId,
                                                offeredPrice = activeOfferPrice,
                                                driverLat = driverLat,
                                                driverLng = driverLng,
                                                status = "pending"
                                            )
                                            TarikiRepository.createDriverOffer(newOffer).onSuccess { savedOffer ->
                                                activeOffer = savedOffer
                                                flowState = DriverFlowState.WaitingForPassenger(state.rideRequest, savedOffer)
                                            }
                                        }
                                    }
                                )

                                is DriverFlowState.WaitingForPassenger -> WaitingForPassengerPanelContent(
                                    ride = state.rideRequest,
                                    offer = state.offer,
                                    onCancel = {
                                        vm.withdrawOffer(state.offer.id)
                                        activeOffer = null
                                        flowState = DriverFlowState.Dashboard
                                    }
                                )

                                is DriverFlowState.OfferRejected -> OfferRejectedPanelContent(
                                    message = state.message,
                                    onDismiss = {
                                        activeOffer = null
                                        flowState = DriverFlowState.Dashboard
                                    }
                                )

                                is DriverFlowState.RideAccepted -> DriverRideAcceptedPanelContent(
                                    ride = state.rideRequest,
                                    offer = activeOffer,
                                    onArrived = {
                                        scope.launch {
                                            TarikiRepository.updateRideStatus(state.rideRequest.id, "driver_arrived")
                                            flowState = DriverFlowState.RideAccepted(state.rideRequest.copy(status = "driver_arrived"))
                                        }
                                    },
                                    onPickedUp = {
                                        scope.launch {
                                            TarikiRepository.updateRideStatus(state.rideRequest.id, "picked_up")
                                            flowState = DriverFlowState.DriveInProgress(state.rideRequest.copy(status = "picked_up"))
                                        }
                                    },
                                    onCancel = {
                                        scope.launch {
                                            TarikiRepository.updateRideStatus(state.rideRequest.id, "cancelled")
                                            flowState = DriverFlowState.Dashboard
                                        }
                                    }
                                )

                                is DriverFlowState.DriveInProgress -> DriveInProgressPanelContent(
                                    ride = state.rideRequest,
                                    isCompleting = isCompletingDelivery,
                                    onComplete = {
                                        if (!isCompletingDelivery && state.rideRequest.id !in acknowledgedCompletedIds) {
                                            isCompletingDelivery = true
                                            scope.launch {
                                                try {
                                                    TarikiRepository.completeDelivery(state.rideRequest.id)
                                                    val completedPrice = state.rideRequest.finalPrice ?: state.rideRequest.passengerProposedPrice
                                                    flowState = DriverFlowState.DriveCompleted(
                                                        state.rideRequest.copy(status = "completed", finalPrice = completedPrice)
                                                    )
                                                } finally {
                                                    isCompletingDelivery = false
                                                }
                                            }
                                        }
                                    }
                                )

                                is DriverFlowState.DriveCompleted -> {
                                    LaunchedEffect(state.rideRequest.id) {
                                        if (state.rideRequest.id in acknowledgedCompletedIds || SessionManager.isDeliveryCompleted(state.rideRequest.id)) {
                                            flowState = DriverFlowState.Dashboard
                                        }
                                    }
                                    DriveCompletedPanelContent(
                                        ride = state.rideRequest,
                                        onDone = {
                                            val reqId = state.rideRequest.id
                                            acknowledgedCompletedIds = acknowledgedCompletedIds + reqId
                                            scope.launch {
                                                SessionManager.markDeliveryCompleted(reqId)
                                            }
                                            flowState = DriverFlowState.Dashboard
                                        }
                                    )
                                }

                                else -> Column(Modifier.fillMaxWidth()) {
                                    StatsGroup(totalEarnings, activeHours, totalDeliveries)
                                    Spacer(Modifier.height(18.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "طلبات قريبة منك",
                                            color = palette.text,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Box(
                                            Modifier
                                                .clip(CircleShape)
                                                .background(palette.group)
                                                .padding(horizontal = 10.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                "${availableRides.size}",
                                                color = palette.muted,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))

                                    if (availableRides.isEmpty()) {
                                        EmptyState("لا توجد طلبات حالياً", "نبحث عن طلبات قريبة منك")
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .heightIn(max = 230.dp)
                                                .verticalScroll(rememberScrollState()),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            availableRides.forEach { ride ->
                                                AvailableDeliveryOrderItem(
                                                    ride = ride,
                                                    onSelect = {
                                                        activeOfferPrice = ride.passengerProposedPrice
                                                        flowState = DriverFlowState.NegotiationOffer(ride)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ───────────── صفحات الطلبات والأرباح: فوق الخريطة بانتقال ناعم ─────────────
            AnimatedVisibility(
                visible = selectedTab != 0,
                enter = fadeIn(tween(240)) + slideInVertically(tween(320, easing = FastOutSlowInEasing)) { it / 24 },
                exit = fadeOut(tween(160))
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                ) {
                    AnimatedContent(
                        targetState = lastOverlayTab[0],
                        transitionSpec = {
                            (fadeIn(tween(240, delayMillis = 60)) +
                                    slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                                    fadeOut(tween(120))
                        },
                        label = "tabContent"
                    ) { tab ->
                        when (tab) {
                            // ───────────── الطلبات ─────────────
                            1 -> Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .statusBarsPadding()
                                    .padding(horizontal = 16.dp)
                            ) {
                                Spacer(Modifier.height(12.dp))
                                DriverHeader(shownName, driverAvatar, driverRating, isVerified, isOnline, onToggleOnline)
                                Spacer(Modifier.height(22.dp))
                                Text(
                                    "طلبات التوصيل المتاحة",
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Spacer(Modifier.height(12.dp))
                                if (!isOnline) {
                                    DriverOfflineCard()
                                } else if (availableRides.isEmpty()) {
                                    EmptyState("لا توجد طلبات توصيل بالقرب منك حالياً")
                                } else {
                                    Column(
                                        modifier = Modifier.verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        availableRides.forEach { ride ->
                                            AvailableDeliveryOrderItem(
                                                ride = ride,
                                                onSelect = {
                                                    activeOfferPrice = ride.passengerProposedPrice
                                                    flowState = DriverFlowState.NegotiationOffer(ride)
                                                    selectedTab = 0
                                                }
                                            )
                                        }
                                        Spacer(Modifier.height(16.dp))
                                    }
                                }
                            }

                            // ───────────── الأرباح ─────────────
                            else -> EarningsTab(
                                totalEarnings = totalEarnings,
                                activeHours = activeHours,
                                totalDeliveries = totalDeliveries,
                                dailyEarnings = dailyEarnings,
                                header = {
                                    DriverHeader(shownName, driverAvatar, driverRating, isVerified, isOnline, onToggleOnline)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════
//  المكوّنات
// ═════════════════════════════════════════════════════════════════

@Composable
private fun DriverHeader(
    name: String,
    avatar: String,
    rating: String,
    verified: Boolean,
    online: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val dotColor by animateColorAsState(
        targetValue = if (online) OnlineGreen else palette.muted,
        animationSpec = tween(300),
        label = "statusDot"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = palette.sheet,
        shadowElevation = 6.dp
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(44.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(palette.group),
                    contentAlignment = Alignment.Center
                ) {
                    if (avatar.isNotBlank()) {
                        AsyncImage(
                            model = avatar,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = name.take(1).uppercase(),
                            color = palette.text,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 16.sp
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(13.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                        .border(2.dp, palette.sheet, CircleShape)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = name,
                        color = palette.text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (verified) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = "موثّق",
                            tint = palette.text,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        tint = palette.muted,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "$rating · ${if (online) "متصل" else "غير متصل"}",
                        color = palette.muted,
                        fontSize = 12.sp
                    )
                }
            }
            Switch(
                checked = online,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = palette.onAction,
                    checkedTrackColor = palette.action,
                    uncheckedThumbColor = palette.muted,
                    uncheckedTrackColor = palette.group,
                    uncheckedBorderColor = palette.divider
                )
            )
        }
    }
}

@Composable
private fun WaitingForPassengerPanelContent(
    ride: RideRequest,
    offer: DriverOffer,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("في انتظار موافقة الزبون", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("عرضك الحالي: ${offer.offeredPrice} DA", color = palette.muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))

        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape),
            color = palette.text,
            trackColor = palette.group
        )
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(palette.group)
                .padding(14.dp)
        ) {
            RouteLines(ride.pickupAddress, ride.destinationAddress)
        }

        Spacer(Modifier.height(16.dp))

        SecondaryButton(
            text = "إلغاء العرض",
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun OfferRejectedPanelContent(
    message: String,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(palette.group),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Cancel,
                contentDescription = null,
                tint = palette.muted,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "تم رفض الطلب",
            color = palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            message,
            color = palette.muted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        PrimaryButton(
            text = "العودة للطلبات",
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DriverRideAcceptedPanelContent(
    ride: RideRequest,
    offer: DriverOffer?,
    onArrived: () -> Unit,
    onPickedUp: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var passengerPhone by remember(ride.passengerId) { mutableStateOf("") }
    LaunchedEffect(ride.passengerId) {
        TarikiRepository.getUserById(ride.passengerId).onSuccess { u ->
            if (u != null) passengerPhone = u.phone
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text(
            if (ride.status == "driver_arrived") "وصلت لموقع الاستلام" else "تم قبول عرضك!",
            color = palette.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "السعر المتفق عليه: ${ride.finalPrice ?: offer?.offeredPrice ?: ride.passengerProposedPrice} DA",
            color = palette.muted,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(palette.group)
                .padding(14.dp)
        ) {
            RouteLines(ride.pickupAddress, ride.destinationAddress)
        }

        Spacer(Modifier.height(16.dp))

        if (ride.status == "driver_arrived") {
            PrimaryButton(
                text = "تم استلام الطرد - بدء التوصيل",
                onClick = onPickedUp,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            PrimaryButton(
                text = "وصلت إلى موقع الاستلام",
                onClick = onArrived,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (passengerPhone.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            SecondaryButton(
                text = "الاتصال بالزبون",
                onClick = {
                    try {
                        val intent = android.content.Intent(android.content.Intent.ACTION_DIAL).apply {
                            data = android.net.Uri.parse("tel:$passengerPhone")
                        }
                        context.startActivity(intent)
                    } catch (_: Exception) {}
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(Modifier.height(8.dp))
        SecondaryButton(
            text = "إلغاء الطلب",
            onClick = onCancel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DriveInProgressPanelContent(
    ride: RideRequest,
    isCompleting: Boolean = false,
    onComplete: () -> Unit
) {
    Column(Modifier.fillMaxWidth()) {
        Text("الطرد في الطريق إلى الوجهة", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("المبلغ المطلوب تحصيله: ${ride.finalPrice ?: ride.passengerProposedPrice} DA", color = palette.muted, fontSize = 13.sp)
        Spacer(Modifier.height(14.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(palette.group)
                .padding(14.dp)
        ) {
            RouteLines(ride.pickupAddress, ride.destinationAddress)
        }

        Spacer(Modifier.height(16.dp))

        PrimaryButton(
            text = if (isCompleting) "جاري إنهاء التوصيل..." else "إنهاء التوصيل وتسليم الطرد",
            onClick = onComplete,
            enabled = !isCompleting,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DriveCompletedPanelContent(
    ride: RideRequest,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = palette.action,
            modifier = Modifier.size(52.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text("تمت التوصيلة بنجاح 🎉", color = palette.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("أرباح هذه التوصيلة: ${ride.finalPrice ?: ride.passengerProposedPrice} DA", color = palette.muted, fontSize = 14.sp)
        Spacer(Modifier.height(20.dp))

        PrimaryButton(
            text = "العودة إلى الرئيسية",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun StatsGroup(earnings: Int, hours: Double, deliveries: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(palette.group)
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Stat("الأرباح", "$earnings DA", Modifier.weight(1.3f))
        Box(Modifier.width(1.dp).height(26.dp).background(palette.divider))
        Stat("ساعات", if (hours % 1.0 == 0.0) "${hours.toInt()}" else "$hours", Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(26.dp).background(palette.divider))
        Stat("توصيلات", "$deliveries", Modifier.weight(1f))
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = palette.text, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = palette.muted)
    }
}

@Composable
private fun OfflinePanelContent() {
    EmptyState("أنت غير متصل الآن", "فعّل المفتاح في الأعلى لبدء استقبال الطلبات")
}

@Composable
private fun OfferPanelContent(
    ride: RideRequest,
    price: Int,
    onPriceChange: (Int) -> Unit,
    onCancel: () -> Unit,
    onSend: () -> Unit
) {
    // أول رقم يكتبه السائق يستبدل السعر المقترح، بعدها تُضاف الأرقام تباعاً
    var fresh by remember(ride.id) { mutableStateOf(true) }

    val onKey: (String) -> Unit = { key ->
        val base = if (fresh || price == 0) "" else price.toString()
        fresh = false
        val next = base + key
        if (next.length <= MAX_PRICE_DIGITS) {
            onPriceChange(next.trimStart('0').toIntOrNull() ?: 0)
        }
    }
    val onBackspace: () -> Unit = {
        fresh = false
        onPriceChange(price.toString().dropLast(1).toIntOrNull() ?: 0)
    }
    val onClear: () -> Unit = {
        fresh = false
        onPriceChange(0)
    }

    Column(Modifier.fillMaxWidth()) {
        Text("تقديم عرض سعر", color = palette.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))

        Box(
            Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(palette.group)
                .padding(14.dp)
        ) {
            RouteLines(ride.pickupAddress, ride.destinationAddress)
        }
        Spacer(Modifier.height(12.dp))

        // ── السعر ──
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "$price DA",
                color = palette.text,
                fontSize = 38.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                if (fresh) "سعر الزبون ${ride.passengerProposedPrice} DA • اكتب سعرك" else "سعر الزبون ${ride.passengerProposedPrice} DA",
                color = palette.muted,
                fontSize = 12.sp
            )
        }
        Spacer(Modifier.height(10.dp))

        PriceKeypad(onDigit = onKey, onBackspace = onBackspace, onClear = onClear)

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("رجوع", onCancel, Modifier.weight(1f))
            PrimaryButton("إرسال العرض", onSend, Modifier.weight(2f), enabled = price > 0)
        }
    }
}

private const val MAX_PRICE_DIGITS = 5

/** لوحة أرقام صغيرة لكتابة السعر. الترتيب ثابت 1 2 3 من اليسار حتى في الواجهة العربية. */
@Composable
private fun PriceKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("00", "0", "⌫")
    )
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    row.forEach { key ->
                        PriceKey(
                            label = key,
                            modifier = Modifier.weight(1f),
                            onPress = { if (key == "⌫") onBackspace() else onDigit(key) },
                            onLongPress = if (key == "⌫") onClear else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PriceKey(
    label: String,
    modifier: Modifier = Modifier,
    onPress: () -> Unit,
    onLongPress: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val currentOnPress by rememberUpdatedState(onPress)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 700f),
        label = "priceKeyScale"
    )

    Box(
        modifier = modifier
            .height(42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) palette.divider else palette.group)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        HapticUtils.keyPress(context)
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { currentOnPress() },
                    onLongPress = { currentOnLongPress?.invoke() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (label == "⌫") {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "حذف",
                tint = palette.text,
                modifier = Modifier.size(20.dp)
            )
        } else {
            Text(label, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        }
    }
}

@Composable
private fun RouteLines(from: String, to: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(palette.text))
            Box(Modifier.width(1.dp).height(20.dp).background(palette.muted))
            Box(Modifier.size(8.dp).background(palette.text))
        }
        Spacer(Modifier.width(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                from,
                color = palette.text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(to, color = palette.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun AvailableDeliveryOrderItem(
    ride: RideRequest,
    onSelect: () -> Unit,
    containerColor: Color = palette.group
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(onClick = onSelect)
            .clip(GroupShape)
            .background(containerColor)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f)) {
            RouteLines(ride.pickupAddress, ride.destinationAddress)
        }
        Spacer(Modifier.width(10.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                "${ride.passengerProposedPrice} DA",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = palette.text
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(palette.action)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text("قدّم عرضك", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = palette.onAction)
            }
        }
    }
}

@Composable
fun DriverOfflineCard() {
    EmptyState("أنت غير متصل الآن", "شغّل المفتاح في الأعلى لبدء استقبال طلبات التوصيل وتتبع أرباحك")
}

// ───────────────────────────── تبويب الأرباح ─────────────────────────────
@Composable
private fun EarningsTab(
    totalEarnings: Int,
    activeHours: Double,
    totalDeliveries: Int,
    dailyEarnings: List<Pair<String, Int>>,
    header: @Composable () -> Unit
) {
    val animatedEarnings by animateIntAsState(
        targetValue = totalEarnings,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "earningsCount"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        header()
        Spacer(Modifier.height(28.dp))

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("أرباحي", color = palette.muted, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            Text(
                "$animatedEarnings.00 DA",
                fontSize = 40.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text("إجمالي الأرباح", fontSize = 12.sp, color = palette.muted)
        }

        Spacer(Modifier.height(22.dp))
        PrimaryButton(
            text = "سحب الأرباح",
            onClick = { /* TODO: ربط عملية السحب */ },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        // صفوف مجمّعة مثل صفحة التفاصيل
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(GroupShape)
                .background(palette.group)
        ) {
            DetailRow("وقت النشاط", if (activeHours % 1.0 == 0.0) "${activeHours.toInt()} ساعة" else "$activeHours ساعة")
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.divider))
            DetailRow("إجمالي التوصيلات", "$totalDeliveries")
        }

        Spacer(Modifier.height(16.dp))
        WeeklyChart(days = dailyEarnings)
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 14.sp, color = palette.text)
        Text(value, fontSize = 14.sp, color = palette.muted)
    }
}

@Composable
private fun WeeklyChart(days: List<Pair<String, Int>>) {
    val best = days.maxOfOrNull { it.second } ?: 0

    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(GroupShape)
            .background(palette.group)
            .padding(16.dp)
    ) {
        Text("متوسط الأرباح الأسبوعية", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
        Spacer(Modifier.height(18.dp))
        if (best == 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "لا توجد أرباح مسجلة هذا الأسبوع بعد",
                    fontSize = 13.sp,
                    color = palette.muted
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { index, (day, value) ->
                    val highlighted = value == best && best > 0
                    val barRatio = if (best > 0) (value.toFloat() / best.toFloat()) else 0f
                    val targetBarDp = (barRatio * 130f).dp
                    val barHeight by animateDpAsState(
                        targetValue = if (started) targetBarDp else 0.dp,
                        animationSpec = tween(600, delayMillis = index * 60, easing = FastOutSlowInEasing),
                        label = "bar$index"
                    )
                    val barColor by animateColorAsState(
                        targetValue = if (highlighted) palette.text else palette.divider,
                        animationSpec = tween(300),
                        label = "barColor$index"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (highlighted) {
                            Text("$value DA", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = palette.text)
                            Spacer(Modifier.height(4.dp))
                        }
                        Box(
                            Modifier
                                .width(20.dp)
                                .height(if (barHeight < 4.dp && value > 0) 4.dp else barHeight)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(day, fontSize = 10.sp, color = palette.muted, maxLines = 1)
                    }
                }
            }
        }
    }
}

// ───────────────────────────── شريط التنقل السفلي (أيقونات فقط) ─────────────────────────────
@Composable
fun DriverBottomNavigationBar(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    Surface(modifier = Modifier.fillMaxWidth(), color = palette.sheet) {
        Column {
            Box(Modifier.fillMaxWidth().height(1.dp).background(palette.divider))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val items = listOf(
                    Icons.Default.Home to "الرئيسية",
                    Icons.Default.ShoppingBag to "الطلبات",
                    Icons.Default.AttachMoney to "الأرباح",
                    Icons.Default.Settings to "الإعدادات"
                )
                items.forEachIndexed { index, (icon, label) ->
                    val selected = selectedTab == index

                    val pillColor by animateColorAsState(
                        targetValue = if (selected) palette.group else Color.Transparent,
                        animationSpec = tween(250),
                        label = "navPill"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (selected) palette.text else palette.muted,
                        animationSpec = tween(250),
                        label = "navIcon"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.12f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 400f),
                        label = "navScale"
                    )

                    Box(
                        modifier = Modifier
                            .pressScale { onTabSelected(index) }
                            .size(width = 64.dp, height = 42.dp)
                            .clip(CircleShape)
                            .background(pillColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = iconColor,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    }
                }
            }
        }
    }
}