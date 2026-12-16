package com.megu.phone.storage

import java.io.File
import java.nio.file.Files
import kotlin.concurrent.thread
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class StoreTest {
    private lateinit var dir: File

    @BeforeTest
    fun makeDir() {
        dir = Files.createTempDirectory("megu-store-test").toFile()
    }

    @AfterTest
    fun removeDir() {
        dir.deleteRecursively()
    }

    private fun file(name: String = "megu_test.json") = File(dir, name)

    @Test
    fun readsGiveTheDefaultForMissingKeysAndWrongTypes() {
        val s = InMemoryStore()
        assertNull(s.getString("a", null))
        assertEquals("d", s.getString("a", "d"))
        assertEquals(5L, s.getLong("a", 5L))
        assertEquals(6, s.getInt("a", 6))
        assertTrue(s.getBoolean("a", true))
        assertEquals(setOf("x"), s.getStringSet("a", setOf("x")))
        assertFalse(s.contains("a"))

        s.edit().putString("a", "text").apply()
        assertEquals(5L, s.getLong("a", 5L))
        assertTrue(s.getBoolean("a", true))
        assertNull(s.getStringSet("a", null))
        assertTrue(s.contains("a"))
    }

    @Test
    fun aBatchChangesEverythingAtOnceAndNullRemoves() {
        val s = InMemoryStore()
        s.edit().putString("s", "v").putLong("l", 1700000000000L).putInt("i", 3)
            .putBoolean("b", true).putStringSet("set", setOf("1", "2")).apply()
        assertEquals("v", s.getString("s", null))
        assertEquals(1700000000000L, s.getLong("l", 0L))
        assertEquals(3, s.getInt("i", 0))
        assertEquals(3L, s.getLong("i", 0L))
        assertTrue(s.getBoolean("b", false))
        assertEquals(setOf("1", "2"), s.getStringSet("set", null))

        s.edit().putString("s", null).remove("l").putStringSet("set", null).apply()
        assertFalse(s.contains("s"))
        assertFalse(s.contains("l"))
        assertFalse(s.contains("set"))
        assertEquals(3, s.getInt("i", 0))
    }

    @Test
    fun nothingChangesUntilApply() {
        val s = InMemoryStore()
        val e = s.edit().putString("a", "1")
        assertFalse(s.contains("a"))
        e.apply()
        assertTrue(s.contains("a"))
    }

    @Test
    fun clearHappensBeforeThePutsOfTheSameBatch() {
        val s = InMemoryStore()
        s.edit().putString("old", "1").putString("keep", "1").apply()
        s.edit().putString("new", "2").clear().apply()
        assertFalse(s.contains("old"))
        assertFalse(s.contains("keep"))
        assertEquals("2", s.getString("new", null))
        s.edit().clear().apply()
        assertTrue(s.snapshot().isEmpty())
    }

    @Test
    fun aReturnedSetCanNotChangeTheStore() {
        val s = InMemoryStore()
        val mine = mutableSetOf("a")
        s.edit().putStringSet("set", mine).apply()
        mine.add("b")
        val returned = s.getStringSet("set", null) as MutableSet<String>
        returned.add("c")
        assertEquals(setOf("a"), s.getStringSet("set", null))
    }

    @Test
    fun valuesSurviveClosingAndReopeningTheFile() {
        val f = file()
        val a = JsonFileStore.open(f)
        assertFalse(f.exists())
        a.edit().putString("access", "tok/en+1==").putLong("expires", 1700000000000L).putInt("quality", 720)
            .putBoolean("amoled", true).putStringSet("list", setOf("1", "22", "333")).apply()
        assertTrue(f.isFile)

        val b = JsonFileStore.open(f)
        assertEquals("tok/en+1==", b.getString("access", null))
        assertEquals(1700000000000L, b.getLong("expires", 0L))
        assertEquals(720, b.getInt("quality", 0))
        assertTrue(b.getBoolean("amoled", false))
        assertEquals(setOf("1", "22", "333"), b.getStringSet("list", null))
    }

    @Test
    fun textWithQuotesNewlinesAndUnicodeSurvives() {
        val f = file()
        val tricky = "a \"quoted\" line\nsecond\tline \\ back / slash \u00e9\u3042\uD83D\uDE00"
        JsonFileStore.open(f).edit().putString("t", tricky).apply()
        assertEquals(tricky, JsonFileStore.open(f).getString("t", null))
    }

    @Test
    fun anEmptyStringSetStaysAnEmptySet() {
        val f = file()
        JsonFileStore.open(f).edit().putStringSet("list", emptySet()).apply()
        assertEquals(emptySet<String>(), JsonFileStore.open(f).getStringSet("list", setOf("default")))
    }

    @Test
    fun noTemporaryFileIsLeftBehind() {
        val f = file()
        val s = JsonFileStore.open(f)
        repeat(5) { s.edit().putInt("n", it).apply() }
        assertEquals(listOf(f.name), dir.list()!!.toList())
    }

    @Test
    fun aFileThatIsNotJsonIsKeptAsideAndTheStoreStartsEmpty() {
        val f = file()
        f.writeText("{ this is not json")
        val s = JsonFileStore.open(f)
        assertFalse(s.contains("anything"))
        val names = dir.list()!!.toList()
        assertTrue(names.any { it.startsWith("megu_test.json.corrupt-") }, names.toString())
        assertFalse(f.exists())
        // The store works afterwards.
        s.edit().putString("a", "1").apply()
        assertEquals("1", JsonFileStore.open(f).getString("a", null))
    }

    @Test
    fun aFileInAnotherFormatIsKeptAsideToo() {
        val f = file()
        f.writeText("""{"format":2,"values":{"a":"1"}}""")
        val s = JsonFileStore.open(f)
        assertFalse(s.contains("a"))
        assertTrue(dir.list()!!.any { it.contains(".corrupt-") })
    }

    @Test
    fun theFolderIsCreatedOnFirstSave() {
        val f = File(File(dir, "deeper"), "megu_test.json")
        val s = JsonFileStore.open(f)
        s.edit().putString("a", "1").apply()
        assertEquals("1", JsonFileStore.open(f).getString("a", null))
    }

    @Test
    fun manyThreadsWritingAtOnceLoseNothing() {
        val f = file()
        val s = JsonFileStore.open(f)
        val workers = (0 until 6).map { t ->
            thread {
                for (i in 0 until 40) s.edit().putInt("t$t-$i", i).apply()
            }
        }
        workers.forEach { it.join() }
        val back = JsonFileStore.open(f)
        for (t in 0 until 6) for (i in 0 until 40) {
            assertEquals(i, back.getInt("t$t-$i", -1), "t$t-$i")
        }
    }

    @Test
    fun theFactoryGivesTheSameStoreForTheSameName() {
        val stores = JsonFileStores(dir)
        val a = stores.open("megu_library")
        assertSame(a, stores.open("megu_library"))
        a.edit().putString("mylist:default", "[]").apply()
        assertTrue(File(dir, "megu_library.json").isFile)
        assertEquals("[]", JsonFileStores(dir).open("megu_library").getString("mylist:default", null))
    }
}
