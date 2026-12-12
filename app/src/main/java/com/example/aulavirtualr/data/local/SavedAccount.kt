package com.example.aulavirtualr.data.local

import kotlinx.serialization.Serializable

@Serializable
data class SavedAccount(
    val dni: String,
    val password: String? = null
)
