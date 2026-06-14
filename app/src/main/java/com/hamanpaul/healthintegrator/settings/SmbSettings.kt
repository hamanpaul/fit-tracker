package com.hamanpaul.healthintegrator.settings

data class SmbSettings(
    val host: String,        // 192.0.2.10 或 nas-host
    val share: String,       // share
    val dropDir: String,     // drop/inbox/health-bodycomp
    val domain: String = "",
    val user: String,
    val password: String,
)
