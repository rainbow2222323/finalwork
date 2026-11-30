package com.example.finalwork.server.account

import org.springframework.data.jpa.repository.JpaRepository

interface AccountRepository : JpaRepository<Account, Long> {

    fun findByUsername(username: String): Account?

    fun existsByUsername(username: String): Boolean
}
