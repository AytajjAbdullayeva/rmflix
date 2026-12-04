package com.example.rmflix.extensions

import android.content.SharedPreferences
import com.example.rmflix.exception.LocalStorageException

internal fun SharedPreferences.Editor.commitOrThrow() {
    if (!commit()) throw LocalStorageException("Could not save local account data.")
}
