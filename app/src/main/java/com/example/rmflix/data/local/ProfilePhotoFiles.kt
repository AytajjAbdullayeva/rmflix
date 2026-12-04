package com.example.rmflix.data.local

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.system.Os
import com.example.rmflix.exception.LocalStorageException
import java.io.File
import java.util.UUID

internal class ProfilePhotoFiles(private val context: Context) {
    private val directory get() = File(context.filesDir, "profile_photos")

    fun stage(source: String): String {
        val uri = Uri.parse(source)
        if (uri.scheme != "content") throw failure()
        if (!directory.isDirectory && !directory.mkdirs()) throw failure()
        val name = "${UUID.randomUUID()}.image"
        val destination = stagedFile(name)
        var complete = false
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                destination.outputStream().use { output ->
                    val copied = input.copyTo(output)
                    output.fd.sync()
                    copied
                }
            }
            if (bytes == null || bytes == 0L) throw failure()
            verifyDecodable(destination)
            complete = true
            return name
        } finally {
            if (!complete) destination.delete()
        }
    }

    fun publish(name: String): String {
        val destination = requireNotNull(file(name)).absolutePath
        Os.rename(stagedFile(name).absolutePath, destination)
        return destination
    }

    fun discardStaged(name: String) {
        stagedFile(name).delete()
    }

    private fun verifyDecodable(file: File) {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) throw failure()
        val largestSide = maxOf(options.outWidth, options.outHeight)
        var sampleSize = 1
        while (largestSide / sampleSize > 512) sampleSize *= 2
        options.inJustDecodeBounds = false
        options.inSampleSize = sampleSize
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: throw failure()
        bitmap.recycle()
    }

    fun path(name: String?): String? =
        file(name)?.takeIf { it.isFile }?.absolutePath

    fun delete(name: String?) {
        file(name)?.delete()
    }

    fun clear() {
        if (directory.exists() && !directory.deleteRecursively()) throw failure()
    }

    private fun file(name: String?): File? =
        name?.takeIf { it.isNotEmpty() && it != "." && it != ".." && it == File(it).name }
            ?.let { File(directory, it) }

    private fun stagedFile(name: String) = File(directory, "$name.pending")

    private fun failure() = LocalStorageException("Could not update the private profile photo.")
}
