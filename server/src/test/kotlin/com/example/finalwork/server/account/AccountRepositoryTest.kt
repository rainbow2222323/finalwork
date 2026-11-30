package com.example.finalwork.server.account

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.dao.DataIntegrityViolationException
import java.time.Instant

@DataJpaTest
class AccountRepositoryTest {

    @Autowired
    lateinit var repository: AccountRepository

    @Test
    fun `saves and finds account by username`() {
        val account = Account(
            username = "alice",
            passwordHash = "hash",
            nickname = "Alice",
            createdAt = Instant.parse("2026-01-01T00:00:00Z")
        )

        val saved = repository.saveAndFlush(account)
        val found = repository.findByUsername("alice")

        assertEquals(saved.id, found?.id)
        assertEquals("hash", found?.passwordHash)
    }

    @Test
    fun `rejects duplicate username`() {
        repository.saveAndFlush(
            Account(
                username = "alice",
                passwordHash = "h1",
                nickname = "Alice",
                createdAt = Instant.now()
            )
        )

        assertThrows(DataIntegrityViolationException::class.java) {
            repository.saveAndFlush(
                Account(
                    username = "alice",
                    passwordHash = "h2",
                    nickname = "Another",
                    createdAt = Instant.now()
                )
            )
        }
    }
}
