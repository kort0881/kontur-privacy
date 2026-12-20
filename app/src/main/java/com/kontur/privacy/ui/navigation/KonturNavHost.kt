/*
 * Контур — аудит приватности установленных приложений.
 * Copyright (C) 2026 Kontur contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.kontur.privacy.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.kontur.privacy.ui.dossier.DossierScreen
import com.kontur.privacy.ui.radar.RadarScreen

@Composable
fun KonturNavHost(
    navController: NavHostController,
    startDestination: String = Routes.RADAR,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable(Routes.RADAR) {
            RadarScreen(
                onAppClick = { packageName ->
                    navController.navigate(Routes.dossier(packageName))
                },
            )
        }
        composable(
            route = Routes.DOSSIER,
            arguments = listOf(
                navArgument(Routes.ARG_PACKAGE) { type = NavType.StringType },
            ),
        ) {
            DossierScreen(onBack = { navController.popBackStack() })
        }
    }
}
