package com.example.presentation.auth

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.core.utils.HapticUtils
import com.example.core.utils.LanguageUtils
import com.example.core.utils.SUPPORTED_LANGUAGES
import com.example.ui.theme.TarikiColors

data class CountryOption(
    val flag: String,
    val nameAr: String,
    val nameEn: String,
    val dialCode: String
)

val COUNTRY_OPTIONS = listOf(
    CountryOption("🇩🇿", "الجزائر", "Algeria", "+213")
)

@Composable
fun PhoneNumberScreen(
    currentLanguageCode: String,
    onLanguageSelected: (String) -> Unit,
    onNavigateToProfile: (phone: String, userType: String) -> Unit,
    onNavigateToHome: (phone: String, userType: String) -> Unit,
    authViewModel: AuthViewModel = viewModel()
) {
    val context = LocalContext.current
    var phoneDigits by remember { mutableStateOf("") }
    var selectedUserType by remember { mutableStateOf("passenger") }
    var selectedCountry by remember { mutableStateOf(COUNTRY_OPTIONS[0]) }

    val isLoading by authViewModel.isLoading.collectAsState()
    val errorMsg by authViewModel.error.collectAsState()

    var langDropdownExpanded by remember { mutableStateOf(false) }
    var countryDropdownExpanded by remember { mutableStateOf(false) }

    val canContinue = phoneDigits.length == 9 && !isLoading

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))

            // Top Bar: Language Selector (Left) & Centered Wordmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Language Selector Pill
                Box {
                    val currentLang = SUPPORTED_LANGUAGES.find { it.code == currentLanguageCode } ?: SUPPORTED_LANGUAGES[0]
                    Surface(
                        onClick = { langDropdownExpanded = true },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val flag = when (currentLang.code) {
                                "ar" -> "🇩🇿 "
                                "fr" -> "🇫🇷 "
                                else -> "🇬🇧 "
                            }
                            Text(text = "$flag${currentLang.displayName}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(4.dp))
                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(16.dp))
                        }
                    }

                    DropdownMenu(
                        expanded = langDropdownExpanded,
                        onDismissRequest = { langDropdownExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                    ) {
                        SUPPORTED_LANGUAGES.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(text = lang.displayName, color = MaterialTheme.colorScheme.onSurface) },
                                onClick = {
                                    langDropdownExpanded = false
                                    onLanguageSelected(lang.code)
                                }
                            )
                        }
                    }
                }

                // Centered App Logo / Wordmark
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.app_name_ar),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Spacer for symmetry
                Spacer(Modifier.width(60.dp))
            }

            Spacer(Modifier.height(28.dp))

            // Title & Subtitle
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.enter_phone),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (currentLanguageCode == "ar") "يرجى إدخال رقم الهاتف للمتابعة" else "Please enter your phone number to continue",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            errorMsg?.let {
                Spacer(Modifier.height(8.dp))
                Text(text = it, color = MaterialTheme.colorScheme.error, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }

            Spacer(Modifier.height(28.dp))

            // 1. Country Selector Row (Above Phone Field)
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCountrySelectorRow(
                    country = selectedCountry,
                    onClick = { countryDropdownExpanded = true },
                    currentLangCode = currentLanguageCode
                )

                DropdownMenu(
                    expanded = countryDropdownExpanded,
                    onDismissRequest = { countryDropdownExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .background(MaterialTheme.colorScheme.surface)
                ) {
                    COUNTRY_OPTIONS.forEach { c ->
                        DropdownMenuItem(
                            text = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(text = "${c.flag}  ${if (currentLanguageCode == "ar") c.nameAr else c.nameEn}", fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text(text = c.dialCode, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                }
                            },
                            onClick = {
                                selectedCountry = c
                                countryDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // 2. Distinct Phone Number Input Field (With Gold Focus Highlight)
            PhoneInputField(
                digits = phoneDigits,
                dialCode = selectedCountry.dialCode,
                isFocused = phoneDigits.isNotEmpty()
            )

            Spacer(Modifier.height(18.dp))

            // 3. Compact Segmented User Type Selector (Passenger / Driver)
            SegmentedUserTypeSelector(
                selected = selectedUserType,
                onSelect = { selectedUserType = it }
            )

            Spacer(Modifier.weight(1f))

            // Floating Circular Submit Action Button + Keypad Row Container
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Floating Action Button (Floating top right above keypad)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val fabScale by animateFloatAsState(if (canContinue) 1.05f else 1f, label = "fabScale")
                        val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

                        Surface(
                            onClick = {
                                if (canContinue) {
                                    val formattedPhone = "${selectedCountry.dialCode}$phoneDigits"
                                    authViewModel.loginWithPhone(
                                        phone = formattedPhone,
                                        userType = selectedUserType,
                                        onNavigateToProfile = onNavigateToProfile,
                                        onNavigateToHome = onNavigateToHome
                                    )
                                }
                            },
                            enabled = canContinue,
                            shape = CircleShape,
                            color = if (canContinue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (canContinue) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            shadowElevation = if (canContinue) 6.dp else 0.dp,
                            modifier = Modifier
                                .size(58.dp)
                                .scale(fabScale)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.5.dp,
                                        modifier = Modifier.size(24.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (isRtl) Icons.AutoMirrored.Filled.ArrowBack else Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Submit",
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Lightweight Keypad
                    NumericKeypad(
                        onDigit = { digit ->
                            if (phoneDigits.length < 9) {
                                if (digit == "0" && phoneDigits.isEmpty()) return@NumericKeypad
                                phoneDigits += digit
                                HapticUtils.keyPress(context)
                            }
                        },
                        onBackspace = {
                            if (phoneDigits.isNotEmpty()) {
                                phoneDigits = phoneDigits.dropLast(1)
                                HapticUtils.keyPress(context)
                            }
                        },
                        onBackspaceLongPress = {
                            phoneDigits = ""
                            HapticUtils.keyPress(context)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun OutlinedCountrySelectorRow(
    country: CountryOption,
    onClick: () -> Unit,
    currentLangCode: String
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = country.flag, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (currentLangCode == "ar") country.nameAr else country.nameEn,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "(${country.dialCode})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun PhoneInputField(
    digits: String,
    dialCode: String,
    isFocused: Boolean
) {
    val placeholder = "  _ _ _  _ _ _  _ _ _  "
    val formattedDigits = buildString {
        digits.forEachIndexed { i, c ->
            if (i == 3 || i == 6) append("  ")
            append(c)
        }
    }

    val borderColor = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val borderWidth = if (isFocused) 2.dp else 1.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.enter_phone),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(borderWidth, borderColor, RoundedCornerShape(16.dp))
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = dialCode,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = if (digits.isEmpty()) placeholder else formattedDigits,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (digits.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                    letterSpacing = 2.sp
                )
            }
        }
    }
}

@Composable
fun SegmentedUserTypeSelector(
    selected: String,
    onSelect: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SegmentedOption(
                label = stringResource(R.string.passenger),
                icon = Icons.Default.Person,
                isSelected = selected == "passenger",
                onClick = { onSelect("passenger") },
                modifier = Modifier.weight(1f)
            )
            SegmentedOption(
                label = stringResource(R.string.driver),
                icon = Icons.Default.DirectionsCar,
                isSelected = selected == "driver",
                onClick = { onSelect("driver") },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun SegmentedOption(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun NumericKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBackspaceLongPress: () -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    val isRtl = layoutDirection == LayoutDirection.Rtl

    val rows = if (isRtl) {
        listOf(
            listOf("3", "2", "1"),
            listOf("6", "5", "4"),
            listOf("9", "8", "7"),
            listOf("*", "0", "⌫")
        )
    } else {
        listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("*", "0", "⌫")
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    KeypadKey(
                        label = key,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            when (key) {
                                "⌫" -> onBackspace()
                                "*" -> { /* no-op */ }
                                else -> onDigit(key)
                            }
                        },
                        onLongClick = if (key == "⌫") onBackspaceLongPress else null
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .height(52.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (label == "⌫") {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "backspace",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        } else if (label != "*") {
            Text(
                text = label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
