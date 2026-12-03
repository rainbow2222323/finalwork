package com.example.finalwork.core.data.repo

import com.example.finalwork.testing.FakeTaskDao
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskRepositoryTest {

    @Test
    fun addPersistsAllOptionalFields() = runTest {
        val dao = FakeTaskDao()
        val repo = TaskRepository(dao)

        repo.add(
            userId = 1L,
            title = "  复习高等数学  ",
            epochDay = 100L,
            description = "第三章 极限",
            startMinuteOfDay = 540,
            endMinuteOfDay = 660,
            durationMinutes = 45
        )

        val saved = dao.inserted.single()
        assertEquals("复习高等数学", saved.title)
        assertEquals("第三章 极限", saved.description)
        assertEquals(540, saved.startMinuteOfDay)
        assertEquals(660, saved.endMinuteOfDay)
        assertEquals(45, saved.durationMinutes)
        assertEquals(1L, saved.ownerId)
    }

    @Test
    fun addWithoutOptionalFieldsUsesDefaults() = runTest {
        val dao = FakeTaskDao()
        TaskRepository(dao).add(userId = 1L, title = "背单词", epochDay = 100L)

        val saved = dao.inserted.single()
        assertEquals("", saved.description)
        assertEquals(null, saved.startMinuteOfDay)
        assertEquals(null, saved.endMinuteOfDay)
        assertEquals(null, saved.durationMinutes)
    }
}
