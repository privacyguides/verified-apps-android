// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

package org.privacyguides.verifiedapps

import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDeepLink
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import org.privacyguides.verifiedapps.data.Hashes
import org.privacyguides.verifiedapps.data.InternalDatabaseInfo
import org.privacyguides.verifiedapps.preferences.PreferencesViewModel
import org.privacyguides.verifiedapps.ui.AppListSort
import org.privacyguides.verifiedapps.ui.AppListViewModel
import org.privacyguides.verifiedapps.ui.defaultStatusFilterMask
import org.privacyguides.verifiedapps.ui.BottomNavPage
import org.privacyguides.verifiedapps.ui.CreditsScreen
import org.privacyguides.verifiedapps.ui.MainPagerLayout
import org.privacyguides.verifiedapps.ui.LicenseScreen
import org.privacyguides.verifiedapps.ui.MainTabsScreen
import org.privacyguides.verifiedapps.ui.PrivacyPolicyScreen
import org.privacyguides.verifiedapps.ui.VerifyAppScreen
import org.privacyguides.verifiedapps.ui.VerifyAppViewModel

enum class AppVerifierScreens(@param:StringRes val title: Int) {
    MainTabs(title = R.string.app_name),
    VerifyApp(title = R.string.verify_app),
    License(title = R.string.license),
    PrivacyPolicy(title = R.string.privacy_policy),
    Credits(title = R.string.credits),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppVerifierApp(
    modifier: Modifier,
    verifyAppViewModel: VerifyAppViewModel,
    preferencesViewModel: PreferencesViewModel,
    incomingIntent: Intent,
) {
    val preferencesUiState = preferencesViewModel.uiState.collectAsState()

    val verifyAppUiState = verifyAppViewModel.uiState.collectAsState()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val isActionSend = incomingIntent.action == Intent.ACTION_SEND
    val isActionView = incomingIntent.action == Intent.ACTION_VIEW

    // MainActivity starts the load, so the screen never composes with the previous app's state.
    LaunchedEffect(incomingIntent) {
        if (incomingIntent.apkUri() != null) {
            navController.navigate(AppVerifierScreens.VerifyApp.name) {
                launchSingleTop = true
            }
        }
    }

    val showSystemApps = preferencesUiState.value.showSystemApps

    val appListViewModel: AppListViewModel = viewModel()
    // Plain remember: after a rotation the new composition starts false, so only a real return rescans.
    var stopped by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { stopped = true }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (!stopped) return@LifecycleEventEffect
        stopped = false
        appListViewModel.refresh(
            showSystemApps = showSystemApps,
            selfPackageName = context.packageName,
            getHashesFromPackageInfo = verifyAppViewModel::getHashesFromPackageInfo,
            getInternalDatabaseInfoFromVerificationInfo = verifyAppViewModel::getInternalDatabaseInfoFromVerificationInfo,
        )
        // The app may have been updated or removed meanwhile.
        if (currentRoute == AppVerifierScreens.VerifyApp.name && !verifyAppUiState.value.isApkFile) {
            navController.popBackStack(AppVerifierScreens.MainTabs.name, inclusive = false)
        }
    }

    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { MainPagerLayout.pages.size },
    )

    val openApkFileLauncher =
        rememberLauncherForActivityResult(contract = ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                verifyAppViewModel.setApkVerificationInfoAndInternalDatabaseStatusFromUri(
                    context.contentResolver,
                    uri,
                    context.packageManager,
                )
                navController.navigate(AppVerifierScreens.VerifyApp.name)
            }
        }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var appListSearchActive by rememberSaveable { mutableStateOf(false) }
    var appListSortOrdinal by rememberSaveable { mutableIntStateOf(AppListSort.NAME_ASC.ordinal) }
    var appListStatusFilterMask by rememberSaveable { mutableIntStateOf(defaultStatusFilterMask()) }

    val onAppListTab = pagerState.currentPage == MainPagerLayout.pagerIndexFor(BottomNavPage.AppList)
    val hideBottomBarForSearch =
        currentRoute == AppVerifierScreens.MainTabs.name && onAppListTab && appListSearchActive
    val showMainTabsBottomBar =
        currentRoute == AppVerifierScreens.MainTabs.name && !hideBottomBarForSearch

    fun navigateToTab(page: BottomNavPage) {
        coroutineScope.launch {
            if (currentRoute != AppVerifierScreens.MainTabs.name) {
                navController.popBackStack(AppVerifierScreens.MainTabs.name, inclusive = false)
            }
            pagerState.animateScrollToPage(MainPagerLayout.pagerIndexFor(page))
        }
    }

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute == AppVerifierScreens.MainTabs.name && !hideBottomBarForSearch) {
                NavigationBar {
                    NavigationBarItem(
                        selected = pagerState.currentPage == MainPagerLayout.pagerIndexFor(BottomNavPage.About),
                        onClick = { navigateToTab(BottomNavPage.About) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = stringResource(R.string.about),
                            )
                        },
                        label = { Text(stringResource(R.string.about)) },
                    )
                    NavigationBarItem(
                        selected = pagerState.currentPage == MainPagerLayout.pagerIndexFor(BottomNavPage.AppList),
                        onClick = { navigateToTab(BottomNavPage.AppList) },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.List,
                                contentDescription = stringResource(R.string.app_list),
                            )
                        },
                        label = { Text(stringResource(R.string.app_list)) },
                    )
                    NavigationBarItem(
                        selected = pagerState.currentPage == MainPagerLayout.pagerIndexFor(BottomNavPage.OpenApk),
                        onClick = { navigateToTab(BottomNavPage.OpenApk) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.FileOpen,
                                contentDescription = stringResource(R.string.nav_open_apk),
                            )
                        },
                        label = { Text(stringResource(R.string.nav_open_apk)) },
                    )
                    NavigationBarItem(
                        selected = pagerState.currentPage == MainPagerLayout.pagerIndexFor(BottomNavPage.Settings),
                        onClick = { navigateToTab(BottomNavPage.Settings) },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.settings),
                            )
                        },
                        label = { Text(stringResource(R.string.settings)) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (isActionSend || isActionView) {
                AppVerifierScreens.VerifyApp.name
            } else {
                AppVerifierScreens.MainTabs.name
            },
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (showMainTabsBottomBar) {
                        Modifier.padding(bottom = innerPadding.calculateBottomPadding())
                    } else {
                        Modifier
                    },
                ),
        ) {
            composableWithDefaultSlideTransitions(route = AppVerifierScreens.MainTabs) {
                MainTabsScreen(
                    pagerState = pagerState,
                    searchQuery = searchQuery,
                    sortOrdinal = appListSortOrdinal,
                    onSortOrdinalChange = { appListSortOrdinal = it },
                    statusFilterMask = appListStatusFilterMask,
                    onStatusFilterMaskChange = { appListStatusFilterMask = it },
                    onAppListItemClick = { name, packageName, hashes, icon, internalDatabaseInfo, isSystemApp ->
                        verifyAppViewModel.setAppVerificationInfo(
                            name,
                            packageName,
                            hashes,
                            internalDatabaseInfo,
                            isSystemApp = isSystemApp,
                        )
                        verifyAppViewModel.setAppIcon(icon)
                        navController.navigate(AppVerifierScreens.VerifyApp.name)
                    },
                    onQueryChange = { searchQuery = it },
                    onSearch = { },
                    onSearchActiveChange = { appListSearchActive = it },
                    getHashesFromPackageInfo = { verifyAppViewModel.getHashesFromPackageInfo(it) },
                    getInternalDatabaseInfoFromVerificationInfo = {
                        verifyAppViewModel.getInternalDatabaseInfoFromVerificationInfo(it)
                    },
                    showSystemApps = showSystemApps,
                    appListViewModel = appListViewModel,
                    onOpenApkFile = {
                        openApkFileLauncher.launch(
                            arrayOf("application/vnd.android.package-archive"),
                        )
                    },
                    preferencesViewModel = preferencesViewModel,
                    onOpenAppListClicked = { navigateToTab(BottomNavPage.AppList) },
                    onLicenseIconButtonClicked = {
                        navController.navigate(AppVerifierScreens.License.name)
                    },
                    onPrivacyPolicyIconButtonClicked = {
                        navController.navigate(AppVerifierScreens.PrivacyPolicy.name)
                    },
                    onCreditsIconButtonClicked = {
                        navController.navigate(AppVerifierScreens.Credits.name)
                    },
                )
            }
            composableWithDefaultSlideTransitions(route = AppVerifierScreens.VerifyApp) {
                // Opened by Share or "Open with", this screen is the whole back stack: go to the tabs instead.
                val navigateUpOrToTabs: () -> Unit = {
                    if (navController.previousBackStackEntry != null) {
                        navController.navigateUp()
                    } else {
                        navController.navigate(AppVerifierScreens.MainTabs.name) {
                            popUpTo(AppVerifierScreens.VerifyApp.name) { inclusive = true }
                        }
                    }
                }
                VerifyAppScreen(
                    onNavigateUp = navigateUpOrToTabs,
                    verifyAppUiState.value.icon,
                    verifyAppUiState.value.name,
                    verifyAppUiState.value.packageName,
                    verifyAppUiState.value.hashes,
                    navigateUpOrToTabs,
                    verifyAppUiState.value.internalDatabaseInfo,
                    verifyAppUiState.value.apkFailedToParse,
                    preferencesUiState.value.showHasMultipleSigners,
                    preferencesUiState.value.showSharingTools,
                    preferencesUiState.value.alwaysShowGitHubSubmit,
                    preferencesUiState.value.showCodebergSubmit,
                    verifyAppUiState.value.isSystemApp,
                )
            }
            composableWithDefaultSlideTransitions(route = AppVerifierScreens.License) {
                LicenseScreen(onNavigateUp = { navController.navigateUp() })
            }
            composableWithDefaultSlideTransitions(route = AppVerifierScreens.PrivacyPolicy) {
                PrivacyPolicyScreen(onNavigateUp = { navController.navigateUp() })
            }
            composableWithDefaultSlideTransitions(route = AppVerifierScreens.Credits) {
                CreditsScreen(onNavigateUp = { navController.navigateUp() })
            }
        }
    }
}

