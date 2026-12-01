package com.example.finalwork.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.finalwork.core.data.db.AppDatabase
import com.example.finalwork.core.data.entity.FocusRecordEntity
import com.example.finalwork.core.data.entity.TaskEntity
import com.example.finalwork.core.data.entity.TreeEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AccountDataIsolationTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun taskQueriesAreScopedToOwner() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "A 的任务", date = 100, ownerId = 1))
        db.taskDao().insert(TaskEntity(title = "B 的任务", date = 100, ownerId = 2))

        val first = db.taskDao().observeByDate(1, 100).first()
        val second = db.taskDao().observeAll(2).first()

        assertEquals(listOf("A 的任务"), first.map { it.title })
        assertEquals(listOf("B 的任务"), second.map { it.title })
    }

    @Test
    fun focusAndTreeQueriesAreScopedToOwner() = runBlocking {
        db.focusRecordDao().insert(
            FocusRecordEntity(ownerId = 1, startTimeMillis = 1, durationMinutes = 10, date = 100)
        )
        db.focusRecordDao().insert(
            FocusRecordEntity(ownerId = 2, startTimeMillis = 2, durationMinutes = 20, date = 100)
        )
        db.treeDao().insert(
            TreeEntity(ownerId = 1, plantedAt = 1, durationMinutes = 10, date = 100)
        )
        db.treeDao().insert(
            TreeEntity(ownerId = 2, plantedAt = 2, durationMinutes = 20, date = 100)
        )

        assertEquals(10, db.focusRecordDao().observeTotalMinutes(1).first())
        assertEquals(20, db.focusRecordDao().observeTotalMinutes(2).first())
        assertEquals(1, db.focusRecordDao().observeCount(1).first())
        assertEquals(1, db.treeDao().observeCount(2).first())
    }

    @Test
    fun claimLegacyAssignsUnownedRowsToFirstUser() = runBlocking {
        db.taskDao().insert(TaskEntity(title = "旧任务", date = 100))
        db.focusRecordDao().insert(
            FocusRecordEntity(startTimeMillis = 1, durationMinutes = 15, date = 100)
        )
        db.treeDao().insert(
            TreeEntity(plantedAt = 1, durationMinutes = 15, date = 100)
        )

        db.taskDao().claimLegacy(7)
        db.focusRecordDao().claimLegacy(7)
        db.treeDao().claimLegacy(7)

        assertEquals(listOf("旧任务"), db.taskDao().observeAll(7).first().map { it.title })
        assertEquals(15, db.focusRecordDao().observeTotalMinutes(7).first())
        assertEquals(1, db.treeDao().observeCount(7).first())
    }
}
