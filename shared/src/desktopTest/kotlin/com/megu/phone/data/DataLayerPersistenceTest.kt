package com.megu.phone.data

import com.megu.phone.storage.JsonFileStores
import com.megu.phone.storage.StoreNames
import java.io.File
import java.nio.file.Files
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DataLayerPersistenceTest {
    @Test
    fun dataAndSettingsAreSavedInJsonStores() {
        val dir = Files.createTempDirectory("megu-data-test").toFile()
        try {
            val stores = JsonFileStores(dir)
            Progress.init(stores)
            AppSettings.changeAmoled(true)
            AppSettings.changeTheme("test-theme")
            MyList.importRemote(listOf(SavedAnime(752, "Example", "cover", 88, "TV", 123L)), emptySet())
            SearchHistory.add("offline query")
            Progress.setWatched(752, 2, true)

            val reopened = JsonFileStores(dir)
            assertTrue(reopened.open(StoreNames.SETTINGS).getBoolean("amoled", false))
            assertEquals("test-theme", reopened.open(StoreNames.SETTINGS).getString("theme", null))
            assertTrue(reopened.open(StoreNames.PROGRESS).getBoolean("done:default:752:2", false))
            assertTrue(reopened.open(StoreNames.LIBRARY).getString("mylist:default", null)!!.contains("Example"))
            assertTrue(reopened.open(StoreNames.LIBRARY).getString("searches:default", null)!!.contains("offline query"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun loadFailuresDistinguishOfflineFromServerProblems() {
        assertEquals(LoadProblem.Offline, classifyFailure(IOException("offline"), online = false))
        assertEquals(LoadProblem.Temporary, classifyFailure(IOException("timeout"), online = true))
        assertEquals(LoadProblem.NotFound, classifyFailure(HttpStatusException(404, null, "missing")))
        assertFalse(friendlyMessage(IOException("offline"), online = false).contains("offline", ignoreCase = true))
    }
}
