package com.example.finalwork.server.auth.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class RegisterRequest(
    @field:NotBlank(message = "请输入用户名")
    @field:Pattern(
        regexp = "^[A-Za-z0-9_]{3,20}$",
        message = "用户名需为 3-20 位字母、数字或下划线"
    )
    val username: String,

    @field:Size(min = 6, message = "密码至少 6 位")
    val password: String,

    @field:Size(max = 20, message = "昵称最多 20 个字符")
    val nickname: String? = null
)
