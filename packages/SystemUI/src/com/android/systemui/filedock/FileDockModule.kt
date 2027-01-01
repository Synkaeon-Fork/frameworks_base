/*
 * Copyright (C) 2026 Lunaris AOSP
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.filedock

import com.android.systemui.CoreStartable
import com.android.systemui.filedock.ui.FileDockManager
import dagger.Binds
import dagger.Module
import dagger.multibindings.ClassKey
import dagger.multibindings.IntoMap

@Module
abstract class FileDockModule {
    @Binds
    @IntoMap
    @ClassKey(FileDockManager::class)
    abstract fun bindFileDockManager(manager: FileDockManager): CoreStartable
}
