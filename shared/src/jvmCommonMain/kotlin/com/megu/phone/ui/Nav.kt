package com.megu.phone.ui

import com.megu.phone.generated.resources.Res
import com.megu.phone.generated.resources.*
import org.jetbrains.compose.resources.DrawableResource

import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.megu.phone.data.AppSettings
import com.megu.phone.data.Repo
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.okhttp.OkHttpNetworkFetcherFactory

private data class Tab(
    val route: String,
    val label: String,
    val icon: ImageVector? = null,
    val iconRes: DrawableResource? = null
)

private val tabs = listOf(
    Tab("home", "Home", Icons.Filled.Home),
    Tab("search", "Search", Icons.Filled.Search),
    Tab("mylist", "My List", Icons.Filled.Favorite),
    Tab("downloads", "Downloads", iconRes = Res.drawable.ic_download),
    Tab("profile", "Profile", Icons.Filled.Person)
)

@Composable
fun MeguApp() {
    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Repo.client })) }
            .build()
    }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = tabs.any { it.route == route }
    val tabRoutes = tabs.map { it.route }.toSet()

    fun goToTab(target: String) {
        nav.navigate(target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Turning My List off in Profile > Additional Settings hides its tab (the list is kept).
    val shownTabs = tabs.filter { it.route != "mylist" || AppSettings.showMyList }
    LaunchedEffect(AppSettings.showMyList, route) {
        if (!AppSettings.showMyList && route == "mylist") goToTab("home")
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (AppSettings.modernUi) {
                // The bar slides away when a page opens over it and slides back when you return.
                AnimatedVisibility(
                    visible = showBar,
                    enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(200)),
                    exit = slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(150))
                ) {
                    FloatingTabBar(tabs = shownTabs, selectedRoute = route, onSelect = { goToTab(it) })
                }
            } else if (showBar) {
                LegacyTabBar(tabs = shownTabs, selectedRoute = route, onSelect = { goToTab(it) })
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            // The default fade is slow (0.7 s); these feel snappier.
            // Modern: tabs cross-fade with a slight zoom, opened pages glide in from the right.
            enterTransition = {
                if (!AppSettings.modernUi) {
                    fadeIn(tween(220))
                } else if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) {
                    fadeIn(tween(260)) + scaleIn(tween(260, easing = FastOutSlowInEasing), initialScale = 0.96f)
                } else {
                    fadeIn(tween(260)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 8 }
                }
            },
            exitTransition = {
                if (!AppSettings.modernUi) {
                    fadeOut(tween(120))
                } else if (initialState.destination.route in tabRoutes && targetState.destination.route in tabRoutes) {
                    fadeOut(tween(140))
                } else {
                    fadeOut(tween(200)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 10 }
                }
            },
            popEnterTransition = {
                if (!AppSettings.modernUi) {
                    fadeIn(tween(220))
                } else {
                    fadeIn(tween(260)) + slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 10 }
                }
            },
            popExitTransition = {
                if (!AppSettings.modernUi) {
                    fadeOut(tween(120))
                } else {
                    fadeOut(tween(200)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { it / 8 }
                }
            }
        ) {
            composable("home") {
                HomeScreen(
                    onOpen = { id -> nav.navigate("details/$id") },
                    onSearch = { goToTab("search") },
                    onGoToDownloads = { goToTab("downloads") },
                    onOpenProfile = { goToTab("profile") }
                )
            }
            composable("search") {
                SearchScreen(onOpen = { id -> nav.navigate("details/$id") })
            }
            composable("mylist") {
                MyListScreen(onOpen = { id -> nav.navigate("details/$id") })
            }
            composable("downloads") {
                DownloadsScreen(onOpenAnime = { id -> nav.navigate("details/$id") })
            }
            composable("profile") {
                ProfileScreen(onOpenDiscord = { nav.navigate("discord") })
            }
            composable("discord") {
                DiscordScreen(onBack = { nav.popBackStack() })
            }
            composable(
                route = "details/{id}",
                arguments = listOf(navArgument("id") { type = NavType.IntType })
            ) { entry ->
                DetailsScreen(
                    id = entry.arguments?.getInt("id") ?: 0,
                    onBack = { nav.popBackStack() },
                    onOpen = { id -> nav.navigate("details/$id") }
                )
            }
        }
    }
}

