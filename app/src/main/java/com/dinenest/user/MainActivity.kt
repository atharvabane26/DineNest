package com.dinenest.user

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable // SPLASH
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.dinenest.user.data.ManagerInfo
import com.dinenest.user.data.RoleRepository
import com.dinenest.user.data.ThemePrefs
import com.dinenest.user.model.FoodMall
import com.dinenest.user.model.FoodCourt
import com.dinenest.user.ui.theme.DineNestTheme
import com.dinenest.user.ui.theme.LoginScreen
import com.dinenest.user.ui.theme.MainScreen
import com.dinenest.user.ui.theme.FoodCourtDetailsScreen
import com.dinenest.user.ui.theme.MallDetailsScreen
import com.dinenest.user.ui.theme.RegisterScreen
import com.dinenest.user.ui.theme.RestaurantHomeScreen
import com.dinenest.user.ui.theme.FacilityManagerHomeScreen
import com.dinenest.user.ui.theme.VerifyEmailScreen
import com.google.firebase.auth.FirebaseAuth

// CHECKING: signed in but the email is not verified, so we first look whether the account
// is a restaurant manager (managers skip email verification).
enum class AuthStage { LOGIN, REGISTER, VERIFY, CHECKING, HOME }

private fun initialStage(): AuthStage {
    val auth = FirebaseAuth.getInstance()
    val user = auth.currentUser ?: return AuthStage.LOGIN
    if (user.email.isNullOrEmpty()) {
        auth.signOut()
        return AuthStage.LOGIN
    }
    return if (user.isEmailVerified) AuthStage.HOME else AuthStage.CHECKING
}

