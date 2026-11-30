package com.example.finalwork.server.auth

import com.example.finalwork.server.account.AccountRepository
import com.example.finalwork.server.common.ApiException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.HttpStatus

@SpringBootTest
class AuthServiceTest {

    @Autowired
    lateinit var authService: AuthService

    @Autowired
    lateinit var accountRepository: AccountRepository

    @BeforeEach
    fun cleanDatabase() {
        accountRepository.deleteAll()
    }

    @Test
    fun `register creates account and returns token`() {
        val result = authService.register("alice", "secret1", null)

        assertTrue(result.token.isNotBlank())
        assertEquals("alice", result.user.username)
        assertEquals("alice", result.user.nickname)

        val stored = accountRepository.findByUsername("alice")
        assertNotNull(stored)
        assertNotEquals("secret1", stored!!.passwordHash)
        assertTrue(stored.passwordHash.startsWith("\$2"))
    }

    @Test
    fun `register rejects duplicate username`() {
        authService.register("alice", "secret1", null)

        val error = assertThrows(ApiException::class.java) {
            authService.register("alice", "secret2", "Another")
        }

        assertEquals(HttpStatus.CONFLICT, error.status)
    }

    @Test
    fun `register rejects invalid username`() {
        val error = assertThrows(ApiException::class.java) {
            authService.register("a b", "secret1", null)
        }

        assertEquals(HttpStatus.BAD_REQUEST, error.status)
    }

    @Test
    fun `login rejects wrong password`() {
        authService.register("alice", "secret1", null)

        val error = assertThrows(ApiException::class.java) {
            authService.login("alice", "wrong-password")
        }

        assertEquals(HttpStatus.UNAUTHORIZED, error.status)
    }

    @Test
    fun `me rejects invalid token`() {
        val error = assertThrows(ApiException::class.java) {
            authService.me("not-a-token")
        }

        assertEquals(HttpStatus.UNAUTHORIZED, error.status)
    }

    @Test
    fun `me returns user for valid token`() {
        val registered = authService.register("alice", "secret1", null)

        val me = authService.me(registered.token)

        assertEquals(registered.user.id, me.id)
        assertEquals("alice", me.username)
    }
}
