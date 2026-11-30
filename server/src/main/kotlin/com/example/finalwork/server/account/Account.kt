package com.example.finalwork.server.account

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "accounts")
class Account(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null,

    @Column(nullable = false, unique = true, length = 20)
    var username: String,

    @Column(nullable = false)
    var passwordHash: String,

    @Column(nullable = false, length = 20)
    var nickname: String,

    @Column(nullable = false)
    var createdAt: Instant
)
