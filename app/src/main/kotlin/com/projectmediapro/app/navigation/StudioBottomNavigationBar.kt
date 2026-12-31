package com.projectmediapro.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.projectmediapro.app.R

/** Top-level destinations sharing the persistent 3-tab Studio NavigationBar. */
enum class StudioNavTab {
    STUDIO,
    TEMPLATES,
    SETTINGS,
}

@Composable
fun StudioBottomNavigationBar(
    selectedTab: StudioNavTab,
    onSelectStudio: () -> Unit,
    onSelectTemplates: () -> Unit,
    onSelectSettings: () -> Unit,
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        val navColors = NavigationBarItemDefaults.colors(
            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            selectedTextColor = MaterialTheme.colorScheme.onSurface,
            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        NavigationBarItem(
            selected = selectedTab == StudioNavTab.STUDIO,
            onClick = { if (selectedTab != StudioNavTab.STUDIO) onSelectStudio() },
            icon = { Icon(Icons.Rounded.Movie, contentDescription = null) },
            label = {
                Text(
                    text = stringResource(R.string.nav_studio),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
        NavigationBarItem(
            selected = selectedTab == StudioNavTab.TEMPLATES,
            onClick = { if (selectedTab != StudioNavTab.TEMPLATES) onSelectTemplates() },
            icon = { Icon(Icons.Rounded.DashboardCustomize, contentDescription = null) },
            label = {
                Text(
                    text = stringResource(R.string.cd_open_templates),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
        NavigationBarItem(
            selected = selectedTab == StudioNavTab.SETTINGS,
            onClick = { if (selectedTab != StudioNavTab.SETTINGS) onSelectSettings() },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
            label = {
                Text(
                    text = stringResource(R.string.cd_open_settings),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            colors = navColors,
        )
    }
}
