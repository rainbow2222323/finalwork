package com.example.finalwork.server.auth.dto

import java.time.Instant

data class UserView(
    val id: Long,
    val username: String,
    val nickname: String
)

data class MeView(
    val id: Long,
    val username: String,
    val nickname: String,
    val createdAt: Instant
)
