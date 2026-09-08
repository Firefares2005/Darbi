package com.example.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.models.RideRequest
import com.example.data.repository.TarikiRepository
import com.example.ui.theme.TarikiColors
import com.example.core.config.SessionManager

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideHistoryScreen(
    onBack: () -> Unit
) {
    var rideHistory by remember { mutableStateOf<List<RideRequest>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var userId by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        val details = SessionManager.getUserDetails()
        userId = details["id"] ?: ""
    }

    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            TarikiRepository.getRideHistoryFlow(userId).collect { history ->
                rideHistory = history
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { 
                    Text(
                        text = stringResource(R.string.ride_history_title), 
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    ) 
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack, 
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = MaterialTheme.colorScheme.primary)
            } else if (rideHistory.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(stringResource(R.string.no_rides), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(rideHistory) { ride ->
                        HistoryRideCard(ride = ride, currentUserId = userId)
                    }
                }
            }
        }
    }
}

@Composable
fun HistoryRideCard(ride: RideRequest, currentUserId: String) {
    val isDriver = ride.acceptedDriverId == currentUserId

    val (statusText, statusBg, statusFg) = when (ride.status) {
        "completed"                  -> Triple(stringResource(R.string.completed),  Color(0xFFE8F5E9), Color(0xFF2E7D32))
        "cancelled"                  -> Triple(stringResource(R.string.cancelled),   Color(0xFFFFEBEE), Color(0xFFC62828))
        "in_progress"                -> Triple(stringResource(R.string.in_progress),   Color(0xFFFFF3E0), Color(0xFFE65100))
        "accepted", "driver_arrived" -> Triple(stringResource(R.string.accepted),  Color(0xFFE0F2F1), Color(0xFF00695C))
        else                         -> Triple(stringResource(R.string.waiting),  Color(0xFFECEFF1), Color(0xFF37474F))
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDriver) Color(0xFFE8F5E9) else Color(0xFFE3F2FD)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isDriver) Icons.Default.DirectionsCar else Icons.Default.Person,
                            contentDescription = null,
                            tint = if (isDriver) Color(0xFF2E7D32) else Color(0xFF1565C0),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isDriver) stringResource(R.string.driver_label) else stringResource(R.string.passenger_label),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDriver) Color(0xFF2E7D32) else Color(0xFF1565C0)
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(8.dp), color = statusBg) {
                    Text(
                        text = statusText,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.Top) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Box(Modifier.size(8.dp).background(TarikiColors.DarkCream, CircleShape))
                    Box(Modifier.height(26.dp).width(1.5.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)))
                    Box(Modifier.size(8.dp).background(Color(0xFFE53935), CircleShape))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = ride.pickupAddress,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = ride.destinationAddress,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f))
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.ride_price), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val agreedPrice = ride.finalPrice ?: ride.passengerProposedPrice
                    val priceSuffix = if (stringResource(R.string.dzd) == "DZD") " DZD" else " دج"
                    Text(
                        text = "$agreedPrice$priceSuffix",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = (-0.2).sp
                    )
                }
                ride.distanceKm?.let {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.08f)
                    ) {
                        val kmSuffix = if (stringResource(R.string.select_language) == "Select Language") " km" else " كم"
                        Text(
                            text = "$it$kmSuffix",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
