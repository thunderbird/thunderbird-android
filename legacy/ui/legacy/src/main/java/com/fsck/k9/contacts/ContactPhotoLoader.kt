package com.fsck.k9.contacts

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.android.common.contact.ContactRepository

private const val TAG = "ContactPhotoLoader"

internal class ContactPhotoLoader(
    private val contentResolver: ContentResolver,
    private val contactRepository: ContactRepository,
    private val logger: Logger,
) {
    fun loadContactPhoto(emailAddress: String): Bitmap? {
        val photoUri = contactRepository.getPhotoUri(emailAddress = emailAddress) ?: return null
        return try {
            contentResolver.openInputStream(photoUri).use { inputStream ->
                BitmapFactory.decodeStream(inputStream)
            }
        } catch (e: Exception) {
            logger.error(tag = TAG, throwable = e) { "Couldn't load contact photo: $photoUri" }
            null
        }
    }
}