/** The APK a Share or "Open with" intent carries, if any. */
fun Intent.apkUri(): Uri? = when (action) {
    Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(this, Intent.EXTRA_STREAM, Uri::class.java)
    Intent.ACTION_VIEW -> data
    else -> null
}

fun getStateDestinationRoute(state: NavBackStackEntry): AppVerifierScreens? {
    state.destination.route?.let { return AppVerifierScreens.valueOf(it) }
    return null
}

fun getEnterTransition(
    initialState: NavBackStackEntry,
    targetState: NavBackStackEntry,
): EnterTransition {
    val initialNavBarRoute = getStateDestinationRoute(initialState)
    val targetNavBarRoute = getStateDestinationRoute(targetState)

    return if ((initialNavBarRoute != null) && (targetNavBarRoute != null)) {
        slideIn {
            IntOffset(
                if (initialNavBarRoute.ordinal > targetNavBarRoute.ordinal) {
                    -it.width
                } else {
                    it.width
                }, 0
            )
        } + fadeIn()
    } else {
        EnterTransition.None
    }
}

fun getExitTransition(
    initialState: NavBackStackEntry,
    targetState: NavBackStackEntry,
): ExitTransition {
    val initialNavBarRoute = getStateDestinationRoute(initialState)
    val targetNavBarRoute = getStateDestinationRoute(targetState)

    return if ((initialNavBarRoute != null) && (targetNavBarRoute != null)) {
        slideOut {
            IntOffset(
                if (initialNavBarRoute.ordinal > targetNavBarRoute.ordinal) {
                    it.width
                } else {
                    -it.width
                }, 0
            )
        } + fadeOut()
    } else {
        ExitTransition.None
    }
}

