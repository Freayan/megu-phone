package com.megu.phone.data

import com.megu.phone.platform.defaultAppDataDir
import com.megu.phone.storage.JsonFileStores

/** Initializes the shared data layer using the user's desktop app-data folder. */
object DesktopAppData {
    private var stores: JsonFileStores? = null

    @Synchronized
    fun init() {
        val factory = stores ?: JsonFileStores(defaultAppDataDir()).also { stores = it }
        Progress.init(factory)
    }
}
