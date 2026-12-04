package com.example.rmflix.data.local

import android.system.Os
import com.example.rmflix.exception.LocalStorageException
import java.io.File

internal class SessionWriteReceipt(private val file: File) {
    private val temporaryFile get() = File(file.parentFile, "${file.name}.tmp")

    fun matches(id: String): Boolean = id.isNotEmpty() && file.isFile && file.readText() == id

    fun publish(id: String) {
        val temporary = temporaryFile
        try {
            temporary.outputStream().use { output ->
                output.write(id.toByteArray())
                output.fd.sync()
            }
            // A same-directory rename publishes the receipt only after the preferences have committed.
            Os.rename(temporary.absolutePath, file.absolutePath)
        } catch (failure: Exception) {
            temporary.delete()
            throw failure
        }
    }

    fun clear() {
        for (entry in listOf(file, temporaryFile)) {
            if (entry.exists() && !entry.delete()) {
                throw LocalStorageException("Could not clear the local session receipt.")
            }
        }
    }
}
