package com.megu.phone.storage

/**
 * A [KeyValueStore] that keeps everything in a map, safe to use from several threads.
 *
 * Values are held as String, Long, Boolean or Set<String> (ints are kept as longs). Subclasses that
 * want the data to survive override [persist].
 *
 * Every change goes through one lock, and [persist] runs inside it, so saves reach the disk in the
 * same order the changes were made and a reader never sees half a batch.
 */
open class MapStore(initial: Map<String, Any> = emptyMap()) : KeyValueStore {
    private val lock = Any()
    private val values = LinkedHashMap<String, Any>(initial)

    /**
     * Called with a copy of everything after each applied batch. The default keeps nothing.
     * Must not throw for an ordinary failure to save (log it): a failed save must not crash the app.
     */
    protected open fun persist(snapshot: Map<String, Any>) {}

    /** A copy of everything stored, for tests and for saving. */
    fun snapshot(): Map<String, Any> = synchronized(lock) { copyOfValues() }

    private fun copyOfValues(): Map<String, Any> {
        val copy = LinkedHashMap<String, Any>(values.size)
        for ((k, v) in values) copy[k] = if (v is Set<*>) LinkedHashSet(v) else v
        return copy
    }

    override fun getString(key: String, default: String?): String? =
        synchronized(lock) { values[key] as? String } ?: default

    override fun getLong(key: String, default: Long): Long =
        synchronized(lock) { (values[key] as? Number)?.toLong() } ?: default

    override fun getInt(key: String, default: Int): Int =
        synchronized(lock) { (values[key] as? Number)?.toInt() } ?: default

    override fun getBoolean(key: String, default: Boolean): Boolean =
        synchronized(lock) { values[key] as? Boolean } ?: default

    override fun getStringSet(key: String, default: Set<String>?): Set<String>? {
        val stored = synchronized(lock) {
            val v = values[key]
            if (v is Set<*>) {
                val strings = v.filterIsInstance<String>()
                if (strings.size == v.size) LinkedHashSet(strings) else null
            } else {
                null
            }
        }
        return stored ?: default
    }

    override fun contains(key: String): Boolean = synchronized(lock) { values.containsKey(key) }

    override fun edit(): StoreEditor = Editor()

    private inner class Editor : StoreEditor {
        private val changes = ArrayList<(MutableMap<String, Any>) -> Unit>()
        private var clearFirst = false

        override fun putString(key: String, value: String?): StoreEditor {
            changes.add { m ->
                if (value == null) {
                    m.remove(key)
                } else {
                    m[key] = value
                }
            }
            return this
        }

        override fun putLong(key: String, value: Long): StoreEditor {
            changes.add { m -> m[key] = value }
            return this
        }

        override fun putInt(key: String, value: Int): StoreEditor {
            changes.add { m -> m[key] = value.toLong() }
            return this
        }

        override fun putBoolean(key: String, value: Boolean): StoreEditor {
            changes.add { m -> m[key] = value }
            return this
        }

        override fun putStringSet(key: String, value: Set<String>?): StoreEditor {
            val copy = value?.let { LinkedHashSet(it) }
            changes.add { m ->
                if (copy == null) {
                    m.remove(key)
                } else {
                    m[key] = LinkedHashSet(copy)
                }
            }
            return this
        }

        override fun remove(key: String): StoreEditor {
            changes.add { m -> m.remove(key) }
            return this
        }

        override fun clear(): StoreEditor {
            clearFirst = true
            return this
        }

        override fun apply() {
            if (!clearFirst && changes.isEmpty()) return
            synchronized(lock) {
                if (clearFirst) values.clear()
                for (change in changes) change(values)
                persist(copyOfValues())
            }
        }
    }
}

/** A store that lives only as long as the process. For tests, and as a fallback. */
class InMemoryStore(initial: Map<String, Any> = emptyMap()) : MapStore(initial)

/** Hands out [InMemoryStore]s by name. */
class InMemoryStores : StoreFactory {
    private val stores = HashMap<String, KeyValueStore>()

    @Synchronized
    override fun open(name: String): KeyValueStore = stores.getOrPut(name) { InMemoryStore() }
}