fun NavGraphBuilder.composableWithDefaultSlideTransitions(
    route: AppVerifierScreens,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    enterTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    exitTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    popEnterTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = enterTransition,
    popExitTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = exitTransition,
    sizeTransform: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> SizeTransform?)? = null,
    content: @Composable (AnimatedContentScope.(NavBackStackEntry) -> Unit),
) {
    composable(route.name, arguments, deepLinks, if (enterTransition == null) {
        {
            getEnterTransition(initialState, targetState)
        }
    } else {
        null
    }, if (exitTransition == null) {
        {
            getExitTransition(initialState, targetState)
        }
    } else {
        null
    }, if (popEnterTransition == null) {
        {
            getEnterTransition(initialState, targetState)
        }
    } else {
        null
    }, if (popExitTransition == null) {
        {
            getExitTransition(initialState, targetState)
        }
    } else {
        null
    }, sizeTransform, content)
}

fun NavGraphBuilder.navigationWithDefaultSlideTransitions(
    startDestination: String,
    route: AppVerifierScreens,
    arguments: List<NamedNavArgument> = emptyList(),
    deepLinks: List<NavDeepLink> = emptyList(),
    enterTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = null,
    exitTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = null,
    popEnterTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition?)? = enterTransition,
    popExitTransition: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition?)? = exitTransition,
    sizeTransform: (@JvmSuppressWildcards AnimatedContentTransitionScope<NavBackStackEntry>.() -> SizeTransform?)? = null,
    builder: NavGraphBuilder.() -> Unit,
) {
    navigation(startDestination, route.name, arguments, deepLinks, if (enterTransition == null) {
        {
            getEnterTransition(initialState, targetState)
        }
    } else {
        null
    }, if (exitTransition == null) {
        {
            getExitTransition(initialState, targetState)
        }
    } else {
        null
    }, if (popEnterTransition == null) {
        {
            getEnterTransition(initialState, targetState)
        }
    } else {
        null
    }, if (popExitTransition == null) {
        {
            getExitTransition(initialState, targetState)
        }
    } else {
        null
    }, sizeTransform, builder)
}
