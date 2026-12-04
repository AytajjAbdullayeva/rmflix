package com.example.rmflix.presentation.mapper

import com.example.rmflix.domain.model.CharacterFailureDomainModel

internal fun CharacterFailureDomainModel.toHomeMessage(): String = when (this) {
    CharacterFailureDomainModel.Http -> "The character service could not complete the request."
    CharacterFailureDomainModel.Connection -> "Could not connect. Check your internet connection."
    CharacterFailureDomainModel.Tls -> "Could not connect securely to the character service."
    CharacterFailureDomainModel.Timeout -> "The character request timed out."
    CharacterFailureDomainModel.Decoding -> "The character service returned an unreadable response."
}
