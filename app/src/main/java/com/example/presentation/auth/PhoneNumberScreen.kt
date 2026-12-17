package com.example.presentation.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.core.utils.HapticUtils
import com.example.core.utils.SUPPORTED_LANGUAGES

// ───────────────────────────── نظام التصميم ─────────────────────────────

private data class PhonePalette(
    val group: Color,
    val text: Color,
    val muted: Color,
    val divider: Color,
    val action: Color,
    val onAction: Color
)

private val PhoneDark = PhonePalette(
    group = Color(0xFF262628),
    text = Color(0xFFF2F2F2),
    muted = Color(0xFF9A9A9F),
    divider = Color(0xFF38383B),
    action = Color(0xFFF5F5F5),
    onAction = Color(0xFF111111)
)

private val PhoneLight = PhonePalette(
    group = Color(0xFFF3F3F4),
    text = Color(0xFF111111),
    muted = Color(0xFF6E6E73),
    divider = Color(0xFFE3E3E6),
    action = Color(0xFF111111),
    onAction = Color(0xFFFFFFFF)
)

private val pp: PhonePalette
    @Composable get() =
        if (MaterialTheme.colorScheme.background.luminance() < 0.5f) PhoneDark else PhoneLight

private val PhoneShape = RoundedCornerShape(20.dp)

// ───────────────────────────── البيانات ─────────────────────────────

data class CountryOption(
    val flag: String,
    val nameAr: String,
    val nameEn: String,
    val dialCode: String
)

val COUNTRY_OPTIONS = listOf(
    CountryOption("🇩🇿", "الجزائر", "Algeria", "+213")
)

// ───────────────────────────── الشاشة ─────────────────────────────

@Composable
fun PhoneNumberScreen(
    currentLanguageCode: String,
    onLanguageSelected: (String) -> Unit,
    onNavigateToProfile: (phone: String, userType: String) -> Unit,
    onNavigateToHome: (phone: String, userType: String) -> Unit,
    authViewModel: AuthViewModel = viewModel(),
    initialUserType: String = "passenger"
) {
    var phoneDigits by remember { mutableStateOf("") }
    var selectedUserType by remember(initialUserType) { mutableStateOf(initialUserType) }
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

            // ── اللغة ──
            Row(modifier = Modifier.fillMaxWidth()) {
                Box {
                    val currentLang = SUPPORTED_LANGUAGES.find { it.code == currentLanguageCode }
                        ?: SUPPORTED_LANGUAGES[0]
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(pp.group)
                            .clickable { langDropdownExpanded = true }
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentLang.displayName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = pp.text
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = null,
                            tint = pp.muted,
                            modifier = Modifier.size(18.dp)
                        )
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
            }

            Spacer(Modifier.height(20.dp))

            // ── الاسم ──
            Text(
                text = "Barq",
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.5).sp,
                color = pp.text
            )
            Text(
                text = "DELIVERY",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 6.sp,
                color = pp.muted
            )

            Spacer(Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.enter_phone),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )

            errorMsg?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = it,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(20.dp))

            // ── الدولة ──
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
                                    Text(
                                        text = if (currentLanguageCode == "ar") c.nameAr else c.nameEn,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = c.dialCode,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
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

            Spacer(Modifier.height(12.dp))

            // ── الرقم ──
            PhoneInputField(
                digits = phoneDigits,
                dialCode = selectedCountry.dialCode,
                isFocused = phoneDigits.isNotEmpty()
            )

            Spacer(Modifier.height(12.dp))

            // ── نوع الحساب ──
            SegmentedUserTypeSelector(
                selected = selectedUserType,
                onSelect = { selectedUserType = it }
            )

            Spacer(Modifier.weight(1f))

            // ── زر المتابعة ──
            Button(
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
                shape = PhoneShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = pp.action,
                    contentColor = pp.onAction,
                    disabledContainerColor = pp.group,
                    disabledContentColor = pp.muted
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = pp.onAction,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Text(
                        text = stringResource(R.string.continue_btn),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ── لوحة الأرقام (مع اهتزاز عند الضغط) ──
            NumericKeypad(
                onDigit = { digit ->
                    if (phoneDigits.length < 9) {
                        if (digit == "0" && phoneDigits.isEmpty()) return@NumericKeypad
                        phoneDigits += digit
                    }
                },
                onBackspace = {
                    if (phoneDigits.isNotEmpty()) phoneDigits = phoneDigits.dropLast(1)
                },
                onBackspaceLongPress = { phoneDigits = "" }
            )

            Spacer(Modifier.height(12.dp))
        }
    }
}

// ───────────────────────────── المكونات ─────────────────────────────

@Composable
fun OutlinedCountrySelectorRow(
    country: CountryOption,
    onClick: () -> Unit,
    currentLangCode: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(PhoneShape)
            .background(pp.group)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = if (currentLangCode == "ar") country.nameAr else country.nameEn,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = pp.text
        )
        Text(
            text = country.dialCode,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = pp.muted
        )
    }
}

@Composable
fun PhoneInputField(
    digits: String,
    dialCode: String,
    isFocused: Boolean
) {
    val placeholder = "000  000  000"
    val formattedDigits = buildString {
        digits.forEachIndexed { i, c ->
            if (i == 3 || i == 6) append("  ")
            append(c)
        }
    }

    // الرقم يُعرض دائماً من اليسار لليمين حتى في الواجهة العربية
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(PhoneShape)
                .background(pp.group)
                .border(
                    width = 1.5.dp,
                    color = if (isFocused) pp.text else Color.Transparent,
                    shape = PhoneShape
                )
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dialCode,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = pp.text
            )
            Spacer(Modifier.width(14.dp))
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .width(1.dp)
                    .background(pp.divider)
            )
            Spacer(Modifier.width(14.dp))
            Text(
                text = if (digits.isEmpty()) placeholder else formattedDigits,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
                color = if (digits.isEmpty()) pp.muted.copy(alpha = 0.45f) else pp.text
            )
        }
    }
}

@Composable
fun SegmentedUserTypeSelector(
    selected: String,
    onSelect: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(PhoneShape)
            .background(pp.group)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentedOption(
            label = stringResource(R.string.passenger),
            isSelected = selected == "passenger",
            onClick = { onSelect("passenger") },
            modifier = Modifier.weight(1f)
        )
        SegmentedOption(
            label = stringResource(R.string.driver),
            isSelected = selected == "driver",
            onClick = { onSelect("driver") },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun SegmentedOption(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) pp.action else Color.Transparent)
            .pointerInput(Unit) { detectTapGestures(onTap = { onClick() }) },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            color = if (isSelected) pp.onAction else pp.muted
        )
    }
}

@Composable
fun NumericKeypad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onBackspaceLongPress: () -> Unit
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl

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

/**
 * زر لوحة الأرقام. نستخدم detectTapGestures بدل combinedClickable
 * لأن combinedClickable يُطلق اهتزازاً تلقائياً عند الضغط المطوّل.
 */
@Composable
fun KeypadKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null
) {
    if (label == "*") {
        Spacer(modifier.height(60.dp))
        return
    }

    val context = LocalContext.current
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(60.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (pressed) pp.divider else pp.group)
            .pointerInput(onLongClick) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        HapticUtils.keyPress(context)
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                    onLongPress = { onLongClick?.invoke() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (label == "⌫") {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Backspace,
                contentDescription = "backspace",
                tint = pp.text,
                modifier = Modifier.size(22.dp)
            )
        } else {
            Text(
                text = label,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                color = pp.text
            )
        }
    }
}