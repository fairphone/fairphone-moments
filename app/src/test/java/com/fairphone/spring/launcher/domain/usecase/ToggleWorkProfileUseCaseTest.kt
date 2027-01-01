/*
 * Copyright (C) 2026 FairPhone B.V.
 *
 * SPDX-FileCopyrightText: 2026. FairPhone B.V.
 *
 * SPDX-License-Identifier: EUPL-1.2
 */

package com.fairphone.spring.launcher.domain.usecase

import com.fairphone.spring.launcher.data.model.protos.launcherProfile
import com.fairphone.spring.launcher.data.repository.LauncherProfileRepository
import com.fairphone.spring.launcher.util.WorkProfileManager
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class ToggleWorkProfileUseCaseTest {

    private val workProfileManager: WorkProfileManager = mock()
    private val repository: LauncherProfileRepository = mock()
    private val useCase = ToggleWorkProfileUseCase(workProfileManager, repository)

    private fun givenActiveProfile(pauseWork: Boolean) {
        whenever(repository.getActiveProfile())
            .thenReturn(flowOf(launcherProfile { pauseWorkProfileEnabled = pauseWork }))
    }

    @Test
    fun `turning on pauses work when the moment asks for it`() = runTest {
        givenActiveProfile(pauseWork = true)
        useCase.execute(true)
        verify(workProfileManager).pauseWorkProfile()
        verify(workProfileManager, never()).resumeWorkProfile()
    }

    @Test
    fun `switching to a moment without the setting resumes work`() = runTest {
        givenActiveProfile(pauseWork = false)
        useCase.execute(true)
        verify(workProfileManager).resumeWorkProfile()
        verify(workProfileManager, never()).pauseWorkProfile()
    }

    @Test
    fun `turning off resumes work`() = runTest {
        givenActiveProfile(pauseWork = true)
        useCase.execute(false)
        verify(workProfileManager).resumeWorkProfile()
        verify(workProfileManager, never()).pauseWorkProfile()
    }
}
