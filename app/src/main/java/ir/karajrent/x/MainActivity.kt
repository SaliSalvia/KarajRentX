package ir.karajrent.x

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import ir.karajrent.x.ui.MainViewModel
import ir.karajrent.x.ui.api_manager.ApiManagerScreen
import ir.karajrent.x.ui.benchmark.BenchmarkScreen
import ir.karajrent.x.ui.dashboard.DashboardScreen
import ir.karajrent.x.ui.listings.DuplicatesScreen
import ir.karajrent.x.ui.listings.ListingDetailScreen
import ir.karajrent.x.ui.listings.ListingsScreen
import ir.karajrent.x.ui.onboarding.OnboardingScreen
import ir.karajrent.x.ui.provider_catalog.ProviderKeyScreen
import ir.karajrent.x.ui.settings.SettingsScreen
import ir.karajrent.x.ui.theme.KarajTheme

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab("dashboard", "داشبورد", Icons.Default.SpaceDashboard),
    Tab("listings", "آگهی‌ها", Icons.Default.HomeWork),
    Tab("engines", "موتورها", Icons.Default.Hub),
    Tab("benchmark", "بنچمارک", Icons.Default.Insights),
    Tab("settings", "تنظیمات", Icons.Default.Settings),
)

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            KarajTheme {
                val prefs by vm.prefs.collectAsStateWithLifecycle()
                val states by vm.providerStates.collectAsStateWithLifecycle()
                val nav = rememberNavController()
                val entry by nav.currentBackStackEntryAsState()
                val route = entry?.destination?.route
                Scaffold(bottomBar = {
                    if (route in tabs.map { it.route }) NavigationBar {
                        tabs.forEach { t ->
                            NavigationBarItem(selected = route == t.route, onClick = { nav.navigate(t.route) { popUpTo("dashboard") { saveState = true }; launchSingleTop = true; restoreState = true } },
                                icon = { Icon(t.icon, null) }, label = { Text(t.label) })
                        }
                    }
                }) { pad ->
                    NavHost(nav, startDestination = if (prefs.onboarded) "dashboard" else "onboarding", modifier = Modifier.padding(pad)) {
                        composable("onboarding") {
                            OnboardingScreen(states.filter { it.connected && !it.keyless }.map { it.providerId }.toSet(), { nav.navigate("key/$it") }) {
                                vm.updatePrefs { it.copy(onboarded = true) }
                                nav.navigate("dashboard") { popUpTo("onboarding") { inclusive = true } }
                            }
                        }
                        composable("key/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
                            val id = e.arguments!!.getString("id")!!
                            ProviderKeyScreen(id, vm.masked(id), { vm.testKey(id, it) }, { nav.popBackStack() }, { nav.popBackStack() })
                        }
                        composable("dashboard") { DashboardScreen(vm, { nav.navigate("engines") }, { nav.navigate("listings") }) }
                        composable("listings") { ListingsScreen(vm, { nav.navigate("listing/$it") }, { nav.navigate("duplicates") }, { vm.scanNow(); nav.navigate("dashboard") }) }
                        composable("listing/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                            ListingDetailScreen(vm, e.arguments!!.getLong("id")) { nav.popBackStack() }
                        }
                        composable("duplicates") { DuplicatesScreen(vm, { nav.navigate("listing/$it") }) { nav.popBackStack() } }
                        composable("engines") { ApiManagerScreen(vm) { nav.navigate("key/$it") } }
                        composable("benchmark") { BenchmarkScreen(vm) }
                        composable("settings") { SettingsScreen(vm) }
                    }
                }
            }
        }
    }
}
