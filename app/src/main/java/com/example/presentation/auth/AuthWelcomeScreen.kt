package com.example.presentation.auth

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.config.AppKeys
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException

// ───────────────────────────── نظام التصميم ─────────────────────────────

private data class AuthPalette(
    val group: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color
)

private val AuthDark = AuthPalette(
    group = Color(0xFF262628),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111)
)

private val AuthLight = AuthPalette(
    group = Color(0xFFF3F3F4),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF)
)

private val ap: AuthPalette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) AuthDark else AuthLight

private val ButtonShape = RoundedCornerShape(20.dp)

// ───────────────────────────── الشاشة ─────────────────────────────

/**
 * الشاشة الأولى: دخول بغوغل أو تيليجرام.
 * بعد نجاح غوغل أو تيليجرام يتم استدعاء onSocialLoginDone لفتح شاشة إدخال الرقم.
 */
@Composable
fun AuthWelcomeScreen(
    onSocialLoginDone: (userType: String) -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    var userType by remember { mutableStateOf("passenger") }
    var activeProvider by remember { mutableStateOf<String?>(null) }

    val isLoading by authViewModel.isLoading.collectAsState()
    val errorMsg by authViewModel.error.collectAsState()

    val googleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(ApiException::class.java)
                val email = account.email
                if (email.isNullOrBlank()) {
                    activeProvider = null
                    authViewModel.setError("تعذّر الحصول على بريد حساب غوغل")
                } else {
                    authViewModel.startGoogleSignIn(email, userType) { onSocialLoginDone(userType) }
                }
            } catch (e: ApiException) {
                activeProvider = null
                authViewModel.setError("فشل تسجيل الدخول بـ Google")
            }
        } else {
            activeProvider = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // ── الاسم فقط ──
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Barq",
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-2).sp,
                    color = ap.text
                )
                Text(
                    text = "DELIVERY",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 8.sp,
                    color = ap.muted
                )
            }

            // ── نوع الحساب ──
            RoleSwitch(
                selected = userType,
                options = listOf("passenger" to "زبون", "driver" to "مندوب"),
                onSelect = { userType = it }
            )

            Spacer(Modifier.height(16.dp))

            // ── Google ──
            AuthButton(
                text = "المتابعة عبر Google",
                containerColor = Color.White,
                contentColor = Color(0xFF1F1F1F),
                border = BorderStroke(1.dp, Color(0xFFDADCE0)),
                loading = isLoading && activeProvider == "google",
                enabled = !isLoading,
                icon = { GoogleLogo(26.dp) },
                onClick = {
                    activeProvider = "google"
                    authViewModel.setError(null)
                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(AppKeys.GOOGLE_WEB_CLIENT_ID)
                        .requestEmail()
                        .build()
                    val client = GoogleSignIn.getClient(context, gso)
                    client.signOut().addOnCompleteListener {
                        googleLauncher.launch(client.signInIntent)
                    }
                }
            )

            Spacer(Modifier.height(12.dp))

            // ── Telegram ──
            AuthButton(
                text = "المتابعة عبر Telegram",
                containerColor = ap.action,
                contentColor = ap.onAction,
                border = null,
                loading = isLoading && activeProvider == "telegram",
                enabled = !isLoading,
                icon = {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = null,
                        tint = ap.onAction,
                        modifier = Modifier.size(24.dp)
                    )
                },
                onClick = {
                    activeProvider = "telegram"
                    authViewModel.startTelegramSignIn(userType) { onSocialLoginDone(userType) }
                }
            )

            errorMsg?.let {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "بالمتابعة فإنك توافق على شروط الاستخدام وسياسة الخصوصية",
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                color = ap.muted
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

// ───────────────────────────── المكونات ─────────────────────────────

@Composable
private fun RoleSwitch(
    selected: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(ButtonShape)
            .background(ap.group)
            .padding(4.dp)
    ) {
        options.forEach { (key, label) ->
            val isSelected = selected == key
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isSelected) ap.action else Color.Transparent)
                    .clickable { onSelect(key) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 15.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) ap.onAction else ap.muted
                )
            }
        }
    }
}

@Composable
private fun AuthButton(
    text: String,
    containerColor: Color,
    contentColor: Color,
    border: BorderStroke?,
    loading: Boolean,
    enabled: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = ButtonShape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (loading) {
                CircularProgressIndicator(
                    color = contentColor,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    icon()
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                }
            }
        }
    }
}

/** شعار Google بالألوان الأربعة مرسوم بـ Canvas (لا يحتاج أي ملف صور). */
@Composable
private fun GoogleLogo(logoSize: Dp) {
    Canvas(Modifier.size(logoSize)) {
        val stroke = this.size.minDimension * 0.2f
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        val topLeft = Offset(inset, inset)
        val red = Color(0xFFEA4335)
        val yellow = Color(0xFFFBBC05)
        val green = Color(0xFF34A853)
        val blue = Color(0xFF4285F4)

        fun segment(color: Color, start: Float, sweep: Float) {
            drawArc(
                color = color,
                startAngle = start,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke)
            )
        }
        segment(red, 225f, 90f)
        segment(yellow, 135f, 90f)
        segment(green, 45f, 90f)
        segment(blue, 0f, 45f)
        drawRect(
            color = blue,
            topLeft = Offset(this.size.width / 2f, this.size.height / 2f - stroke / 2f),
            size = Size(this.size.width / 2f, stroke)
        )
    }
}