package com.rbit.apps.salesbridgehub.ui

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rbit.apps.salesbridgehub.core.ApiError
import com.rbit.apps.salesbridgehub.core.Auth
import com.rbit.apps.salesbridgehub.core.ErrorBox
import com.rbit.apps.salesbridgehub.core.Loading
import com.rbit.apps.salesbridgehub.core.SB
import com.rbit.apps.salesbridgehub.core.SecondaryButton
import com.rbit.apps.salesbridgehub.data.OrderStatus
import com.rbit.apps.salesbridgehub.data.Sb
import com.rbit.apps.salesbridgehub.data.Settings
import com.rbit.apps.salesbridgehub.data.User
import com.rbit.apps.salesbridgehub.ui.screens.CollectScreen
import com.rbit.apps.salesbridgehub.ui.screens.CollectionsScreen
import com.rbit.apps.salesbridgehub.ui.screens.HomeScreen
import com.rbit.apps.salesbridgehub.ui.screens.LoginScreen
import com.rbit.apps.salesbridgehub.ui.screens.NewOrderScreen
import com.rbit.apps.salesbridgehub.ui.screens.OrderDetailScreen
import com.rbit.apps.salesbridgehub.ui.screens.OrdersScreen
import com.rbit.apps.salesbridgehub.ui.screens.ProfileScreen
import com.rbit.apps.salesbridgehub.ui.screens.ShopAccountScreen
import com.rbit.apps.salesbridgehub.ui.screens.TodayScreen
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

enum class Tab { Home, Visits, Orders, Collections }

sealed interface Route {
    data class Order(val id: Int) : Route
    data class NewOrder(val shopId: Int? = null) : Route
    data class Shop(val id: Int) : Route
    data class Collect(val shopId: Int, val orderId: Int? = null) : Route
    data object Profile : Route
}

/** The signed-in employee, company settings and navigation. */
class HubSession(val user: User, val settings: Settings) {
    val manager = user.isManager
    var version by mutableIntStateOf(0)
        private set
    var tab by mutableStateOf(Tab.Home)
        private set
    /** Status filter on the Orders tab: "all" or a status key. */
    var ordersFilter by mutableStateOf("all")
    val stack = mutableStateListOf<Route>()

    fun changed() { version++ }
    fun selectTab(t: Tab) { stack.clear(); tab = t }
    fun goOrders(status: String?) { ordersFilter = status ?: "all"; selectTab(Tab.Orders) }
    fun push(r: Route) { stack.add(r) }
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
    fun replace(r: Route) { back(); push(r) }
    fun signOut() = Auth.signOut()

    fun statusOf(key: String): OrderStatus = settings.statuses.firstOrNull { it.key == key } ?: OrderStatus(key, key, "slate", "open")
}

val LocalHub = staticCompositionLocalOf<HubSession> { error("No session") }

fun Context.toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

@Composable
fun HubApp() {
    val signedIn by Auth.signedIn.collectAsState()
    if (signedIn) key(Auth.email) { SessionHost() } else LoginScreen()
}

@Composable
private fun SessionHost() {
    var session by remember { mutableStateOf<HubSession?>(null) }
    var error by remember { mutableStateOf<Exception?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(retry) {
        error = null
        try {
            session = coroutineScope {
                val user = async { Sb.me() }
                val settings = async { Sb.settings() }
                HubSession(user.await(), settings.await())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e
        }
    }

    val s = session
    val err = error
    when {
        err != null -> Denied(err, onRetry = { retry++ })
        s == null -> Box(Modifier.fillMaxSize().background(SB.Slate50).statusBarsPadding()) { Loading("Signing you in…") }
        else -> CompositionLocalProvider(LocalHub provides s) {
            BackHandler(enabled = s.stack.isNotEmpty() || s.tab != Tab.Home) { if (s.stack.isNotEmpty()) s.back() else s.selectTab(Tab.Home) }
            MainScreen(s)
        }
    }
}

@Composable
private fun MainScreen(s: HubSession) {
    when (val top = s.stack.lastOrNull()) {
        is Route.Order -> key(top.id) { OrderDetailScreen(top.id) }
        is Route.NewOrder -> NewOrderScreen(top.shopId)
        is Route.Shop -> key(top.id) { ShopAccountScreen(top.id) }
        is Route.Collect -> CollectScreen(top.shopId, top.orderId)
        Route.Profile -> ProfileScreen()
        null -> Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).consumeWindowInsets(WindowInsets.navigationBars)) {
                when (s.tab) {
                    Tab.Home -> HomeScreen()
                    Tab.Visits -> TodayScreen()
                    Tab.Orders -> OrdersScreen()
                    Tab.Collections -> CollectionsScreen()
                }
            }
            NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
                listOf(
                    Triple(Tab.Home, "Home", Icons.Outlined.Home),
                    Triple(Tab.Visits, "Visits", Icons.Outlined.Map),
                    Triple(Tab.Orders, "Orders", Icons.AutoMirrored.Outlined.ReceiptLong),
                    Triple(Tab.Collections, "Collections", Icons.Outlined.AccountBalanceWallet),
                ).forEach { (tab, label, icon) ->
                    NavigationBarItem(
                        selected = s.tab == tab,
                        onClick = { s.selectTab(tab) },
                        icon = { Icon(icon, label) },
                        label = { Text(label, fontWeight = FontWeight.SemiBold, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = SB.Brand700, selectedTextColor = SB.Brand700, indicatorColor = SB.Brand50, unselectedIconColor = SB.Slate500, unselectedTextColor = SB.Slate500),
                    )
                }
            }
        }
    }
}

@Composable
private fun Denied(error: Exception, onRetry: () -> Unit) {
    val denied = error is ApiError && (error.status == 401 || error.status == 403)
    Column(
        Modifier.fillMaxSize().background(SB.Slate50).statusBarsPadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (denied) {
            Text("You can't use SalesBridge Hub", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(
                "This login isn't an active employee of a SalesBridge organization. Ask your admin to add you under Settings → Users & Access.",
                color = SB.Slate600, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
        } else {
            ErrorBox(error.message ?: "Something went wrong", onRetry)
        }
        SecondaryButton("Sign out", Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Outlined.Logout) { Auth.signOut() }
    }
}
