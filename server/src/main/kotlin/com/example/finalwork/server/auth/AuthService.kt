package com.example.finalwork.server.auth

import com.example.finalwork.server.account.Account
import com.example.finalwork.server.account.AccountRepository
import com.example.finalwork.server.auth.dto.AuthResult
import com.example.finalwork.server.auth.dto.MeView
import com.example.finalwork.server.auth.dto.UserView
import com.example.finalwork.server.common.ApiException
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.stereotype.Service
import java.time.Instant

@Service
class AuthService(
    private val accountRepository: AccountRepository,
    private val passwordEncoder: BCryptPasswordEncoder,
    private val jwtService: JwtService
) {

    fun register(username: String, password: String, nickname: String?): AuthResult {
        val name = username.trim()
        validateUsername(name)
        if (password.length < 6) {
            throw ApiException(HttpStatus.BAD_REQUEST, "密码至少 6 位")
        }
        val nick = nickname?.trim()?.takeIf { it.isNotEmpty() } ?: name
        if (nick.length > 20) {
            throw ApiException(HttpStatus.BAD_REQUEST, "昵称最多 20 个字符")
        }
        if (accountRepository.existsByUsername(name)) {
            throw ApiException(HttpStatus.CONFLICT, "用户名已存在")
        }

        val account = accountRepository.save(
            Account(
                username = name,
                passwordHash = requireNotNull(passwordEncoder.encode(password)),
                nickname = nick,
                createdAt = Instant.now()
            )
        )
        return AuthResult(jwtService.generate(account), account.toUserView())
    }

    fun login(username: String, password: String): AuthResult {
        val account = accountRepository.findByUsername(username.trim())
            ?: throw ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误")
        if (!passwordEncoder.matches(password, account.passwordHash)) {
            throw ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误")
        }
        return AuthResult(jwtService.generate(account), account.toUserView())
    }

    fun me(token: String): MeView {
        val id = jwtService.parseAccountId(token)
        val account = accountRepository.findById(id).orElse(null)
            ?: throw ApiException(HttpStatus.UNAUTHORIZED, "登录已失效")
        return MeView(account.id!!, account.username, account.nickname, account.createdAt)
    }

    private fun validateUsername(username: String) {
        if (!USERNAME_PATTERN.matches(username)) {
            throw ApiException(HttpStatus.BAD_REQUEST, "用户名需为 3-20 位字母、数字或下划线")
        }
    }

    private fun Account.toUserView() = UserView(id!!, username, nickname)

    companion object {
        private val USERNAME_PATTERN = Regex("^[A-Za-z0-9_]{3,20}$")
    }
}