@Composable
private fun LoadingScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var darkMode by remember {
                mutableStateOf(ThemePrefs.load(this@MainActivity, systemDark))
            }

            DisposableEffect(darkMode) {
                val barStyle = if (darkMode) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose { }
            }

            DineNestTheme(darkTheme = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // SPLASH: true while the splash video is playing
                    var showSplash by rememberSaveable { mutableStateOf(true) }

                    var stage by remember { mutableStateOf(initialStage()) }
                    var selectedMall by remember { mutableStateOf<FoodMall?>(null) }
                    var selectedCourt by remember { mutableStateOf<FoodCourt?>(null) }
                    var returnToCourt by remember { mutableStateOf<FoodCourt?>(null) }
                    // Home shows Restaurants (false) or Food courts (true); kept here so it is not
                    // reset when a food court is opened and the customer comes back
                    var homeShowsFoodCourts by remember { mutableStateOf(false) }
                    var pendingHotelRoom by remember { mutableStateOf<FoodMall?>(null) }

                    // Which tab the main screen opens on: 0 = Home, 1 = Orders
                    var startTab by remember { mutableIntStateOf(0) }

                    // Set when the signed-in account is a restaurant manager
                    var manager by remember { mutableStateOf<ManagerInfo?>(null) }
                    var roleReady by remember { mutableStateOf(false) }

                    DisposableEffect(Unit) {
                        val auth = FirebaseAuth.getInstance()
                        val listener = FirebaseAuth.AuthStateListener {
                            if (it.currentUser == null) {
                                selectedMall = null
                                selectedCourt = null
                                returnToCourt = null
                                homeShowsFoodCourts = false
                                pendingHotelRoom = null
                                startTab = 0
                                manager = null
                                roleReady = false
                                if (stage != AuthStage.REGISTER) stage = AuthStage.LOGIN
                            }
                        }
                        auth.addAuthStateListener(listener)
                        onDispose { auth.removeAuthStateListener(listener) }
                    }

                    // Find out whether the account is a manager (needed to pick the right screens)
                    LaunchedEffect(stage) {
                        when (stage) {
                            AuthStage.CHECKING, AuthStage.HOME -> {
                                if (!roleReady) {
                                    RoleRepository.checkManager { info ->
                                        manager = info
                                        roleReady = true
                                        if (stage == AuthStage.CHECKING) {
                                            stage = if (info != null) AuthStage.HOME
                                            else AuthStage.VERIFY
                                        }
                                    }
                                } else if (stage == AuthStage.CHECKING) {
                                    stage = if (manager != null) AuthStage.HOME
                                    else AuthStage.VERIFY
                                }
                            }
                            AuthStage.LOGIN -> {
                                manager = null
                                roleReady = false
                            }
                            else -> Unit
                        }
                    }

                    when (stage) {
                        AuthStage.LOGIN -> LoginScreen(
                            onLoggedIn = { stage = AuthStage.HOME },
                            onNeedsVerification = { stage = AuthStage.CHECKING },
                            onRegisterClick = { stage = AuthStage.REGISTER }
                        )

                        AuthStage.REGISTER -> {
                            BackHandler { stage = AuthStage.LOGIN }
                            RegisterScreen(
                                onRegistered = { stage = AuthStage.VERIFY },
                                onLoginClick = { stage = AuthStage.LOGIN }
                            )
                        }

                        AuthStage.VERIFY -> VerifyEmailScreen(
                            onVerified = { stage = AuthStage.HOME },
                            onBackToLogin = { stage = AuthStage.LOGIN }
                        )

                        AuthStage.CHECKING -> LoadingScreen()

                        AuthStage.HOME -> {
                            val info = manager
                            val mall = selectedMall
                            val court = selectedCourt
                            when {
                                !roleReady -> LoadingScreen()

                                info != null -> {
                                    val logout = {
                                        FirebaseAuth.getInstance().signOut()
                                        stage = AuthStage.LOGIN
                                    }
                                    if (info.isRestroomManager()) {
                                        FacilityManagerHomeScreen(info = info, onLogout = logout)
                                    } else {
                                        RestaurantHomeScreen(info = info, onLogout = logout)
                                    }
                                }

                                mall == null && court == null -> MainScreen(
                                    onMallClick = { selectedMall = it },
                                    onFoodCourtClick = { selectedCourt = it },
                                    showingFoodCourts = homeShowsFoodCourts,
                                    onShowingFoodCourtsChange = { homeShowsFoodCourts = it },
                                    hotelToBook = pendingHotelRoom,
                                    onHotelBookingOpened = { pendingHotelRoom = null },
                                    onLogout = {
                                        FirebaseAuth.getInstance().signOut()
                                        selectedMall = null
                                        selectedCourt = null
                                        returnToCourt = null
                                        startTab = 0
                                        stage = AuthStage.LOGIN
                                    },
                                    darkMode = darkMode,
                                    onDarkModeChange = {
                                        darkMode = it
                                        ThemePrefs.save(this@MainActivity, it)
                                    },
                                    initialTab = startTab
                                )

                                mall == null && court != null -> FoodCourtDetailsScreen(
                                    court = court,
                                    onBack = { selectedCourt = null; startTab = 0 },
                                    onRestaurantClick = { restaurant ->
                                        returnToCourt = court
                                        selectedCourt = null
                                        selectedMall = restaurant
                                    }
                                )

                                mall != null -> {
                                    val currentMall = mall
                                    BackHandler {
                                        selectedMall = null
                                        selectedCourt = returnToCourt
                                        returnToCourt = null
                                        startTab = 0
                                    }
                                    MallDetailsScreen(
                                        mall = currentMall,
                                        onBack = {
                                            selectedMall = null
                                            selectedCourt = returnToCourt
                                            returnToCourt = null
                                            startTab = 0
                                        },
                                        onPaid = {
                                            selectedMall = null
                                            selectedCourt = null
                                            returnToCourt = null
                                            startTab = 1
                                        },
                                        onBookRoom = {
                                            pendingHotelRoom = currentMall
                                            selectedMall = null
                                            selectedCourt = null
                                            returnToCourt = null
                                            startTab = 2
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // SPLASH: the video plays on top of the app, then disappears when it ends
                    if (showSplash) {
                        SplashScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}
