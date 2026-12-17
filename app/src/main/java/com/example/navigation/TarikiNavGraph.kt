package com.example.navigation

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.core.utils.LanguageUtils
import com.example.core.config.SessionManager
import com.example.data.models.AppUpdate
import com.example.data.repository.TarikiRepository
import com.example.ui.theme.TarikiTheme
import com.example.presentation.auth.AuthWelcomeScreen
import com.example.presentation.auth.PhoneNumberScreen
import com.example.presentation.auth.UserVerificationScreen
import com.example.presentation.driver.DriverHomeScreen
import com.example.presentation.passenger.PassengerHomeScreen
import com.example.presentation.profile.CommissionPaymentScreen
import com.example.presentation.profile.LanguageSelectionScreen
import com.example.presentation.profile.ProfileScreen
import com.example.presentation.profile.RideHistoryScreen
import com.example.presentation.profile.SecurityPrivacyScreen
import com.example.presentation.setup.DriverCarSetupScreen
import com.example.presentation.setup.GoogleSetupScreen
import com.example.presentation.setup.PinBiometricSetupScreen
import com.example.presentation.setup.ProfileSetupScreen
import kotlinx.coroutines.launch
import java.util.Locale

// ───────────── إعدادات حركة الانتقال بين الصفحات ─────────────
private const val NAV_DURATION = 340
private const val NAV_FADE_IN = 280
private const val NAV_FADE_OUT = 200
private val NavEasing = FastOutSlowInEasing

/** الانتقال إلى الأمام: الصفحة الجديدة تنزلق من الجهة النهائية للاتجاه الحالي */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.profileEnter() =
    slideIntoContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.Start,
        animationSpec = tween(NAV_DURATION, easing = NavEasing),
        initialOffset = { it / 6 }
    ) + fadeIn(tween(NAV_FADE_IN, easing = NavEasing))

/** عند الرجوع: الملف الشخصي ينزلق للخارج بنفس الاتجاه الذي دخل منه */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.profilePopExit() =
    slideOutOfContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.End,
        animationSpec = tween(NAV_DURATION, easing = NavEasing),
        targetOffset = { it / 6 }
    ) + fadeOut(tween(NAV_FADE_OUT, easing = NavEasing))

/** الصفحة الرئيسية للسائق تتراجع قليلاً للخلف عند فتح الملف الشخصي */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.homeExit() =
    slideOutOfContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.Start,
        animationSpec = tween(NAV_DURATION, easing = NavEasing),
        targetOffset = { it / 10 }
    ) + fadeOut(tween(NAV_FADE_OUT, easing = NavEasing))

/** وعند الرجوع تعود الرئيسية من نفس الجهة */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.homePopEnter() =
    slideIntoContainer(
        towards = AnimatedContentTransitionScope.SlideDirection.End,
        animationSpec = tween(NAV_DURATION, easing = NavEasing),
        initialOffset = { it / 10 }
    ) + fadeIn(tween(NAV_FADE_IN, easing = NavEasing))

