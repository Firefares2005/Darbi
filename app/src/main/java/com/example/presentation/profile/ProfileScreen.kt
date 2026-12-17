package com.example.presentation.profile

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.theme.TarikiColors
import kotlinx.coroutines.launch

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
                title = { Text(stringResource(R.string.settings), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground) },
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f), CircleShape),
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
                                modifier = Modifier.size(56.dp),
                                tint = TarikiColors.TextMuted.copy(alpha = 0.5f)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = name,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (isVerified) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified Driver",
                                tint = Color(0xFF1DA1F2),
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Text(
                        text = phone,
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Section: Account
            item { SectionHeader(stringResource(R.string.account)) }
            item {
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

            // Section: App
            item { Spacer(Modifier.height(24.dp)) }
            item { SectionHeader(stringResource(R.string.app_settings)) }
            item {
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
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = TarikiColors.DarkCream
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

            // Logout Action
            item { Spacer(Modifier.height(32.dp)) }
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clickable {
                            coroutineScope.launch {
                                SessionManager.clear()
                                onLogout()
                            }
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }
            }

            item {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "Darbi — v1.0.2",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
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
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 28.dp, bottom = 8.dp)
    )
}

@Composable
fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                .size(36.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            trailing()
        } else {
            Icon(
                imageVector = Icons.Default.ChevronLeft,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 72.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.1f)
    )
}
