package com.example.finalwork.core.network

data class UserInfo(
    val id: Long,
    val username: String,
    val nickname: String
)

data class AuthPayload(
    val token: String,
    val user: UserInfo
)

data class ApiErrorBody(
    val code: Int = 0,
    val message: String = ""
)
