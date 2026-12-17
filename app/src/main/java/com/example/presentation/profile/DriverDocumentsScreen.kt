package com.example.presentation.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.presentation.setup.OutlinedCarInput
import com.example.ui.theme.TarikiColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverDocumentsScreen(
    userId: String,
    phone: String,
    onBack: () -> Unit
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

    var verificationStatus by remember { mutableStateOf("pending") } // pending, approved, rejected
    var rejectionReason by remember { mutableStateOf<String?>(null) }

    var isSubmitting by remember { mutableStateOf(false) }
    var showSuccessToast by remember { mutableStateOf(false) }

    LaunchedEffect(userId) {
        if (userId.isNotEmpty()) {
            TarikiRepository.getDriverProfileFlow(userId).collect { profile ->
                if (profile != null) {
                    carBrand = profile.carBrand
                    carModel = profile.carModel
                    carYear = profile.carYear.toString()
                    carColor = profile.carColor
                    licensePlate = profile.licensePlate
                    carPhotoUrl = profile.carPhotoUrl
                    licensePhotoUrl = profile.licensePhotoUrl
                    verificationStatus = profile.verificationStatus ?: "pending"
                    rejectionReason = profile.rejectionReason
                }
            }
        }
    }

    val isApproved = verificationStatus == "approved"
    val isPending = verificationStatus == "pending"
    val isRejected = verificationStatus == "rejected"
    val isEditable = isRejected // Driver can only edit when rejected

    val carImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && isEditable) {
            carPhotoUri = uri
            coroutineScope.launch {
                isUploadingCar = true
                carUploadSuccess = false
                val url = B2Config.uploadToB2(context, uri, userId.ifEmpty { phone.replace("+", "") }, "cars", "car.jpg")
                carPhotoUrl = url
                isUploadingCar = false
                if (url != null) carUploadSuccess = true
            }
        }
    }

    val licenseImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && isEditable) {
            licensePhotoUri = uri
            coroutineScope.launch {
                isUploadingLicense = true
                licenseUploadSuccess = false
                val url = B2Config.uploadToB2(context, uri, userId.ifEmpty { phone.replace("+", "") }, "cars", "license.jpg")
                licensePhotoUrl = url
                isUploadingLicense = false
                if (url != null) licenseUploadSuccess = true
            }
        }
    }

    val hasCarPhoto = (carPhotoUri != null && carUploadSuccess) || !carPhotoUrl.isNullOrEmpty()
    val hasLicensePhoto = (licensePhotoUri != null && licenseUploadSuccess) || !licensePhotoUrl.isNullOrEmpty()

    val canSave = isEditable && carBrand.isNotBlank() && carModel.isNotBlank() && carYear.isNotBlank() &&
            carColor.isNotBlank() && licensePlate.isNotBlank() &&
            hasCarPhoto && hasLicensePhoto &&
            !isUploadingCar && !isUploadingLicense && !isSubmitting

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.documents),
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (isApproved) {
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified",
                                tint = Color(0xFF1DA1F2),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // Status Banner Card
            when {
                isApproved -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF2E7D32))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "حسابك موثق ومعتمد ✓",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B5E20)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "تم التأكد من وثائقك بنجاح. لا يمكنك تعديل بيانات المركبة والوثائق حالياً.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF2E7D32)
                                )
                            }
                        }
                    }
                }
                isPending -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE65100))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.HourglassTop,
                                contentDescription = null,
                                tint = Color(0xFFE65100),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "وثائقك قيد المراجعة ⏳",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFBF360C)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "تم استلام وثائقك وتجري مراجعتها من طرف الإدارة. سيتم إعلامك فور التدقيق فيها.",
                                    fontSize = 12.sp,
                                    color = Color(0xFFE65100)
                                )
                            }
                        }
                    }
                }
                isRejected -> {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFC62828))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Error,
                                contentDescription = null,
                                tint = Color(0xFFC62828),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "تم رفض الوثائق ❌",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFB71C1C)
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = rejectionReason ?: "يرجى تقديم صور واضحة للسيارة ورخصة السياقة وإعادة الإرسال.",
                                    fontSize = 12.sp,
                                    color = Color(0xFFC62828)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Vehicle Details
            OutlinedCarInput(
                label = stringResource(R.string.car_brand),
                value = carBrand,
                onValueChange = { if (isEditable) carBrand = it },
                placeholder = "Renault, Peugeot, Hyundai"
            )
            Spacer(Modifier.height(12.dp))

            OutlinedCarInput(
                label = stringResource(R.string.car_model),
                value = carModel,
                onValueChange = { if (isEditable) carModel = it },
                placeholder = "Symbol, Ibiza, Accent"
            )
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedCarInput(
                        label = stringResource(R.string.car_year),
                        value = carYear,
                        onValueChange = { if (isEditable) carYear = it },
                        placeholder = "2021"
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedCarInput(
                        label = stringResource(R.string.car_color),
                        value = carColor,
                        onValueChange = { if (isEditable) carColor = it },
                        placeholder = "Grey, White"
                    )
                }
            }
            Spacer(Modifier.height(12.dp))

            OutlinedCarInput(
                label = stringResource(R.string.license_plate),
                value = licensePlate,
                onValueChange = { if (isEditable) licensePlate = it },
                placeholder = "12345 119 16"
            )

            Spacer(Modifier.height(24.dp))

            // Photos Section
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.documents),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    DocumentPhotoCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.car_photo),
                        photoUri = carPhotoUri,
                        photoUrl = carPhotoUrl,
                        isUploading = isUploadingCar,
                        uploadSuccess = carUploadSuccess,
                        enabled = isEditable,
                        onClick = {
                            if (isEditable) {
                                carImagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                    )

                    DocumentPhotoCard(
                        modifier = Modifier.weight(1f),
                        label = stringResource(R.string.license_photo),
                        photoUri = licensePhotoUri,
                        photoUrl = licensePhotoUrl,
                        isUploading = isUploadingLicense,
                        uploadSuccess = licenseUploadSuccess,
                        enabled = isEditable,
                        onClick = {
                            if (isEditable) {
                                licenseImagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        }
                    )
                }
            }

            Spacer(Modifier.height(32.dp))

            // Action Button (Only enabled when editable/rejected)
            if (isEditable) {
                Button(
                    onClick = {
                        if (canSave) {
                            coroutineScope.launch {
                                isSubmitting = true
                                val profile = DriverProfile(
                                    userId = userId,
                                    carBrand = carBrand,
                                    carModel = carModel,
                                    carYear = carYear.toIntOrNull() ?: 2020,
                                    carColor = carColor,
                                    licensePlate = licensePlate,
                                    carPhotoUrl = carPhotoUrl,
                                    licensePhotoUrl = licensePhotoUrl,
                                    verificationStatus = "pending",
                                    rejectionReason = null,
                                    isOnline = true
                                )
                                TarikiRepository.saveDriverProfile(profile).onSuccess {
                                    verificationStatus = "pending"
                                    rejectionReason = null
                                    showSuccessToast = true
                                }
                                isSubmitting = false
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    enabled = canSave,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp))
                    } else {
                        Text(
                            text = "إعادة إرسال الوثائق",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
            } else {
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun DocumentPhotoCard(
    modifier: Modifier = Modifier,
    label: String,
    photoUri: Uri?,
    photoUrl: String?,
    isUploading: Boolean,
    uploadSuccess: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val displaySource = photoUri ?: photoUrl

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp)
                )
                .then(
                    if (enabled) Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    ) else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            if (displaySource != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(displaySource)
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
    }
}
