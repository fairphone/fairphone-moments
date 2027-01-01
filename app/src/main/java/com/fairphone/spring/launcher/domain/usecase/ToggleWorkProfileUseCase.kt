/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.domain.usecase

import com.fairphone.spring.launcher.data.repository.LauncherProfileRepository
import com.fairphone.spring.launcher.domain.usecase.base.UseCase
import com.fairphone.spring.launcher.util.WorkProfileManager
import kotlinx.coroutines.flow.firstOrNull

/**
 * [UseCase] to apply the work profile setting of the active profile when Moments is turned on,
 * and to restore the work profile when Moments is turned off.
 */
class ToggleWorkProfileUseCase(
    private val workProfileManager: WorkProfileManager,
    private val profileRepository: LauncherProfileRepository,
) : UseCase<Boolean, Unit>() {

    override suspend fun execute(params: Boolean): Result<Unit> {
        val shouldPause = params &&
                profileRepository.getActiveProfile().firstOrNull()?.pauseWorkProfileEnabled == true

        if (shouldPause) {
            workProfileManager.pauseWorkProfile()
        } else {
            workProfileManager.resumeWorkProfile()
        }
        return Result.success(Unit)
    }
}
