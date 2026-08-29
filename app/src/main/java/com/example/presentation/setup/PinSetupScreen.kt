package com.example.presentation.setup

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.config.SessionManager
import com.example.data.repository.TarikiRepository
import com.example.ui.theme.TarikiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PinSetupScreen(
    phone: String,
    userType: String,
    onComplete: (phone: String, userType: String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirming by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isSuccess by remember { mutableStateOf(false) }

    val currentTitle = if (isConfirming) stringResource(R.string.confirm_pin_title) else stringResource(R.string.create_pin)
    val currentSubTitle = if (isConfirming) stringResource(R.string.confirm_your_pin) else stringResource(R.string.enter_4_digit_pin)
    val currentInput = if (isConfirming) confirmPin else pin

    LaunchedEffect(currentInput) {
        if (currentInput.length == 4) {
            if (!isConfirming) {
                delay(300)
                isConfirming = true
            } else {
                if (pin == confirmPin) {
                    isSuccess = true
                    scope.launch {
                        val details = SessionManager.getUser()
                        details?.let { (id, _, _) ->
                            TarikiRepository.updatePin(id, pin).onSuccess {
                                delay(1000)
                                onComplete(phone, userType)
                            }
                        }
                    }
                } else {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    errorMsg = "mismatch"
                }
            }
        }
    }

    // Reset error when typing
    LaunchedEffect(currentInput) {
        if (currentInput.length < 4) errorMsg = null
    }

    Scaffold(containerColor = TarikiColors.Cream) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(60.dp))
            
            Text(
                text = currentTitle,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TarikiColors.TextPrimary
            )
            
            Spacer(Modifier.height(8.dp))
            
            Text(
                text = currentSubTitle,
                fontSize = 16.sp,
                color = TarikiColors.TextMuted
            )

            Spacer(Modifier.height(40.dp))

            // PIN Dots
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(4) { index ->
                    PinDot(filled = index < currentInput.length)
                }
            }

            Spacer(Modifier.height(24.dp))

            // Error/Success Message
            Box(modifier = Modifier.height(30.dp)) {
                if (errorMsg != null) {
                    Text(text = stringResource(R.string.pin_mismatch), color = Color.Red, fontSize = 14.sp)
                } else if (isSuccess) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = TarikiColors.DarkGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(text = stringResource(R.string.success), color = TarikiColors.DarkGreen, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            // Custom Keypad
            NumericKeypad(
                onNumberClick = { num ->
                    if (currentInput.length < 4 && !isSuccess) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) // Simulating light tap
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
            
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
fun PinDot(filled: Boolean) {
    val size by animateDpAsState(if (filled) 16.dp else 12.dp)
    val color by animateColorAsState(if (filled) TarikiColors.DarkGreen else TarikiColors.Border)
    
    Box(
        modifier = Modifier
            .size(24.dp),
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
fun NumericKeypad(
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        keys.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                row.forEach { key ->
                    KeypadButton(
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
fun KeypadButton(
    text: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(80.dp)
            .clip(CircleShape)
            .clickable(enabled = text.isNotEmpty()) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (text == "back") {
            Icon(
                imageVector = Icons.Default.Backspace,
                contentDescription = null,
                tint = TarikiColors.TextPrimary,
                modifier = Modifier.size(28.dp)
            )
        } else if (text.isNotEmpty()) {
            Text(
                text = text,
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold,
                color = TarikiColors.TextPrimary
            )
        }
    }
}
