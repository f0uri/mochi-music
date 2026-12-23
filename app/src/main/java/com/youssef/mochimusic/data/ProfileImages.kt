package com.youssef.mochimusic.data

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * The profile photo and cover the person picked, kept in the app's own files.
 *
 * The picked URI is not kept: a photo picker grants access to one document for a while, and a
 * URI stored today can be unreadable tomorrow. The bytes are copied in, so what the profile shows
 * survives a restart, a lost permission and the original being deleted. Both are returned as
 * `file://` URIs, which is what the image loader wants and what the profile page already takes.
 */
internal class ProfileImages(context: Context) {

    private val dir = File(context.filesDir, "profile").apply { mkdirs() }

    fun cover(): String? = file(COVER).takeIf { it.exists() }?.toURI().toString()

    fun photo(): String? = file(PHOTO).takeIf { it.exists() }?.toURI().toString()

    /** Copies the picked image in, replacing the old one. Null when the pick could not be read. */
    fun saveCover(context: Context, uri: Uri): String? = copy(context, uri, COVER)?.let { cover() }

    fun savePhoto(context: Context, uri: Uri): String? = copy(context, uri, PHOTO)?.let { photo() }

    /** Removes both pictures. Signing out must not leave the last account's face behind. */
    fun clear() {
        runCatching { dir.listFiles()?.forEach { it.delete() } }
    }

    private fun file(name: String) = File(dir, name)

    private fun copy(context: Context, uri: Uri, name: String): File? = runCatching {
        val target = file(name)
        val temp = File(dir, "$name.tmp")
        context.contentResolver.openInputStream(uri)?.use { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        if (temp.length() == 0L) {
            temp.delete()
            return null
        }
        if (target.exists()) target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            return null
        }
        target
    }.getOrNull()

    private companion object {
        const val COVER = "cover.img"
        const val PHOTO = "photo.img"
    }
}
