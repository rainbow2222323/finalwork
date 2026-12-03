package com.example.finalwork.core.data.repo

import com.example.finalwork.testing.FakeRecordDao
import com.example.finalwork.testing.FakeTreeDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusRepositoryTest {

    @Test
    fun recordFocusDefaultsToUncompleted() = runTest {
        val dao = FakeRecordDao()
        val repo = FocusRepository(dao, FakeTreeDao())

        val id = repo.recordFocus(1L, null, null, 3, 1_000L, 200L)

        val saved = dao.records.single()
        assertEquals(id, saved.id)
        assertFalse(saved.completed)
        assertEquals(3, saved.durationMinutes)
    }

    @Test
    fun updateFocusProgressRewritesSameRow() = runTest {
        val dao = FakeRecordDao()
        val repo = FocusRepository(dao, FakeTreeDao())
        val id = repo.recordFocus(1L, null, null, 2, 1_000L, 200L)

        repo.updateFocusProgress(1L, id, 5, true)

        assertEquals(1, dao.records.size)
        assertEquals(5, dao.records.single().durationMinutes)
        assertTrue(dao.records.single().completed)
    }
}
