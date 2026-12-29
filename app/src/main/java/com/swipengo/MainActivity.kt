package com.swipengo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.swipengo.data.Session
import com.swipengo.ui.AuthScreen
import com.swipengo.ui.ChatScreen
import com.swipengo.ui.EditProfileScreen
import com.swipengo.ui.EventFormScreen
import com.swipengo.ui.EventScreen
import com.swipengo.ui.FriendsScreen
import com.swipengo.ui.HomeScreen
import com.swipengo.ui.LocalSnackbar
import com.swipengo.ui.MyEventsScreen
import com.swipengo.ui.ProfileScreen
import com.swipengo.ui.SettingsScreen
import com.swipengo.ui.SwipeScreen
import com.swipengo.ui.UserScreen
import com.swipengo.ui.theme.SwipeNgoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SwipeNgoTheme {
                val snackbar = remember { SnackbarHostState() }
                CompositionLocalProvider(LocalSnackbar provides snackbar) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box {
                            val me = Session.me
                            // Shown once, right after signing up
                            var welcome by rememberSaveable { mutableStateOf(false) }
                            if (me == null) AuthScreen(onSignedUp = { welcome = true })
                            else key(me.id) {
                                if (welcome) FriendsScreen(onBack = null, onUser = {}, onDone = { welcome = false }) else Main()
                            }
                            SnackbarHost(snackbar, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 64.dp))
                        }
                    }
                }
            }
        }
    }
}

private class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("map", "Mappa", Icons.Rounded.Map), Tab("swipe", "Swipe", Icons.Rounded.Style),
    Tab("new", "Crea", Icons.Rounded.Add),
    Tab("mine", "Uscite", Icons.Rounded.ChatBubble), Tab("profile", "Profilo", Icons.Rounded.Person),
)

/** Ignores double taps while the previous navigation is still animating. */
private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

@Composable
private fun Main() {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    val onTab = tabs.any { it.route == route }
    Scaffold(bottomBar = { if (onTab) BottomBar(route) { goTab(nav, it) } }) { padding ->
        val back: () -> Unit = { nav.popBackStack() }
        val event: (Int) -> Unit = { nav.open("event/$it") }
        val user: (Int) -> Unit = { if (it == Session.me?.id) goTab(nav, "profile") else nav.open("user/$it") }
        val id = listOf(navArgument("id") { type = NavType.IntType })
        val inset = if (onTab) padding.calculateBottomPadding().let { Modifier.padding(bottom = it).consumeWindowInsets(PaddingValues(bottom = it)) } else Modifier
        NavHost(nav, "map", inset, enterTransition = { fadeIn() }, exitTransition = { fadeOut() }) {
            composable("map") { HomeScreen(onEvent = event, onCreate = { nav.open(newEventRoute(it)) }) }
            composable("swipe") { SwipeScreen(onEvent = event, onCreate = { nav.open("create") }) }
            composable("mine") { MyEventsScreen(onEvent = event, onChat = { nav.open("chat/$it") }, onExplore = { goTab(nav, "swipe") }) }
            composable("profile") {
                ProfileScreen(onEdit = { nav.open("editprofile") }, onSettings = { nav.open("settings") }, onFriends = { nav.open("friends") })
            }
            composable("event/{id}", id) {
                val eventId = it.arguments!!.getInt("id")
                EventScreen(eventId, back, user, onChat = { nav.open("chat/$eventId") }, onEdit = { nav.open("edit/$eventId") })
            }
            composable("chat/{id}", id) { ChatScreen(it.arguments!!.getInt("id"), back, user, event) }
            composable("user/{id}", id) { UserScreen(it.arguments!!.getInt("id"), back) }
            composable("edit/{id}", id) { EventFormScreen(it.arguments!!.getInt("id"), null, back) { back() } }
            composable(
                "create?place={place}",
                listOf(navArgument("place") { type = NavType.StringType; nullable = true; defaultValue = null }),
            ) {
                EventFormScreen(null, it.arguments?.getString("place"), back) { created ->
                    nav.navigate("event/$created") { popUpTo("create?place={place}") { inclusive = true } }
                }
            }
            composable("editprofile") { EditProfileScreen(back) }
            composable("settings") { SettingsScreen(back) }
            composable("friends") { FriendsScreen(back, user) }
        }
    }
}

private fun newEventRoute(googlePlaceId: String) = "create?place=${android.net.Uri.encode(googlePlaceId)}"

private fun goTab(nav: NavHostController, route: String) {
    if (route == "new") return nav.open("create")
    nav.navigate(route) {
        popUpTo("map") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun BottomBar(current: String?, onTab: (String) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        tabs.forEach { tab ->
            if (tab.route == "new") {
                Box(Modifier.weight(1f).align(Alignment.CenterVertically), contentAlignment = Alignment.Center) {
                    FloatingActionButton({ onTab("new") }, shape = CircleShape, containerColor = MaterialTheme.colorScheme.primary) {
                        Icon(tab.icon, "Crea evento")
                    }
                }
            } else {
                NavigationBarItem(current == tab.route, { onTab(tab.route) }, icon = { Icon(tab.icon, null) }, label = { Text(tab.label) })
            }
        }
    }
}
