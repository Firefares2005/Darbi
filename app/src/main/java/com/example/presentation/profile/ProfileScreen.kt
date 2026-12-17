package com.example.presentation.profile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.net.Uri
import coil.compose.AsyncImage
import com.example.R
import com.example.core.config.SessionManager
import com.example.core.utils.LanguageUtils
import com.example.data.repository.TarikiRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ───────────── نفس نظام تصميم شاشة السائق لتبدو الصفحتان متصلتين ─────────────

private data class ProfilePalette(
    val sheet: Color,
    val group: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color
)

private val ProfileDark = ProfilePalette(
    sheet = Color(0xFF1C1C1E),
    group = Color(0xFF262628),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111)
)

private val ProfileLight = ProfilePalette(
    sheet = Color(0xFFFFFFFF),
    group = Color(0xFFF3F3F4),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF)
)

private val pal: ProfilePalette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) ProfileDark else ProfileLight

private val CardShape = RoundedCornerShape(18.dp)

/** ظهور تدريجي متتابع للعناصر (يُشغَّل مرة واحدة فقط) */
@Composable
private fun Staggered(index: Int, content: @Composable () -> Unit) {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shown) {
            delay(index * 55L)
            shown = true
        }
    }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(350)) +
                slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 8 }
    ) {
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToCommission: (Int, String) -> Unit,
    onNavigateToLanguage: () -> Unit,
    onNavigateToSecurity: () -> Unit,
    onNavigateToDriverDocuments: () -> Unit = {},
    currentLanguageCode: String
) {
    val coroutineScope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var userType by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf("") }
    var commissionDue by remember { mutableStateOf(0) }
    var userId by remember { mutableStateOf("") }
    var verificationStatus by remember { mutableStateOf("pending") }
    var isVerified by remember { mutableStateOf(false) }

    val isDarkState = SessionManager.isDarkMode().collectAsState(initial = false)
    val isDark = isDarkState.value

    LaunchedEffect(userId, userType) {
        if (userId.isNotEmpty()) {
            TarikiRepository.getUserFlow(userId).collect { user ->
                if (user != null) {
                    name = user.fullName ?: ""
                    avatarUrl = user.profilePhotoUrl ?: ""
                    commissionDue = user.commissionDue ?: 0
                }
            }
        }
    }

    LaunchedEffect(userId, userType) {
        if (userId.isNotEmpty() && userType == "driver") {
            TarikiRepository.getDriverProfileFlow(userId).collect { profile ->
                if (profile != null) {
                    verificationStatus = profile.verificationStatus ?: "pending"
                    isVerified = profile.verificationStatus == "approved"
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val details = SessionManager.getUserDetails()
        userId = details["id"] ?: ""
        userType = details["type"] ?: ""
        phone = details["phone"] ?: ""

        // Initial values from session for immediate display
        name = details["name"] ?: ""
        avatarUrl = details["avatar"] ?: ""
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.settings),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = MaterialTheme.colorScheme.onBackground)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // Header Section
            item {
                Staggered(0) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(108.dp)
                                .clip(CircleShape)
                                .background(pal.group)
                                .border(1.5.dp, pal.divider, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = avatarUrl,
                                    contentDescription = "Profile Photo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    error = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person),
                                    placeholder = androidx.compose.ui.graphics.vector.rememberVectorPainter(Icons.Default.Person)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(54.dp),
                                    tint = pal.muted.copy(alpha = 0.7f)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = name,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (isVerified) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified Driver",
                                    tint = pal.text,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = phone,
                            fontSize = 15.sp,
                            color = pal.muted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            // Section: Account
            item { Staggered(1) { SectionHeader(stringResource(R.string.account)) } }
            item {
                Staggered(2) {
                    SettingsGroup {
                        if (userType == "driver") {
                            SettingsItem(
                                icon = Icons.Default.Badge,
                                title = stringResource(R.string.documents),
                                subtitle = when (verificationStatus) {
                                    "approved" -> "حسابك موثق ✓"
                                    "rejected" -> "تم رفض الوثائق ❌"
                                    else -> "وثائقك قيد المراجعة ⏳"
                                },
                                onClick = onNavigateToDriverDocuments
                            )
                            SettingsDivider()
                            SettingsItem(
                                icon = Icons.Default.AccountBalanceWallet,
                                title = stringResource(R.string.commission_payment),
                                subtitle = stringResource(R.string.due_amount, commissionDue.toString()),
                                onClick = { onNavigateToCommission(commissionDue, userId) }
                            )
                            SettingsDivider()
                        }
                        SettingsItem(
                            icon = Icons.Default.History,
                            title = stringResource(R.string.my_ride_history),
                            onClick = onNavigateToHistory
                        )
                        if (userType == "driver") {
                            SettingsDivider()
                            SettingsItem(
                                icon = Icons.Default.Star,
                                title = stringResource(R.string.driver_rating),
                                subtitle = "5.0 ★ " + stringResource(R.string.excellent),
                                onClick = {}
                            )
                        }
                    }
                }
            }

            // Section: App
            item { Spacer(Modifier.height(24.dp)) }
            item { Staggered(3) { SectionHeader(stringResource(R.string.app_settings)) } }
            item {
                Staggered(4) {
                    SettingsGroup {
                        SettingsItem(
                            icon = Icons.Default.DarkMode,
                            title = stringResource(R.string.dark_mode),
                            subtitle = if (isDark) stringResource(R.string.enabled) else stringResource(R.string.disabled),
                            onClick = {
                                coroutineScope.launch {
                                    SessionManager.setDarkMode(!isDark)
                                }
                            },
                            trailing = {
                                Switch(
                                    checked = isDark,
                                    onCheckedChange = { checked ->
                                        coroutineScope.launch {
                                            SessionManager.setDarkMode(checked)
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = pal.onAction,
                                        checkedTrackColor = pal.action,
                                        uncheckedThumbColor = pal.muted,
                                        uncheckedTrackColor = pal.sheet,
                                        uncheckedBorderColor = pal.divider
                                    )
                                )
                            }
                        )
                        SettingsDivider()
                        SettingsItem(
                            icon = Icons.Default.Language,
                            title = stringResource(R.string.language),
                            subtitle = LanguageUtils.getLanguageName(currentLanguageCode),
                            onClick = onNavigateToLanguage
                        )
                        SettingsDivider()
                        SettingsItem(
                            icon = Icons.Default.Security,
                            title = stringResource(R.string.security_privacy),
                            onClick = onNavigateToSecurity
                        )
                        SettingsDivider()
                        val context = LocalContext.current
                        SettingsItem(
                            icon = Icons.Default.Security,
                            title = stringResource(R.string.privacy_policy),
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://darbi.netlify.app/"))
                                context.startActivity(intent)
                            }
                        )
                    }
                }
            }

            // Logout Action
            item { Spacer(Modifier.height(28.dp)) }
            item {
                Staggered(5) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .clip(CardShape)
                            .clickable {
                                coroutineScope.launch {
                                    SessionManager.clear()
                                    onLogout()
                                }
                            },
                        shape = CardShape,
                        colors = CardDefaults.cardColors(containerColor = pal.group),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.logout),
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Darbi — v1.0.2",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = pal.muted.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = pal.muted,
        modifier = Modifier.padding(start = 28.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = pal.group),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(pal.sheet, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = pal.text,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = pal.text
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = pal.muted
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = null,
                tint = pal.muted.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 74.dp),
        thickness = 0.5.dp,
        color = pal.divider
    )
}