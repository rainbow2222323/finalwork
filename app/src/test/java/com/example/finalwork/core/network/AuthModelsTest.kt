package com.example.finalwork.core.network

import com.google.gson.GsonBuilder
import org.junit.Assert.assertEquals
import org.junit.Test

class AuthModelsTest {

    private val gson = GsonBuilder().create()

    @Test
    fun parsesAuthPayload() {
        val json = """{"token":"t","user":{"id":1,"username":"a","nickname":"n"}}"""

        val payload = gson.fromJson(json, AuthPayload::class.java)

        assertEquals("t", payload.token)
        assertEquals(1L, payload.user.id)
        assertEquals("a", payload.user.username)
        assertEquals("n", payload.user.nickname)
    }

    @Test
    fun parsesErrorBody() {
        val body = gson.fromJson(
            """{"code":409,"message":"用户名已存在"}""",
            ApiErrorBody::class.java
        )

        assertEquals(409, body.code)
        assertEquals("用户名已存在", body.message)
    }
}
