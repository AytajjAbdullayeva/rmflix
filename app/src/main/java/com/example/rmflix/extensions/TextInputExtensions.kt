package com.example.rmflix.extensions

private const val MAX_INPUT_CHARACTERS = 200

internal fun String.limitInputLength(): String {
    if (length <= MAX_INPUT_CHARACTERS || codePointCount(0, length) <= MAX_INPUT_CHARACTERS) return this
    return substring(0, offsetByCodePoints(0, MAX_INPUT_CHARACTERS))
}
