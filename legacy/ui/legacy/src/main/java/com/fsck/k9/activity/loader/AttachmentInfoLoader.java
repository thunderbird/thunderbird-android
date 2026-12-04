package com.fsck.k9.activity.loader;

import java.io.File;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import androidx.loader.content.AsyncTaskLoader;

import com.fsck.k9.helper.MimeTypeUtil;
import com.fsck.k9.message.Attachment.LoadingState;
import net.thunderbird.components.core.logging.Logger;

import com.fsck.k9.activity.misc.Attachment;
import com.fsck.k9.mail.internet.MimeUtility;

/**
 * Loader to fetch metadata of an attachment.
 */
public class AttachmentInfoLoader  extends AsyncTaskLoader<Attachment> {
    private static final String TAG = "AttachmentInfoLoader";

    private final Attachment sourceAttachment;
    private final Logger logger;
    private Attachment cachedResultAttachment;


    public AttachmentInfoLoader(Context context, Attachment attachment, Logger logger) {
        super(context);
        this.logger = logger;
        if (attachment.getState() != LoadingState.URI_ONLY) {
            throw new IllegalArgumentException("Attachment provided to metadata loader must be in URI_ONLY state");
        }

        sourceAttachment = attachment;
    }

    @Override
    protected void onStartLoading() {
        if (cachedResultAttachment != null) {
            deliverResult(cachedResultAttachment);
        }

        if (takeContentChanged() || cachedResultAttachment == null) {
            forceLoad();
        }
    }

    @Override
    public Attachment loadInBackground() {
        try {
            Uri uri = sourceAttachment.uri;
            String contentType = sourceAttachment.getContentType();

            long size = -1;
            String name = null;

            ContentResolver contentResolver = getContext().getContentResolver();

            Cursor metadataCursor = contentResolver.query(
                    uri,
                    new String[] { OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE },
                    null,
                    null,
                    null);

            if (metadataCursor != null) {
                try {
                    if (metadataCursor.moveToFirst()) {
                        name = metadataCursor.getString(0);
                        size = metadataCursor.getInt(1);
                    }
                } finally {
                    metadataCursor.close();
                }
            }

            if (name == null) {
                name = uri.getLastPathSegment();
            }

            String usableContentType = contentResolver.getType(uri);
            if (usableContentType == null && contentType != null && contentType.indexOf('*') != -1) {
                usableContentType = contentType;
            }

            if (usableContentType == null) {
                usableContentType = MimeTypeUtil.getMimeTypeByExtension(name);
            }

            if (!sourceAttachment.allowMessageType && MimeUtility.isMessageType(usableContentType)) {
                usableContentType = MimeTypeUtil.DEFAULT_ATTACHMENT_MIME_TYPE;
            }

            if (size <= 0) {
                String uriString = uri.toString();
                if (uriString.startsWith("file://")) {
                    File f = new File(uriString.substring("file://".length()));
                    size = f.length();
                } else {
                    logger.verbose(TAG, null, () -> "Not a file: " + uriString);
                }
            } else {
                long oldSize = size;
                logger.verbose(TAG, null, () -> "old attachment.size: " + oldSize);
            }
            long newSize = size;
            logger.verbose(TAG, null, () -> "new attachment.size: " + newSize);

            cachedResultAttachment = sourceAttachment.deriveWithMetadataLoaded(usableContentType, name, size);
            return cachedResultAttachment;
        } catch (Exception e) {
            logger.error(TAG, e, () -> "Error getting attachment meta data");

            cachedResultAttachment = sourceAttachment.deriveWithLoadCancelled();
            return cachedResultAttachment;
        }
    }
}
