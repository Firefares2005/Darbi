package com.example.presentation.setup

import android.net.Uri
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.config.B2Config
import com.example.core.config.SessionManager
import com.example.data.models.DriverProfile
import com.example.data.repository.TarikiRepository
import com.example.ui.theme.TarikiColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverCarSetupScreen(
    phone: String,
    onNavigateToHome: (phone: String, userType: String) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    var carBrand by remember { mutableStateOf("") }
    var carModel by remember { mutableStateOf("") }
    var carYear by remember { mutableStateOf("") }
    var carColor by remember { mutableStateOf("") }
    var licensePlate by remember { mutableStateOf("") }

    var carPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var licensePhotoUri by remember { mutableStateOf<Uri?>(null) }

    var carPhotoUrl by remember { mutableStateOf<String?>(null) }
    var licensePhotoUrl by remember { mutableStateOf<String?>(null) }
    var isUploadingCar by remember { mutableStateOf(false) }
    var isUploadingLicense by remember { mutableStateOf(false) }
    var carUploadSuccess by remember { mutableStateOf(false) }
    var licenseUploadSuccess by remember { mutableStateOf(false) }

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val carImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            carPhotoUri = uri
            coroutineScope.launch {
                isUploadingCar = true
                carUploadSuccess = false
                val details = SessionManager.getUser()
                val userId = details?.first ?: phone.replace("+", "")
                val url = B2Config.uploadToB2(context, uri, userId, "cars", "car.jpg")
                carPhotoUrl = url
                isUploadingCar = false
                if (url != null) carUploadSuccess = true
            }
        }
    }

    val licenseImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            licensePhotoUri = uri
            coroutineScope.launch {
                isUploadingLicense = true
                licenseUploadSuccess = false
                val details = SessionManager.getUser()
                val userId = details?.first ?: phone.replace("+", "")
                val url = B2Config.uploadToB2(context, uri, userId, "cars", "license.jpg")
                licensePhotoUrl = url
                isUploadingLicense = false
                if (url != null) licenseUploadSuccess = true
            }
        }
    }

    val isCarUploaded = (carPhotoUri != null && carUploadSuccess) || !carPhotoUrl.isNullOrEmpty()
    val isLicenseUploaded = (licensePhotoUri != null && licenseUploadSuccess) || !licensePhotoUrl.isNullOrEmpty()

    val canSave = carBrand.isNotBlank() && carModel.isNotBlank() && carYear.isNotBlank() &&
            carColor.isNotBlank() && licensePlate.isNotBlank() &&
            isCarUploaded && isLicenseUploaded &&
            !isUploadingCar && !isUploadingLicense

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.car_setup),
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(Modifier.height(20.dp))

            AnimatedField(visible = visible, delay = 0) {
                OutlinedCarInput(
                    label = stringResource(R.string.car_brand),
                    value = carBrand,
                    onValueChange = { carBrand = it },
                    placeholder = "Renault, Peugeot, Hyundai"
                )
            }
            Spacer(Modifier.height(14.dp))

            AnimatedField(visible = visible, delay = 60) {
                OutlinedCarInput(
                    label = stringResource(R.string.car_model),
                    value = carModel,
                    onValueChange = { carModel = it },
                    placeholder = "Symbol, Ibiza, Accent"
                )
            }
            Spacer(Modifier.height(14.dp))

            AnimatedField(visible = visible, delay = 120) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedCarInput(
                            label = stringResource(R.string.car_year),
                            value = carYear,
                            onValueChange = { carYear = it },
                            placeholder = "2021"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedCarInput(
                            label = stringResource(R.string.car_color),
                            value = carColor,
                            onValueChange = { carColor = it },
                            placeholder = "Grey, White"
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))

            AnimatedField(visible = visible, delay = 180) {
                OutlinedCarInput(
                    label = stringResource(R.string.license_plate),
                    value = licensePlate,
                    onValueChange = { licensePlate = it },
                    placeholder = "12345 119 16"
                )
            }

            Spacer(Modifier.height(32.dp))

            AnimatedField(visible = visible, delay = 250) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.documents),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.8.sp
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "* (إجباري)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        PhotoUploadCard(
                            modifier = Modifier.weight(1f),
                            label = stringResource(R.string.car_photo),
                            photoUri = carPhotoUri,
                            isUploading = isUploadingCar,
                            uploadSuccess = carUploadSuccess,
                            onClick = {
                            carImagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        )

                        PhotoUploadCard(
                            modifier = Modifier.weight(1f),
                            label = stringResource(R.string.license_photo),
                            photoUri = licensePhotoUri,
                            isUploading = isUploadingLicense,
                            uploadSuccess = licenseUploadSuccess,
                            onClick = {
                            licenseImagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        )
                    }
                }
            }

            Spacer(Modifier.height(40.dp))

            AnimatedField(visible = visible, delay = 320) {
                val buttonScale = remember { Animatable(1f) }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        onClick = {
                            if (canSave) {
                                coroutineScope.launch {
                                    buttonScale.animateTo(0.96f, spring())
                                    buttonScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))

                                    val details = SessionManager.getUser()
                                    val id = details?.first ?: "sim_user_1"

                                    val profile = DriverProfile(
                                        userId = id,
                                        carBrand = carBrand,
                                        carModel = carModel,
                                        carYear = carYear.toIntOrNull() ?: 2020,
                                        carColor = carColor,
                                        licensePlate = licensePlate,
                                        carPhotoUrl = carPhotoUrl,
                                        licensePhotoUrl = licensePhotoUrl,
                                        isOnline = true
                                    )

                                    TarikiRepository.saveDriverProfile(profile).onSuccess {
                                        onNavigateToHome(phone, "driver")
                                    }
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .scale(buttonScale.value),
                        enabled = canSave,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            disabledContainerColor = MaterialTheme.colorScheme.outline,
                            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        elevation = ButtonDefaults.buttonElevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.save),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp
                        )
                    }

                    if (!canSave && (!isCarUploaded || !isLicenseUploaded)) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "⚠️ يرجى رفع صورة السيارة ورخصة السياقة للمتابعة",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun AnimatedField(
    visible: Boolean,
    delay: Int,
    content: @Composable () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(350, delayMillis = delay)) +
                slideInVertically(
                    initialOffsetY = { it / 4 },
                    animationSpec = tween(350, delayMillis = delay, easing = FastOutSlowInEasing)
                )
    ) {
        content()
    }
}

@Composable
private fun PhotoUploadCard(
    modifier: Modifier = Modifier,
    label: String,
    photoUri: Uri?,
    isUploading: Boolean,
    uploadSuccess: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            letterSpacing = 0.2.sp
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = if (uploadSuccess) 2.dp else 1.dp,
                    color = if (uploadSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            if (photoUri != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(photoUri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop
                )

                if (isUploading) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                if (uploadSuccess) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(22.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

            } else if (isUploading) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.add_photo),
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Text(
            text = when {
                isUploading -> "..."
                uploadSuccess -> "✓"
                photoUri != null -> " "
                else -> ""
            },
            fontSize = 10.sp,
            color = if (uploadSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (uploadSuccess) FontWeight.Medium else FontWeight.Normal
        )
    }
}

@Composable
fun OutlinedCarInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            letterSpacing = 0.3.sp
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                cursorColor = MaterialTheme.colorScheme.primary
            ),
            placeholder = {
                Text(
                    text = placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 14.sp
                )
            }
        )
    }
}
