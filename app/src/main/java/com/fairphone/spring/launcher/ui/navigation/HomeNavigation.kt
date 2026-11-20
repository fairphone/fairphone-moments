/*
 * Copyright (C) 2025 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2025. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.fairphone.spring.launcher.activity.LauncherSettingsActivity
import com.fairphone.spring.launcher.data.model.colors
import com.fairphone.spring.launcher.data.prefs.UsageMode
import com.fairphone.spring.launcher.ui.animations.homeEnterTransition
import com.fairphone.spring.launcher.ui.animations.homeExitTransition
import com.fairphone.spring.launcher.ui.animations.launcherBackground
import com.fairphone.spring.launcher.ui.component.LauncherBackground
import com.fairphone.spring.launcher.ui.component.SystemUiController
import com.fairphone.spring.launcher.ui.screen.home.HomeScreen
import com.fairphone.spring.launcher.ui.screen.home.HomeScreenViewModel
import com.fairphone.spring.launcher.ui.screen.mode.creator.CreateModeScreen
import com.fairphone.spring.launcher.ui.screen.mode.switcher.ModeSwitcherScreen
import com.fairphone.spring.launcher.ui.screen.mode.switcher.ModeSwitcherViewModel
import com.fairphone.spring.launcher.ui.screen.onboarding.OnBoardingScreen
import com.fairphone.spring.launcher.ui.theme.LocalUseDarkTheme
import com.fairphone.spring.launcher.util.FairphoneWebViewScreen
import com.fairphone.spring.launcher.util.MOMENTS_DEMO_URL
import com.fairphone.spring.launcher.util.launchClockApp
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.koin.androidx.compose.koinViewModel

@Serializable
object Home

@Serializable
object ModeSwitcher

@Serializable
object OnBoarding

@Serializable
object ModeCreator

@Serializable
object FairphoneDemoWebView

const val ENTER_EXIT_DURATION = 300
const val FADE_IN_DURATION = 200

@Composable
fun HomeNavigation(
    navController: NavHostController = rememberNavController(),
    drawsOwnBackground: Boolean,
    showEntryAnimation: Boolean,
    isContentVisible: Boolean
) {
    val useDarkTheme = LocalUseDarkTheme.current
    SystemUiController(useDarkIcons = !useDarkTheme)

    NavHost(
        navController = navController,
        startDestination = Home,
        enterTransition = { fadeIn(animationSpec = tween(FADE_IN_DURATION)) },
        exitTransition = { fadeOut(animationSpec = tween(FADE_IN_DURATION)) }
    ) {
        val homeEnterTransition = homeEnterTransition(drawsOwnBackground, showEntryAnimation)
        val homeExitTransition = homeExitTransition(drawsOwnBackground)

        composable<Home> {
            val viewModel: HomeScreenViewModel = koinViewModel()
            val screenState by viewModel.screenState.collectAsStateWithLifecycle()

            // Fallback: the profile can load after the content turned visible; start hidden so
            // the expand-from-top entry still plays (the old 100 ms delay used to hide this).
            val homeVisibleState = remember {
                MutableTransitionState(if (drawsOwnBackground) false else isContentVisible)
            }
            homeVisibleState.targetState = isContentVisible

            if (screenState != null) {
                AnimatedVisibility(
                    visibleState = homeVisibleState,
                    enter = homeEnterTransition,
                    exit = homeExitTransition,
                ) {
                    LauncherBackground(
                        colors = screenState!!.activeProfile.colors(),
                        drawGradient = drawsOwnBackground,
                        modifier = Modifier.launcherBackground(drawsOwnBackground)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                        ) {
                            HomeScreen(
                                isContentVisible = isContentVisible,
                                onModeSwitcherButtonClick = {
                                    if (screenState?.appUsageMode == UsageMode.ON_BOARDING) {
                                        navController.navigate(OnBoarding)
                                    } else {
                                        navController.navigate(ModeSwitcher)
                                    }
                                },
                                onDemoCardClick = {
                                    navController.navigate(FairphoneDemoWebView)
                                },
                                onTimeClick = {
                                    navController.context.launchClockApp()
                                },
                                viewModel = viewModel,
                            )
                        }
                    }
                }
            }
        }


        composable<FairphoneDemoWebView> {
            AnimatedVisibility(
                visible = isContentVisible,
                enter = homeEnterTransition,
                exit = homeExitTransition,
            ) {
                FairphoneWebViewScreen(
                    url = MOMENTS_DEMO_URL,
                    showCloseButton = true,
                    hideHeaderAndFooter = true,
                    disableUrlLoading = true,
                    onBackPressed = { navController.navigateUp() }
                )
            }
        }

        // Create new Mode
        composable<ModeSwitcher> {
            val viewModel: ModeSwitcherViewModel = koinViewModel()
            val screenState by viewModel.screenState.collectAsStateWithLifecycle()
            val context = LocalContext.current
            val coroutineScope = rememberCoroutineScope()

            val homeEnterTransition = homeEnterTransition(drawsOwnBackground, showEntryAnimation)
            val homeExitTransition = homeExitTransition(drawsOwnBackground)

            if (screenState != null) {
                AnimatedVisibility(
                    visible = isContentVisible,
                    enter = homeEnterTransition,
                    exit = homeExitTransition,
                ) {
                    LauncherBackground(
                        colors = screenState!!.activeProfile.colors(),
                        drawGradient = drawsOwnBackground,
                        modifier = Modifier.launcherBackground(drawsOwnBackground)
                    ) {
                        ModeSwitcherScreen(
                            currentLauncherProfile = screenState!!.activeProfile,
                            profiles = screenState!!.profiles,
                            isMaxProfileCountReached = screenState!!.isMaxProfileCountReached,
                            onModeSettingsClick = {
                                viewModel.editActiveProfileSettings(it)
                                LauncherSettingsActivity.start(context)
                            },
                            onModeSelected = {
                                coroutineScope.launch {
                                    viewModel.updateActiveProfile(it)
                                    navController.navigateUp()
                                }
                            },
                            onCancel = {
                                navController.navigateUp()
                            },
                            onCreateMomentClick = {
                                navController.navigate(ModeCreator)
                            }
                        )
                    }
                }
            }
        }

        composable<ModeCreator> {
            val context = LocalContext.current
            AnimatedVisibility(
                visible = isContentVisible,
                enter = homeEnterTransition,
                exit = homeExitTransition,
            ) {
                CreateModeScreen(
                    onCloseModeCreator = {
                        navController.popBackStack()
                    },
                    onModeCreated = {
                        navController.popBackStack()
                        LauncherSettingsActivity.start(context)
                    }
                )
            }
        }

        // Create new Mode
        composable<OnBoarding> {
            AnimatedVisibility(
                visible = isContentVisible,
                enter = homeEnterTransition,
                exit = homeExitTransition,
            ) {
                OnBoardingScreen(
                    onBoardingClose = {
                        navController.navigateUp()
                    }
                )
            }
        }
    }
}