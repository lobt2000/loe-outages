package ua.loe.outages.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ua.loe.outages.ui.add.AddAddressScreen
import ua.loe.outages.ui.addresses.AddressesScreen
import ua.loe.outages.ui.details.DetailsScreen
import ua.loe.outages.ui.settings.SettingsScreen

@Composable
fun LoeNav(initialAddressId: String? = null) {
    val nav = rememberNavController()
    LaunchedEffect(initialAddressId) {
        if (!initialAddressId.isNullOrBlank()) {
            nav.navigate("details/$initialAddressId")
        }
    }
    NavHost(navController = nav, startDestination = "addresses") {
        composable("addresses") {
            AddressesScreen(
                onAdd = { nav.navigate("add") },
                onOpen = { id -> nav.navigate("details/$id") },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("add") {
            AddAddressScreen(
                onDone = { nav.popBackStack() },
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            "details/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            DetailsScreen(
                addressId = entry.arguments!!.getString("id")!!,
                onBack = { nav.popBackStack() },
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
    }
}
