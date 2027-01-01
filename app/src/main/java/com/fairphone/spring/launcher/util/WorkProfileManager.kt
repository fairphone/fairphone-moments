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
import android.content.pm.PackageManager
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import com.fairphone.spring.launcher.data.prefs.AppPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

interface WorkProfileManager {
    /**
     * @return True if there is a work profile on the device and the app is allowed to pause it.
     */
    fun canPauseWorkProfile(): Boolean

    /**
     * Pauses the work profile. Does nothing if it is already paused.
     */
    suspend fun pauseWorkProfile()

    /**
     * Resumes the work profile, only if it was paused by [pauseWorkProfile].
     * The system may ask the user for their credentials.
     */
    suspend fun resumeWorkProfile()
}

/**
 * Pauses and resumes the work profile using the system quiet mode.
 */
class WorkProfileManagerImpl(
    private val context: Context,
    private val appPrefs: AppPrefs,
) : WorkProfileManager {
    companion object {
        const val LOG_TAG = "WorkProfileManager"

        // Not exposed in the public Manifest.permission class
        const val PERMISSION_MODIFY_QUIET_MODE = "android.permission.MODIFY_QUIET_MODE"
    }

    private val userManager = context.getSystemService(UserManager::class.java)
    private val launcherApps = context.getSystemService(LauncherApps::class.java)

    // Prevents a quick on/off of the switch from interleaving a pause and a resume
    private val mutex = Mutex()

    override fun canPauseWorkProfile(): Boolean =
        context.checkSelfPermission(PERMISSION_MODIFY_QUIET_MODE) ==
                PackageManager.PERMISSION_GRANTED && getWorkProfiles().isNotEmpty()

    override suspend fun pauseWorkProfile() = runExclusively {
        val runningProfiles = getWorkProfiles().filterNot { userManager.isQuietModeEnabled(it) }
        if (runningProfiles.isEmpty()) return@runExclusively

        val results = runningProfiles.map { requestQuietMode(enable = true, profile = it) }
        if (results.any { it }) {
            appPrefs.setWorkProfilePausedByMoment(true)
        }
    }

    override suspend fun resumeWorkProfile() = runExclusively {
        if (!appPrefs.isWorkProfilePausedByMoment()) return@runExclusively

        getWorkProfiles()
            .filter { userManager.isQuietModeEnabled(it) }
            .forEach { requestQuietMode(enable = false, profile = it) }
        appPrefs.setWorkProfilePausedByMoment(false)
    }

    /**
     * Not cancellable, so the saved state always matches what was requested to the system.
     */
    private suspend fun runExclusively(block: suspend () -> Unit) =
        withContext(NonCancellable + Dispatchers.IO) {
            mutex.withLock { block() }
        }

    private fun getWorkProfiles(): List<UserHandle> = userManager.userProfiles.filter { profile ->
        try {
            launcherApps.getLauncherUserInfo(profile)?.userType ==
                    UserManager.USER_TYPE_PROFILE_MANAGED
        } catch (e: Exception) {
            Log.w(LOG_TAG, "Failed to read the profile type", e)
            false
        }
    }

    private fun requestQuietMode(enable: Boolean, profile: UserHandle): Boolean = try {
        userManager.requestQuietModeEnabled(enable, profile)
    } catch (e: Exception) {
        Log.e(
            LOG_TAG,
            "Failed to change quiet mode. App may need MODIFY_QUIET_MODE permission.",
            e
        )
        false
    }
}
