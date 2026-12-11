package com.reachtechlabs.crackers

import android.content.Intent
import android.os.SystemClock
import androidx.appcompat.widget.SearchView
import androidx.lifecycle.Lifecycle
import androidx.recyclerview.widget.RecyclerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeletedCrackerInstrumentedTest {
    @Test
    fun deletedCrackerDisappearsFromActiveSearchAndItsEditorCloses() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dao = AppDatabase.getDatabase(context).inventoryDao()
        val cracker = InventoryItem(2147100004, "Cracker deletion test", 15.0, 10.0)
        val previous = runBlocking { dao.getItemById(cracker.id) }

        try {
            runBlocking { dao.upsertAll(listOf(cracker)) }
            ActivityScenario.launch(InventoryActivity::class.java).use { inventory ->
                inventory.onActivity { activity ->
                    activity.findViewById<SearchView>(R.id.inventorySearch)
                        .setQuery(cracker.id.toString(), false)
                }
                await("cracker to appear in search") { inventory.rowCount() == 1 }

                runBlocking { dao.deleteItem(cracker) }
                await("deleted cracker to disappear from search") { inventory.rowCount() == 0 }

                inventory.onActivity { activity ->
                    val search = activity.findViewById<SearchView>(R.id.inventorySearch)
                    search.setQuery("", false)
                    search.setQuery(cracker.id.toString(), false)
                }
                await("removed cracker to stay out of search results") { inventory.rowCount() == 0 }
            }

            val staleLink = Intent(context, EditItemActivity::class.java)
                .putExtra("item_id", cracker.id)
            ActivityScenario.launch<EditItemActivity>(staleLink).use { editor ->
                await("editor for the deleted cracker to close") {
                    editor.state == Lifecycle.State.DESTROYED
                }
            }
        } finally {
            runBlocking {
                if (previous == null) dao.deleteItem(cracker) else dao.upsertAll(listOf(previous))
            }
        }
    }

    private fun ActivityScenario<InventoryActivity>.rowCount(): Int {
        var count = -1
        onActivity { activity ->
            count = activity.findViewById<RecyclerView>(R.id.inventoryRecyclerView).adapter!!.itemCount
        }
        return count
    }

    private fun await(description: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5000
        while (SystemClock.uptimeMillis() < deadline) {
            if (condition()) return
            SystemClock.sleep(25)
        }
        error("Timed out waiting for $description")
    }
}