@Composable
fun TarikiNavGraph() {
    val context = LocalContext.current
    val navController = rememberNavController()
    val coroutineScope = rememberCoroutineScope()
    val authViewModel: com.example.presentation.auth.AuthViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    
    // Track runtime language code state
    var currentLanguageCode by remember { 
        mutableStateOf(LanguageUtils.getSavedLanguage(context)) 
    }
    
    val isDarkState = SessionManager.isDarkMode().collectAsState(initial = false)
    val isDark = isDarkState.value

    // ── DYNAMIC LOCALE CONFIGURATION ──
    val locale = remember(currentLanguageCode) { Locale(currentLanguageCode) }
    val configuration = LocalConfiguration.current
    configuration.setLocale(locale)
    configuration.setLayoutDirection(locale)
    
    val layoutDirection = if (LanguageUtils.isRtl(currentLanguageCode)) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    CompositionLocalProvider(
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides layoutDirection
    ) {
        TarikiTheme(darkTheme = isDark) {
            
            var startDestination by remember { mutableStateOf("welcome") }
            var appUpdate by remember { mutableStateOf<AppUpdate?>(null) }
            var isUserBlocked by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val userSession = SessionManager.getUser()
                if (userSession != null) {
                    val (userId, userType, phone) = userSession
                    
                    // Check if user is blocked
                    TarikiRepository.getUserById(userId).onSuccess { user ->
                        if (user?.isActive == false) {
                            isUserBlocked = true
                        }
                    }

                    startDestination = "home/$phone/$userType"
                    navController.navigate("home/$phone/$userType") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            }

            LaunchedEffect(Unit) {
                // Check for updates
                TarikiRepository.getLatestUpdate().onSuccess { update ->
                    android.util.Log.d("TarikiUpdate", "Latest update from DB: $update")
                    if (update != null) {
                        val currentVersionCode = try {
                            context.packageManager.getPackageInfo(context.packageName, 0).versionCode
                        } catch (e: Exception) { 0 }
                        
                        android.util.Log.d("TarikiUpdate", "Current version code: $currentVersionCode, Target: ${update.versionCode}")
                        if (update.versionCode > currentVersionCode) {
                            appUpdate = update
                        }
                    }
                }.onFailure { e ->
                    android.util.Log.e("TarikiUpdate", "Failed to check for updates", e)
                }
            }

            // Blocking Overlay
            if (isUserBlocked) {
                AlertDialog(
                    onDismissRequest = {},
                    confirmButton = {
                        TextButton(onClick = {
                            coroutineScope.launch {
                                SessionManager.clear()
                                (context as? Activity)?.finish()
                            }
                        }) {
                            Text(stringResource(R.string.logout), color = MaterialTheme.colorScheme.error)
                        }
                    },
                    title = {
                        Text(
                            stringResource(R.string.account_blocked_title),
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    text = {
                        Text(
                            stringResource(R.string.account_blocked_msg),
                            textAlign = TextAlign.Center,
                            fontSize = 14.sp
                        )
                    }
                )
            }

            // Update Dialog
            if (!isUserBlocked) {
                appUpdate?.let { update ->
                    AlertDialog(
                        onDismissRequest = { if (update.isMandatory != true) appUpdate = null },
                        confirmButton = {
                            Button(onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(update.updateUrl))
                                context.startActivity(intent)
                            }) {
                                Text(stringResource(R.string.update_btn))
                            }
                        },
                        dismissButton = if (update.isMandatory != true) {
                            {
                                TextButton(onClick = { appUpdate = null }) {
                                    Text(stringResource(R.string.cancel))
                                }
                            }
                        } else null,
                        title = {
                            Text(
                                stringResource(R.string.update_available),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        },
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    stringResource(R.string.update_msg),
                                    textAlign = TextAlign.Center,
                                    fontSize = 14.sp
                                )
                                update.releaseNotes?.let { notes ->
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        notes,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    )
                }
            }

            NavHost(
                navController = navController,
                startDestination = startDestination,
                // انتقال افتراضي هادئ لباقي الشاشات (تلاشي فقط)
                enterTransition = { fadeIn(tween(NAV_FADE_IN, easing = NavEasing)) },
                exitTransition = { fadeOut(tween(NAV_FADE_OUT, easing = NavEasing)) },
                popEnterTransition = { fadeIn(tween(NAV_FADE_IN, easing = NavEasing)) },
                popExitTransition = { fadeOut(tween(NAV_FADE_OUT, easing = NavEasing)) }
            ) {
                composable("welcome") {
                    AuthWelcomeScreen(
                        onSocialLoginDone = { userType ->
                            navController.navigate("phone_number?userType=$userType")
                        },
                        authViewModel = authViewModel
                    )
                }

                composable(
                    route = "phone_number?userType={userType}",
                    arguments = listOf(
                        navArgument("userType") {
                            type = NavType.StringType
                            defaultValue = "passenger"
                        }
                    )
                ) { backStackEntry ->
                    val initialUserType = backStackEntry.arguments?.getString("userType") ?: "passenger"
                    PhoneNumberScreen(
                        currentLanguageCode = currentLanguageCode,
                        initialUserType = initialUserType,
                        onLanguageSelected = { nextLang ->
                            LanguageUtils.saveLanguage(context, nextLang)
                            (context as? Activity)?.recreate()
                        },
                        onNavigateToProfile = { phone, userType ->
                            navController.navigate("profile_setup/$phone/$userType")
                        },
                        onNavigateToHome = { phone, userType ->
                            navController.navigate("login_verification/$phone/$userType")
                        },
                        authViewModel = authViewModel
                    )
                }

                composable(
                    route = "login_verification/{phone}/{userType}",
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType },
                        navArgument("userType") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    val userType = backStackEntry.arguments?.getString("userType") ?: "passenger"

                    UserVerificationScreen(
                        phone = phone,
                        userType = userType,
                        onBack = { navController.navigateUp() },
                        onSuccess = { p, u ->
                            navController.navigate("home/$p/$u") {
                                popUpTo("phone_number") { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = "profile_setup/{phone}/{userType}",
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType },
                        navArgument("userType") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    val userType = backStackEntry.arguments?.getString("userType") ?: "passenger"
                    val lastAuthProvider by authViewModel.lastAuthProvider.collectAsState()
                    ProfileSetupScreen(
                        phone = phone,
                        userType = userType,
                        onNavigateToHome = { p, u ->
                            if (lastAuthProvider == "google") {
                                navController.navigate("pin_biometric_setup/$p/$u")
                            } else {
                                navController.navigate("google_setup/$p/$u")
                            }
                        },
                        onNavigateToCarSetup = { p ->
                            if (lastAuthProvider == "google") {
                                navController.navigate("pin_biometric_setup/$p/driver")
                            } else {
                                navController.navigate("google_setup/$p/driver")
                            }
                        }
                    )
                }

                composable(
                    route = "google_setup/{phone}/{userType}",
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType },
                        navArgument("userType") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    val userType = backStackEntry.arguments?.getString("userType") ?: "passenger"
                    val lastAuthProvider by authViewModel.lastAuthProvider.collectAsState()

                    if (lastAuthProvider == "google") {
                        LaunchedEffect(Unit) {
                            navController.navigate("pin_biometric_setup/$phone/$userType") {
                                popUpTo("google_setup/$phone/$userType") { inclusive = true }
                            }
                        }
                    } else {
                        GoogleSetupScreen(
                            phone = phone,
                            userType = userType,
                            onComplete = {
                                navController.navigate("pin_biometric_setup/$phone/$userType")
                            }
                        )
                    }
                }

                composable(
                    route = "pin_biometric_setup/{phone}/{userType}",
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType },
                        navArgument("userType") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    val userType = backStackEntry.arguments?.getString("userType") ?: "passenger"

                    PinBiometricSetupScreen(
                        phone = phone,
                        userType = userType,
                        onComplete = {
                            if (userType == "driver") {
                                navController.navigate("car_setup/$phone")
                            } else {
                                navController.navigate("home/$phone/$userType") {
                                    popUpTo("phone_number") { inclusive = true }
                                }
                            }
                        }
                    )
                }

                composable(
                    route = "car_setup/{phone}",
                    arguments = listOf(navArgument("phone") { type = NavType.StringType })
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    DriverCarSetupScreen(
                        phone = phone,
                        onNavigateToHome = { p, u ->
                            navController.navigate("home/$p/$u") {
                                popUpTo("phone_number") { inclusive = true }
                            }
                        }
                    )
                }

                composable(
                    route = "home/{phone}/{userType}",
                    arguments = listOf(
                        navArgument("phone") { type = NavType.StringType },
                        navArgument("userType") { type = NavType.StringType }
                    ),
                    // الرئيسية تتراجع قليلاً عند فتح الملف الشخصي، وتعود بسلاسة عند الرجوع
                    exitTransition = {
                        if (targetState.destination.route == "profile_view") homeExit()
                        else fadeOut(tween(NAV_FADE_OUT, easing = NavEasing))
                    },
                    popEnterTransition = {
                        if (initialState.destination.route == "profile_view") homePopEnter()
                        else fadeIn(tween(NAV_FADE_IN, easing = NavEasing))
                    }
                ) { backStackEntry ->
                    val phone = backStackEntry.arguments?.getString("phone") ?: ""
                    val userType = backStackEntry.arguments?.getString("userType") ?: "passenger"

                    if (userType == "driver") {
                        DriverHomeScreen(
                            phone = phone,
                            onLogout = {
                                navController.navigate("phone_number") {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onNavigateToProfile = {
                                navController.navigate("profile_view")
                            }
                        )
                    } else {
                        PassengerHomeScreen(
                            phone = phone,
                            onLogout = {
                                navController.navigate("phone_number") {
                                    popUpTo(0) { inclusive = true }
                                }
                            },
                            onNavigateToProfile = {
                                navController.navigate("profile_view")
                            }
                        )
                    }
                }

                composable(
                    route = "profile_view",
                    // الملف الشخصي ينزلق من الجهة النهائية ويرجع بنفس الحركة معكوسة
                    enterTransition = { profileEnter() },
                    popExitTransition = { profilePopExit() }
                ) {
                    ProfileScreen(
                        onBack = {
                            navController.navigateUp()
                        },
                        onLogout = {
                            navController.navigate("phone_number") {
                                popUpTo(0) { inclusive = true }
                            }
                        },
                        onNavigateToHistory = {
                            navController.navigate("ride_history")
                        },
                        onNavigateToCommission = { amount, id ->
                            navController.navigate("commission_payment/$amount/$id")
                        },
                        onNavigateToLanguage = {
                            navController.navigate("language_selection")
                        },
                        onNavigateToSecurity = {
                            navController.navigate("security_privacy")
                        },
                        onNavigateToDriverDocuments = {
                            navController.navigate("driver_documents")
                        },
                        currentLanguageCode = currentLanguageCode
                    )
                }

                composable("driver_documents") {
                    var userId by remember { mutableStateOf("") }
                    var phone by remember { mutableStateOf("") }
                    LaunchedEffect(Unit) {
                        val details = SessionManager.getUserDetails()
                        userId = details["id"] ?: ""
                        phone = details["phone"] ?: ""
                    }
                    com.example.presentation.profile.DriverDocumentsScreen(
                        userId = userId,
                        phone = phone,
                        onBack = { navController.navigateUp() }
                    )
                }

                composable("security_privacy") {
                    SecurityPrivacyScreen(
                        onBack = { navController.navigateUp() },
                        onNavigateToPinSetup = {
                            navController.navigate("pin_biometric_setup/user/passenger")
                        }
                    )
                }

                composable("language_selection") {
                    LanguageSelectionScreen(
                        currentLanguageCode = currentLanguageCode,
                        onLanguageSelected = { nextLang ->
                            LanguageUtils.saveLanguage(context, nextLang)
                            (context as? Activity)?.recreate()
                        },
                        onBack = {
                            navController.navigateUp()
                        }
                    )
                }

                composable("ride_history") {
                    RideHistoryScreen(
                        onBack = {
                            navController.navigateUp()
                        }
                    )
                }

                composable(
                    route = "commission_payment/{amount}/{id}",
                    arguments = listOf(
                        navArgument("amount") { type = NavType.IntType },
                        navArgument("id") { type = NavType.StringType }
                    )
                ) { backStackEntry ->
                    val amount = backStackEntry.arguments?.getInt("amount") ?: 0
                    val id = backStackEntry.arguments?.getString("id") ?: ""
                    CommissionPaymentScreen(
                        commissionAmount = amount,
                        driverId = id,
                        onBack = { navController.navigateUp() },
                        onSuccess = { navController.navigateUp() }
                    )
                }
            }
        }
    }
}