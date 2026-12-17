package com.example.presentation.setup

import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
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
import com.example.core.config.SessionManager
import com.example.data.repository.TarikiRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PinBiometricSetupScreen(
    phone: String,
    userType: String,
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val biometricManager = remember { BiometricManager.from(context) }
    val canUseBiometric = remember {
        biometricManager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS
    }

    var selectedMode by remember { mutableStateOf("pin") } // "pin" or "biometric"

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirming by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    val currentTitle = if (isConfirming) "تأكيد رمز الـ PIN" else "إنشاء رمز PIN لحسابك"
    val currentSubTitle = if (isConfirming) "أعد إدخال الرمز المكون من 4 أرقام للتأكيد" else "أدخل رمز PIN مكون من 4 أرقام لحماية دخولك"
    val currentInput = if (isConfirming) confirmPin else pin

    fun savePinAndFinish() {
        scope.launch {
            val details = SessionManager.getUser()
            val userId = details?.first ?: ""
            if (userId.isNotEmpty()) {
                TarikiRepository.updatePin(userId, pin)
                TarikiRepository.updateBiometric(userId, false)
            }
            onComplete()
        }
    }

    fun saveBiometricAndFinish() {
        scope.launch {
            val details = SessionManager.getUser()
            val userId = details?.first ?: ""
            if (userId.isNotEmpty()) {
                TarikiRepository.updateBiometric(userId, true)
                TarikiRepository.updatePin(userId, "")
            }
            onComplete()
        }
    }

    fun triggerBiometricVerification() {
        val activity = context as? FragmentActivity
        if (activity != null) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    Toast.makeText(context, "تم تفعيل بصمة الأصبع بنجاح ✅", Toast.LENGTH_SHORT).show()
                    saveBiometricAndFinish()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    Toast.makeText(context, "لم يكتمل التحقق بالبصمة", Toast.LENGTH_SHORT).show()
                }
            })

            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle("تأكيد البصمة")
                .setSubtitle("ضع إصبعك على الحساس لتفعيل البصمة للحساب")
                .setNegativeButtonText("إلغاء")
                .build()

            prompt.authenticate(promptInfo)
        }
    }

    LaunchedEffect(currentInput) {
        if (selectedMode == "pin" && currentInput.length == 4) {
            if (!isConfirming) {
                delay(250)
                isConfirming = true
            } else {
                if (pin == confirmPin) {
                    isSuccess = true
                    delay(500)
                    savePinAndFinish()
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    errorMsg = "الرمزان غير متطابقين، حاول ثانية"
                }
            }
        }
    }

    LaunchedEffect(currentInput) {
        if (currentInput.length < 4) errorMsg = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // Mutually Exclusive Mode Selector Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SetupModeTab(
                    title = "رمز الـ PIN",
                    icon = Icons.Default.Lock,
                    isSelected = selectedMode == "pin",
                    onClick = {
                        selectedMode = "pin"
                        pin = ""
                        confirmPin = ""
                        isConfirming = false
                        errorMsg = null
                    },
                    modifier = Modifier.weight(1f)
                )

                if (canUseBiometric) {
                    SetupModeTab(
                        title = "بصمة الأصبع",
                        icon = Icons.Default.Fingerprint,
                        isSelected = selectedMode == "biometric",
                        onClick = { selectedMode = "biometric" },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            when (selectedMode) {
                "pin" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = "Lock",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = currentTitle,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(4.dp))

                        Text(
                            text = currentSubTitle,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(20.dp))

                        // PIN Dots
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            repeat(4) { index ->
                                PinDotSetup(filled = index < currentInput.length)
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Box(modifier = Modifier.height(24.dp)) {
                            if (errorMsg != null) {
                                Text(text = errorMsg!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            } else if (isSuccess) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(text = "تم الحفظ بنجاح ✅", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }

                        Spacer(Modifier.weight(1f))

                        SetupNumericKeypad(
                            onNumberClick = { num ->
                                if (currentInput.length < 4 && !isSuccess) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    if (isConfirming) confirmPin += num else pin += num
                                }
                            },
                            onDeleteClick = {
                                if (currentInput.isNotEmpty() && !isSuccess) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (isConfirming) confirmPin = confirmPin.dropLast(1) else pin = pin.dropLast(1)
                                }
                            }
                        )
                    }
                }

                "biometric" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(110.dp)
                                .clickable { triggerBiometricVerification() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Fingerprint,
                                    contentDescription = "Fingerprint",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            text = "تفعيل الدخول ببصمة الأصبع",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = "اضغط على الأيقونة أعلاه لتأكيد وتفعيل البصمة لحسابك",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Spacer(Modifier.height(32.dp))

                        Button(
                            onClick = { triggerBiometricVerification() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text(text = "تأكيد وتفعيل البصمة", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Bottom Corner Skip Button (زر تخطي بالزاوية)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onComplete,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.skip),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Skip",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SetupModeTab(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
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
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun PinDotSetup(filled: Boolean) {
    val size by animateDpAsState(if (filled) 16.dp else 12.dp, label = "dotSize")
    val color by animateColorAsState(if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "dotColor")

    Box(
        modifier = Modifier.size(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

@Composable
fun SetupNumericKeypad(
    onNumberClick: (String) -> Unit,
    onDeleteClick: () -> Unit
) {
    val keys = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("", "0", "back")
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { key ->
                    SetupKeypadButton(
                        text = key,
                        onClick = {
                            if (key == "back") onDeleteClick()
                            else if (key.isNotEmpty()) onNumberClick(key)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SetupKeypadButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(CircleShape)
            .clickable(enabled = text.isNotEmpty()) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (text == "back") {
            Icon(
                imageVector = Icons.Default.Backspace,
                contentDescription = "delete",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(22.dp)
            )
        } else if (text.isNotEmpty()) {
            Text(
                text = text,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
