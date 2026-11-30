package com.example.finalwork.server.auth

import com.example.finalwork.server.account.Account
import com.example.finalwork.server.common.ApiException
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import java.util.Date
import javax.crypto.SecretKey

@Component
class JwtService(
    @Value("\${app.jwt.secret}") secret: String,
    @param:Value("\${app.jwt.expiration-ms}") private val expirationMs: Long
) {

    private val key: SecretKey = Keys.hmacShaKeyFor(secret.padEnd(32, '0').toByteArray())

    fun generate(account: Account): String =
        Jwts.builder()
            .subject(account.id.toString())
            .issuedAt(Date())
            .expiration(Date(System.currentTimeMillis() + expirationMs))
            .signWith(key)
            .compact()

    fun parseAccountId(token: String): Long =
        try {
            Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .payload
                .subject
                .toLong()
        } catch (e: Exception) {
            throw ApiException(HttpStatus.UNAUTHORIZED, "登录已失效")
        }
}