/**
 * BitChord's floating bar: a rounded pill that hovers above the bottom edge. The lighter
 * highlight is one pill that glides to the picked tab with a little spring, and a tab squishes
 * slightly while it is pressed.
 */
@Composable
private fun FloatingTabBar(tabs: List<Tab>, selectedRoute: String?, onSelect: (String) -> Unit) {
    val palette = MaterialTheme.megu
    val shape = RoundedCornerShape(32.dp)
    BoxWithConstraints(
        Modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(palette.card.copy(alpha = 0.94f))
            .border(0.5.dp, palette.elevated, shape)
            .padding(4.dp)
    ) {
        val slot = maxWidth / tabs.size
        val found = tabs.indexOfFirst { it.route == selectedRoute }
        // While the bar slides away on a page that is not a tab, keep the highlight where it was.
        val last = remember { intArrayOf(0) }
        if (found >= 0) last[0] = found
        val shown = if (found >= 0) found else last[0].coerceIn(0, tabs.size - 1)
        val slide by animateDpAsState(
            targetValue = slot * shown,
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            label = "tabHighlight"
        )
        Box(
            Modifier
                .offset(x = slide)
                .width(slot)
                .height(56.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(palette.elevated)
        )
        Row(Modifier.fillMaxWidth()) {
            tabs.forEachIndexed { i, tab ->
                val on = i == shown
                val tint by animateColorAsState(
                    targetValue = if (on) palette.textPrimary else palette.textSecondary,
                    animationSpec = tween(200),
                    label = "tabTint"
                )
                val source = remember { MutableInteractionSource() }
                val pressed by source.collectIsPressedAsState()
                val press by animateFloatAsState(
                    targetValue = if (pressed) 0.9f else 1f,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "tabPress"
                )
                Box(
                    Modifier
                        .weight(1f)
                        .height(56.dp)
                        .selectable(
                            selected = on,
                            interactionSource = source,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(tab.route) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.graphicsLayer {
                            scaleX = press
                            scaleY = press
                        },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (tab.icon != null) {
                            Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        } else if (tab.iconRes != null) {
                            Icon(painterResource(tab.iconRes), contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
                        }
                        // One line always, and small enough that "Downloads" fits inside the highlight.
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                            color = tint,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.wrapContentWidth(unbounded = true)
                        )
                    }
                }
            }
        }
    }
}

/** The bottom bar the app had before the overhaul (Legacy): a full-width Material bar. */
@Composable
private fun LegacyTabBar(tabs: List<Tab>, selectedRoute: String?, onSelect: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.megu.surface,
        contentColor = MaterialTheme.megu.textPrimary,
        tonalElevation = 0.dp
    ) {
        tabs.forEach { tab ->
            NavigationBarItem(
                selected = selectedRoute == tab.route,
                onClick = { onSelect(tab.route) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.megu.textPrimary,
                    selectedTextColor = MaterialTheme.megu.textPrimary,
                    unselectedIconColor = MaterialTheme.megu.textSecondary,
                    unselectedTextColor = MaterialTheme.megu.textSecondary,
                    indicatorColor = MaterialTheme.megu.accentContainer
                ),
                icon = {
                    if (tab.icon != null) {
                        Icon(tab.icon, contentDescription = tab.label)
                    } else if (tab.iconRes != null) {
                        Icon(painterResource(tab.iconRes), contentDescription = tab.label)
                    }
                },
                label = {
                    // One line always: "Downloads" must not wrap, even with large text.
                    Text(
                        tab.label,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.wrapContentWidth(unbounded = true)
                    )
                }
            )
        }
    }
}
