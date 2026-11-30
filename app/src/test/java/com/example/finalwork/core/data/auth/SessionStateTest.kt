package com.example.finalwork.core.data.auth

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionStateTest {

    @Test
    fun missingTokenIsLoggedOut() {
        assertEquals(SessionState.LoggedOut, toSessionState(null, 0, null, null))
    }

    @Test
    fun tokenProducesSession() {
        val state = toSessionState("t", 1, "a", "n")

        assertEquals(
            SessionState.LoggedIn(Session("t", 1, "a", "n")),
            state
        )
    }

    @Test
    fun blankTokenIsLoggedOut() {
        assertEquals(SessionState.LoggedOut, toSessionState("  ", 1, "a", "n"))
    }
}
