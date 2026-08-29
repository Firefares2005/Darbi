package com.example.navigation

import android.app.Activity
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.utils.LanguageUtils
import com.example.core.config.SessionManager
import com.example.ui.theme.TarikiTheme
import com.example.presentation.auth.PhoneNumberScreen
import com.example.presentation.driver.DriverHomeScreen
import com.example.presentation.passenger.PassengerHomeScreen
import com.example.presentation.profile.CommissionPaymentScreen
import com.example.presentation.profile.LanguageSelectionScreen
import com.example.presentation.profile.ProfileScreen
import com.example.presentation.profile.RideHistoryScreen
import com.example.presentation.profile.SecurityPrivacyScreen
import com.example.presentation.setup.DriverCarSetupScreen
import com.example.presentation.setup.ProfileSetupScreen
import java.util.Locale

@Composable
fun TarikiNavGraph() {
    val context = LocalContext.current
    val navController = rememberNavController()
    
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
            
            var startDestination by remember { mutableStateOf("phone_number") }
            LaunchedEffect(Unit) {
                val userSession = SessionManager.getUser()
                if (userSession != null) {
                    val (_, userType, phone) = userSession
                    startDestination = "home/$phone/$userType"
                }
            }

            NavHost(
                navController = navController,
                startDestination = startDestination
            ) {
                composable("phone_number") {
                    PhoneNumberScreen(
                        currentLanguageCode = currentLanguageCode,
                        onLanguageSelected = { nextLang ->
                            LanguageUtils.saveLanguage(context, nextLang)
                            // Recreate activity to force resource reload
                            (context as? Activity)?.recreate()
                        },
                        onNavigateToProfile = { phone, userType ->
                            navController.navigate("profile_setup/$phone/$userType")
                        },
                        onNavigateToHome = { phone, userType ->
                            navController.navigate("home/$phone/$userType") {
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
                    ProfileSetupScreen(
                        phone = phone,
                        userType = userType,
                        onNavigateToHome = { p, u ->
                            navController.navigate("home/$p/$u") {
                                popUpTo("phone_number") { inclusive = true }
                            }
                        },
                        onNavigateToCarSetup = { p ->
                            navController.navigate("car_setup/$p")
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
                    )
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

                composable("profile_view") {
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
                        currentLanguageCode = currentLanguageCode
                    )
                }

                composable("security_privacy") {
                    SecurityPrivacyScreen(
                        onBack = { navController.navigateUp() }
                    )
                }

                composable("language_selection") {
                    LanguageSelectionScreen(
                        currentLanguageCode = currentLanguageCode,
                        onLanguageSelected = { nextLang ->
                            LanguageUtils.saveLanguage(context, nextLang)
                            // Recreate activity to force resource reload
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
