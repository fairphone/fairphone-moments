/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.util

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.LauncherUserInfo
import android.content.pm.PackageManager
import android.os.UserHandle
import android.os.UserManager
import com.fairphone.spring.launcher.data.prefs.AppPrefs
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkProfileManagerTest {

    private val personal: UserHandle = mock()
    private val work: UserHandle = mock()

    private val userManager: UserManager = mock()
    private val launcherApps: LauncherApps = mock()
    private val appPrefs: AppPrefs = mock()
    private val context: Context = mock()
    private lateinit var manager: WorkProfileManagerImpl

    @Before
    fun setUp() {
        val personalInfo = userInfo("android.os.usertype.full.SYSTEM")
        val workInfo = userInfo(UserManager.USER_TYPE_PROFILE_MANAGED)
        whenever(context.getSystemService(UserManager::class.java)).thenReturn(userManager)
        whenever(context.getSystemService(LauncherApps::class.java)).thenReturn(launcherApps)
        whenever(userManager.userProfiles).thenReturn(listOf(personal, work))
        whenever(launcherApps.getLauncherUserInfo(personal)).thenReturn(personalInfo)
        whenever(launcherApps.getLauncherUserInfo(work)).thenReturn(workInfo)
        whenever(userManager.requestQuietModeEnabled(any(), any<UserHandle>())).thenReturn(true)
        manager = WorkProfileManagerImpl(context, appPrefs)
    }

    private fun userInfo(type: String): LauncherUserInfo = mock { on { userType } doReturn type }

    @Test
    fun `pause only pauses the work profile and remembers it`() = runTest {
        manager.pauseWorkProfile()

        verify(userManager).requestQuietModeEnabled(true, work)
        verify(userManager, never()).requestQuietModeEnabled(true, personal)
        verify(appPrefs).setWorkProfilePausedByMoment(true)
    }

    @Test
    fun `pause leaves a work profile paused by the user untouched`() = runTest {
        whenever(userManager.isQuietModeEnabled(work)).thenReturn(true)

        manager.pauseWorkProfile()

        verify(userManager, never()).requestQuietModeEnabled(any(), any<UserHandle>())
        verify(appPrefs, never()).setWorkProfilePausedByMoment(any())
    }

    @Test
    fun `pause without permission does not crash nor remember the pause`() = runTest {
        doThrow(SecurityException()).whenever(userManager).requestQuietModeEnabled(true, work)

        manager.pauseWorkProfile()

        verify(appPrefs, never()).setWorkProfilePausedByMoment(any())
    }

    @Test
    fun `resume restores a work profile paused by a moment`() = runTest {
        whenever(userManager.isQuietModeEnabled(work)).thenReturn(true)
        whenever(appPrefs.isWorkProfilePausedByMoment()).thenReturn(true)

        manager.resumeWorkProfile()

        verify(userManager).requestQuietModeEnabled(false, work)
        verify(appPrefs).setWorkProfilePausedByMoment(false)
    }

    @Test
    fun `resume ignores a work profile paused by the user`() = runTest {
        whenever(userManager.isQuietModeEnabled(work)).thenReturn(true)
        whenever(appPrefs.isWorkProfilePausedByMoment()).thenReturn(false)

        manager.resumeWorkProfile()

        verify(userManager, never()).requestQuietModeEnabled(any(), any<UserHandle>())
    }

    @Test
    fun `setting is available only with the permission and a work profile`() {
        whenever(context.checkSelfPermission(WorkProfileManagerImpl.PERMISSION_MODIFY_QUIET_MODE))
            .thenReturn(PackageManager.PERMISSION_DENIED)
        assertFalse(manager.canPauseWorkProfile())

        whenever(context.checkSelfPermission(WorkProfileManagerImpl.PERMISSION_MODIFY_QUIET_MODE))
            .thenReturn(PackageManager.PERMISSION_GRANTED)
        assertTrue(manager.canPauseWorkProfile())

        whenever(userManager.userProfiles).thenReturn(listOf(personal))
        assertFalse(manager.canPauseWorkProfile())
    }
}
