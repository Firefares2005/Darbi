package com.example.presentation.auth

import android.app.Activity
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GMobiledata
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.core.config.AppKeys
import com.example.core.config.SessionManager
import com.example.data.models.User
import com.example.data.repository.TarikiRepository
import com.example.presentation.setup.PinDotSetup
import com.example.presentation.setup.SetupNumericKeypad
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserVerificationScreen(
    phone: String,
    userType: String,
    onBack: () -> Unit,
    onSuccess: (phone: String, userType: String) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var user by remember { mutableStateOf<User?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var inputPin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }
    var selectedMethod by remember { mutableStateOf("pin") } // "pin", "biometric", "google"

    LaunchedEffect(phone) {
        TarikiRepository.loginOrRegister(phone, userType).onSuccess { fetchedUser ->
            user = fetchedUser
            isLoading = false
            // Auto trigger biometric if enabled
            if (fetchedUser.isBiometricEnabled == true) {
                selectedMethod = "biometric"
            } else if (!fetchedUser.pinCode.isNullOrBlank()) {
                selectedMethod = "pin"
            } else if (fetchedUser.isGoogleLinked == true) {
                selectedMethod = "google"
            } else {
                // No security methods set up -> log in directly
                scope.launch {
                    SessionManager.saveUser(fetchedUser)
                    onSuccess(phone, fetchedUser.userType)
                }
            }
        }.onFailure {
            isLoading = false
        }
    }

    fun completeLogin(u: User) {
        scope.launch {
            SessionManager.saveUser(u)
            onSuccess(phone, u.userType)
        }
    }

    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val email = account.email
                if (!email.isNullOrBlank() && email == user?.googleEmail) {
                    user?.let { completeLogin(it) }
                } else {
                    Toast.makeText(context, "حساب غوغل غير مطابق للحساب المسجل", Toast.LENGTH_LONG).show()
                }
            } catch (e: ApiException) {
                Toast.makeText(context, "فشل تسجيل الدخول بـ Google", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun triggerBiometric() {
        val activity = context as? FragmentActivity
        if (activity != null) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    user?.let { completeLogin(it) }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(context, "لم يكتمل التحقق بالبصمة", Toast.LENGTH_SHORT).show()
                }
            })

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("تأكيد الهوية بالبصمة")
                .setSubtitle("ضع إصبعك للتحقق والدخول إلى حسابك")
                .setNegativeButtonText("إلغاء")
                .build()

            prompt.authenticate(promptInfo)
        }
    }

    // Handle PIN input
    LaunchedEffect(inputPin) {
        if (inputPin.length == 4) {
            if (user?.pinCode != null && inputPin == user?.pinCode) {
                user?.let { completeLogin(it) }
            } else {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                pinError = "رمز PIN غير صحيح"
            }
        } else {
            pinError = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تأكيد الهوية", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "مرحباً بعودتك! 👋",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "اختر طريقة التحقق للدخول إلى حسابك",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(20.dp))

                // Method Selector Tabs/Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!user?.pinCode.isNullOrBlank()) {
                        VerificationTab(
                            title = "رمز PIN",
                            icon = Icons.Default.Lock,
                            isSelected = selectedMethod == "pin",
                            onClick = { selectedMethod = "pin" },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (user?.isBiometricEnabled == true) {
                        VerificationTab(
                            title = "البصمة",
                            icon = Icons.Default.Fingerprint,
                            isSelected = selectedMethod == "biometric",
                            onClick = {
                                selectedMethod = "biometric"
                                triggerBiometric()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (user?.isGoogleLinked == true) {
                        VerificationTab(
                            title = "غوغل",
                            icon = Icons.Default.GMobiledata,
                            isSelected = selectedMethod == "google",
                            onClick = { selectedMethod = "google" },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(Modifier.height(28.dp))

                // Method Specific Interface
                when (selectedMethod) {
                    "pin" -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("أدخل رمز PIN الخاص بك", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                repeat(4) { index ->
                                    PinDotSetup(filled = index < inputPin.length)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            if (pinError != null) {
                                Text(pinError!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.weight(1f))
                            SetupNumericKeypad(
                                onNumberClick = { num ->
                                    if (inputPin.length < 4) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        inputPin += num
                                    }
                                },
                                onDeleteClick = {
                                    if (inputPin.isNotEmpty()) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        inputPin = inputPin.dropLast(1)
                                    }
                                }
                            )
                            Spacer(Modifier.height(20.dp))
                        }
                    }

                    "biometric" -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .size(100.dp)
                                    .clickable { triggerBiometric() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Fingerprint,
                                        contentDescription = "Fingerprint",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(56.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(20.dp))
                            Text("اضغط للتحقق ببصمة الأصبع", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    "google" -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Button(
                                onClick = {
                                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                        .requestIdToken(AppKeys.GOOGLE_WEB_CLIENT_ID)
                                        .requestEmail()
                                        .build()
                                    val client = GoogleSignIn.getClient(context, gso)
                                    client.signOut().addOnCompleteListener {
                                        googleLauncher.launch(client.signInIntent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                            ) {
                                Text("تأكيد بـ حساب غوغل", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VerificationTab(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (isSelected) null else androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
