package com.megu.phone.storage

import android.content.Context
import android.content.SharedPreferences

/**
 * The phone's existing SharedPreferences files, opened by name as [KeyValueStore]s. The file names
 * are the ones the app has always used (see [StoreNames]), so an installed phone keeps its data.
 */
class SharedPreferencesStores(context: Context) : StoreFactory {
    private val appContext: Context = context.applicationContext ?: context
    private val stores = HashMap<String, KeyValueStore>()

    @Synchronized
    override fun open(name: String): KeyValueStore =
        stores.getOrPut(name) {
            SharedPreferencesStore(appContext.getSharedPreferences(name, Context.MODE_PRIVATE))
        }
}

/**
 * A [KeyValueStore] on top of one [SharedPreferences] file. Every call goes straight to
 * SharedPreferences with the same key and the same type, so what is written is what the app wrote
 * before this wrapper existed.
 *
 * SharedPreferences throws ClassCastException when a key holds another type than the one asked
 * for; here that reads as the default, like [KeyValueStore] says.
 */
class SharedPreferencesStore(private val prefs: SharedPreferences) : KeyValueStore {

    override fun getString(key: String, default: String?): String? =
        try {
            prefs.getString(key, default)
        } catch (e: ClassCastException) {
            default
        }

    override fun getLong(key: String, default: Long): Long =
        try {
            prefs.getLong(key, default)
        } catch (e: ClassCastException) {
            default
        }

    override fun getInt(key: String, default: Int): Int =
        try {
            prefs.getInt(key, default)
        } catch (e: ClassCastException) {
            default
        }

    override fun getBoolean(key: String, default: Boolean): Boolean =
        try {
            prefs.getBoolean(key, default)
        } catch (e: ClassCastException) {
            default
        }

    override fun getStringSet(key: String, default: Set<String>?): Set<String>? =
        try {
            // SharedPreferences says never to change the set it hands out, so give a copy.
            prefs.getStringSet(key, default)?.let { HashSet<String>(it) }
        } catch (e: ClassCastException) {
            default
        }

    override fun contains(key: String): Boolean = prefs.contains(key)

    override fun edit(): StoreEditor = Editor(prefs.edit())

    private class Editor(private val editor: SharedPreferences.Editor) : StoreEditor {
        override fun putString(key: String, value: String?): StoreEditor {
            editor.putString(key, value)
            return this
        }

        override fun putLong(key: String, value: Long): StoreEditor {
            editor.putLong(key, value)
            return this
        }

        override fun putInt(key: String, value: Int): StoreEditor {
            editor.putInt(key, value)
            return this
        }

        override fun putBoolean(key: String, value: Boolean): StoreEditor {
            editor.putBoolean(key, value)
            return this
        }

        override fun putStringSet(key: String, value: Set<String>?): StoreEditor {
            editor.putStringSet(key, value?.let { HashSet<String>(it) })
            return this
        }

        override fun remove(key: String): StoreEditor {
            editor.remove(key)
            return this
        }

        override fun clear(): StoreEditor {
            editor.clear()
            return this
        }

        override fun apply() {
            editor.apply()
        }
    }
}
