package com.careerglobe.app.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import androidx.navigation.navArgument
import com.careerglobe.app.LocalApp
import com.careerglobe.app.auth.AccountState
import com.careerglobe.app.data.jsonOf
import com.careerglobe.app.screens.AccessScreen
import com.careerglobe.app.screens.CredentialsScreen
import com.careerglobe.app.screens.MainScreen
import com.careerglobe.app.screens.ResetScreen
import com.careerglobe.app.screens.SplashScreen
import com.careerglobe.app.screens.VerifyEmailScreen
import com.careerglobe.app.screens.WelcomeScreen
import com.careerglobe.app.screens.Soon
import com.careerglobe.app.screens.LevelScreen
import com.careerglobe.app.screens.LocationsScreen
import com.careerglobe.app.screens.NotificationsScreen
import com.careerglobe.app.screens.ResumeScreen
import com.careerglobe.app.screens.ReviewScreen
import com.careerglobe.app.screens.RolesScreen

/** Where to go once someone is signed in: the code screen, the removed notice, email verification, onboarding, or the globe. */
suspend fun routeAfterSignIn(app: com.careerglobe.app.App, nav: NavHostController) {
    val s = app.session
    var info = s.loadMe()
    if (info.state == AccountState.NeedsCode) {
        val t = s.ticket
        if (t != null) {
            s.ticket = null
            runCatching { app.api.raw("POST", "/v1/access/redeem", body = jsonOf("ticket" to t)) }
            info = s.loadMe()
        }
    }
    val target = when (info.state) {
        AccountState.NeedsCode -> Routes.Access
        AccountState.Removed -> Routes.login(removed = true)
        AccountState.Unverified -> Routes.Verify
        AccountState.Member -> nextOnboarding(info.me, app.prefs.onboardingSkipped) ?: Routes.Main
        else -> Routes.Login
    }
    nav.navigate(target) { popUpTo(0) { inclusive = true } }
}

@Composable
fun AppNav() {
    val app = LocalApp.current
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()

    NavHost(nav, startDestination = Routes.Splash) {
        composable(Routes.Splash) {
            SplashScreen { member ->
                scope.launchRoute {
                    if (member) routeAfterSignIn(app, nav)
                    else nav.navigate(if (app.prefs.welcomed) Routes.Login else Routes.Welcome) { popUpTo(0) }
                }
            }
        }
        composable(Routes.Welcome) {
            WelcomeScreen(
                onFinish = { app.prefs.welcomed = true; nav.navigate(Routes.Access) { popUpTo(0) } },
                onHaveAccount = { app.prefs.welcomed = true; nav.navigate(Routes.Login) { popUpTo(0) } }
            )
        }
        composable(Routes.Access) {
            AccessScreen(
                onLogin = { nav.navigate(Routes.Login) },
                onCodeAccepted = { nav.navigate(Routes.Signup) },
                onLinked = { scope.launchRoute { routeAfterSignIn(app, nav) } }
            )
        }
        composable(Routes.Signup) {
            CredentialsScreen(true, onDone = { routeAfterSignIn(app, nav) }, onSwitch = { nav.navigate(Routes.Login) },
                onForgot = {}, onLegal = { nav.navigate(Routes.legal(it)) })
        }
        composable("login?removed={removed}", arguments = listOf(navArgument("removed") { type = NavType.StringType; defaultValue = "0" })) { e ->
            CredentialsScreen(false, onDone = { routeAfterSignIn(app, nav) }, onSwitch = { nav.navigate(Routes.Access) },
                onForgot = { nav.navigate(Routes.Reset) }, onLegal = { nav.navigate(Routes.legal(it)) },
                removed = e.arguments?.getString("removed") == "1")
        }
        composable(Routes.Login) {
            CredentialsScreen(false, onDone = { routeAfterSignIn(app, nav) }, onSwitch = { nav.navigate(Routes.Access) },
                onForgot = { nav.navigate(Routes.Reset) }, onLegal = { nav.navigate(Routes.legal(it)) })
        }
        composable(Routes.Verify) { VerifyEmailScreen(onVerified = { routeAfterSignIn(app, nav) }) }
        composable(Routes.Reset) { ResetScreen(onBack = { nav.popBackStack() }) }
        composable(Routes.Main) { MainScreen(nav) }
        composable(Routes.OnbResume) { ResumeScreen(onUploaded = { nav.navigate(Routes.OnbReview) }, onSkip = { nav.navigate(Routes.OnbRoles) }, onLegal = { nav.navigate(Routes.legal(it)) }) }
        composable(Routes.OnbReview) { ReviewScreen(onConfirmed = { nav.navigate(Routes.OnbRoles) }) }
        composable(Routes.OnbRoles) { RolesScreen(onNext = { nav.navigate(Routes.OnbLocations) }) }
        composable(Routes.OnbLocations) { LocationsScreen(onNext = { nav.navigate(Routes.OnbLevel) }) }
        composable(Routes.OnbLevel) { LevelScreen(onNext = { nav.navigate(Routes.OnbNotify) }) }
        composable(Routes.OnbNotify) { NotificationsScreen(onDone = { nav.navigate(Routes.Main) { popUpTo(0) { inclusive = true } } }) }
        for (r in listOf(Routes.Search, Routes.Inbox, Routes.Settings, Routes.Legal, Routes.Company, Routes.Job, Routes.Application)) {
            composable(r) { Soon(r) { nav.popBackStack() } }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchRoute(block: suspend () -> Unit) { launch { block() } }
