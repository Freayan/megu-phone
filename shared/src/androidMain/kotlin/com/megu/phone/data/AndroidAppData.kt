package com.megu.phone.data

import android.content.Context
import com.megu.phone.storage.SharedPreferencesStores

/**
 * Starts the data layer on Android: the saved data (from the existing SharedPreferences files)
 * and Downloads, which only exists on the phone. Both the main screen and the player call this
 * first, because the player can be opened without the main screen. Calling it again is harmless.
 */
object AndroidAppData {
    private var stores: SharedPreferencesStores? = null

    @Synchronized
    fun init(context: Context) {
        val s = stores ?: SharedPreferencesStores(context).also { stores = it }
        Progress.init(s)
        Downloads.init(context)
    }
}
