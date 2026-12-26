package com.danjolabs.goyo.data.storage

import android.content.Context
import com.danjolabs.goyo.data.GoyoData
import com.danjolabs.goyo.data.GoyoStore
import com.danjolabs.goyo.data.backup.GoyoBackup
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * Updating the app keeps the data. Each folder in the test resources' `releases` holds what that release itself wrote
 * for one set of items, trash included: its database and its export. A release that changes the database or the
 * export gets a folder too, written by the released code; the existing ones never change.
 */
@RunWith(RobolectricTestRunner::class)
class UpdateTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val releases = File(javaClass.getResource("/releases")!!.toURI()).listFiles()!!.sortedBy { it.name }

    private fun load(): GoyoData {
        val db = GoyoDatabase.open(context)
        return try {
            runBlocking { GoyoStorage(db).load()!! }
        } finally {
            db.close()
        }
    }

    private fun restored(data: GoyoData) = GoyoStore.empty(GoyoStore.CanvasClock).apply { restore(data) }.toData()

    @Test fun everyReleasesDatabaseIsKept() {
        assertTrue(releases.isNotEmpty())
        for (release in releases) {
            val file = context.getDatabasePath(GoyoDatabase.FILE_NAME)
            context.deleteDatabase(file.name)
            file.parentFile!!.mkdirs()
            File(release, "goyo.db").copyTo(file)
            val exported = GoyoBackup.read(File(release, "goyo.json").readText()) as GoyoBackup.Import.Ready

            val updated = load()
            assertEquals(release.name, SAVED, GoyoBackup.describe(updated))
            assertTrue(release.name, updated.tasks.any { it.deletedAt != null })
            assertEquals(release.name, restored(exported.data), restored(updated))
            // The next start reads what the update made of it.
            assertEquals(release.name, updated, load())
        }
    }

    private companion object {
        /** What the items in every folder are, so an update can't lose the same ones from both files. */
        const val SAVED = "21 tasks, 6 memos, 5 appointments and 4 inbox items"
    }
}
