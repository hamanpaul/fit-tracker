package com.hamanpaul.healthintegrator.settings

data class SmbSettings(
    val host: String,        // 192.168.10.10 或 PaulPrivate
    val share: String,       // 1T-CLAW
    val dropDir: String,     // clawed/inbox/health-bodycomp
    val domain: String = "",
    val user: String,
    val password: String,
)
