package com.example.rmflix.domain.validation

private val emailPattern = Regex(
    "[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(?:\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*" +
        "@[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?" +
        "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]*[A-Za-z0-9])?)+"
)

internal fun String.isValidEmail(): Boolean =
    emailPattern.matches(this) && substringAfter('@').split('.').all { it.length <= 63 }
