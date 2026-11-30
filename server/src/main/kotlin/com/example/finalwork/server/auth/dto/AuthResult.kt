package com.example.finalwork.server.auth.dto

data class AuthResult(
    val token: String,
    val user: UserView
)
