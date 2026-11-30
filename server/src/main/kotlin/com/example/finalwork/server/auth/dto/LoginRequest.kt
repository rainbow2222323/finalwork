package com.example.finalwork.server.auth.dto

import jakarta.validation.constraints.NotBlank

data class LoginRequest(
    @field:NotBlank(message = "请输入用户名")
    val username: String,

    @field:NotBlank(message = "请输入密码")
    val password: String
)
