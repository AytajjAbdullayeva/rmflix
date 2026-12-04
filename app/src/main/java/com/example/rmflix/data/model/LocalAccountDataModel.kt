package com.example.rmflix.data.model

internal class LocalAccountDataModel(
    val name: String,
    val surname: String,
    val age: Int,
    val email: String,
    val password: String,
    val photoFilename: String? = null,
    val sessionActive: Boolean = false
)
