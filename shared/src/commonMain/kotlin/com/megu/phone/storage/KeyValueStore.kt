package com.megu.phone.storage

/**
 * Small persistent key-value storage, shaped like (and only as big as) what the app used
 * SharedPreferences for: strings, numbers, booleans and string sets, read one key at a time and
 * changed in batches.
 *
 * Android keeps its existing SharedPreferences files behind this (same file names, so installed
 * phones keep their data); desktop keeps a JSON file per store (see JsonFileStore).
 *
 * Reads are cheap and may happen on any thread. A value that is missing, or stored as another type,
 * reads as the default you pass.
 */
interface KeyValueStore {
    fun getString(key: String, default: String?): String?
    fun getLong(key: String, default: Long): Long
    fun getInt(key: String, default: Int): Int
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getStringSet(key: String, default: Set<String>?): Set<String>?
    fun contains(key: String): Boolean

    /** Starts a batch of changes. Nothing changes until [StoreEditor.apply]. */
    fun edit(): StoreEditor
}

/** A batch of changes to one [KeyValueStore], like SharedPreferences.Editor. */
interface StoreEditor {
    /** A null value removes the key. */
    fun putString(key: String, value: String?): StoreEditor
    fun putLong(key: String, value: Long): StoreEditor
    fun putInt(key: String, value: Int): StoreEditor
    fun putBoolean(key: String, value: Boolean): StoreEditor

    /** A null value removes the key. */
    fun putStringSet(key: String, value: Set<String>?): StoreEditor
    fun remove(key: String): StoreEditor

    /** Removes everything. Like SharedPreferences, this happens before the puts of the same batch. */
    fun clear(): StoreEditor

    /** Makes the changes visible to readers and saves them. The batch is applied as a whole. */
    fun apply()
}

/** Opens the stores by name. The same name always gives the same store. */
fun interface StoreFactory {
    fun open(name: String): KeyValueStore
}

/** The store names the app has always used. On Android these are the SharedPreferences file names. */
object StoreNames {
    const val ACCOUNT = "megu_account"
    const val SETTINGS = "megu_settings"
    const val LIBRARY = "megu_library"
    const val PROGRESS = "megu_progress"
    const val SYNC = "megu_sync"
}
