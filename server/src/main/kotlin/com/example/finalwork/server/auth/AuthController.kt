package com.example.finalwork.server.auth

import com.example.finalwork.server.auth.dto.AuthResult
import com.example.finalwork.server.auth.dto.LoginRequest
import com.example.finalwork.server.auth.dto.MeView
import com.example.finalwork.server.auth.dto.RegisterRequest
import com.example.finalwork.server.common.ApiException
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authService: AuthService
) {

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    fun register(@Valid @RequestBody request: RegisterRequest): AuthResult =
        authService.register(request.username, request.password, request.nickname)

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequest): AuthResult =
        authService.login(request.username, request.password)

    @GetMapping("/me")
    fun me(
        @RequestHeader("Authorization", required = false) authorization: String?
    ): MeView {
        val token = authorization
            ?.takeIf { it.startsWith("Bearer ") }
            ?.removePrefix("Bearer ")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: throw ApiException(HttpStatus.UNAUTHORIZED, "请先登录")
        return authService.me(token)
    }
}
