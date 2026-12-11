package com.fsck.k9.ui.messageview

import com.fsck.k9.helper.MimeTypeUtil

/**
 * Returns the MIME type to pass to the "create document" dialog when saving an attachment.
 *
 * Document providers only treat the part after the last dot as a file extension when it matches the MIME type of the
 * document. Otherwise they append the preferred extension of the MIME type, e.g. `appointment.ics` sent as
 * `text/plain` is saved as `appointment.ics.txt`, and a duplicate of `file.pdf` sent as `application/octet-stream` is
 * saved as `file.pdf (1)` instead of `file (1).pdf`.
 *
 * To avoid this, the MIME type is inferred from the file name when its extension maps to a known MIME type. Otherwise
 * the attachment's MIME type is used. This only affects the hint given to the document provider; the file name, the
 * content and the MIME type used to view the attachment are unchanged.
 */
internal fun getSaveAttachmentMimeType(displayName: String?, mimeType: String): String {
    val mimeTypeFromFileName = MimeTypeUtil.getMimeTypeByExtension(displayName)

    return if (MimeTypeUtil.isDefaultMimeType(mimeTypeFromFileName)) {
        mimeType
    } else {
        mimeTypeFromFileName
    }
}
