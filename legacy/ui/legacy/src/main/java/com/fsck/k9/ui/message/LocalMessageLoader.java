package com.fsck.k9.ui.message;


import android.content.Context;
import androidx.loader.content.AsyncTaskLoader;

import net.thunderbird.feature.account.AccountId;
import net.thunderbird.components.core.logging.Logger;
import net.thunderbird.feature.mail.folder.LegacyFolderIdFactory;
import app.k9mail.legacy.message.controller.MessageReference;
import com.fsck.k9.controller.MessagingController;
import net.thunderbird.core.common.exception.MessagingException;
import com.fsck.k9.mailstore.LocalMessage;


public class LocalMessageLoader extends AsyncTaskLoader<LocalMessage> {
    private static final String TAG = "LocalMessageLoader";

    private final MessagingController controller;
    private final AccountId accountId;
    private final MessageReference messageReference;
    private final boolean onlyLoadMetadata;
    private final Logger logger;
    private LocalMessage message;

    public LocalMessageLoader(Context context, MessagingController controller, AccountId accountId,
            MessageReference messageReference, boolean onlyLoadMetaData, Logger logger) {
        super(context);
        this.logger = logger;
        this.controller = controller;
        this.accountId = accountId;
        this.messageReference = messageReference;
        this.onlyLoadMetadata = onlyLoadMetaData;
    }

    @Override
    protected void onStartLoading() {
        if (message != null) {
            super.deliverResult(message);
        }

        if (takeContentChanged() || message == null) {
            forceLoad();
        }
    }

    @Override
    public void deliverResult(LocalMessage message) {
        this.message = message;
        super.deliverResult(message);
    }

    @Override
    public LocalMessage loadInBackground() {
        try {
            if (onlyLoadMetadata) {
                return loadMessageMetadataFromDatabase();
            } else {
                return loadMessageFromDatabase();
            }
        } catch (Exception e) {
            logger.error(TAG, e, () -> "Error while loading message from database");
            return null;
        }
    }

    private LocalMessage loadMessageMetadataFromDatabase() throws MessagingException {
        return controller.loadMessageMetadata(accountId,
            LegacyFolderIdFactory.INSTANCE.of(messageReference.getFolderId()), messageReference.getUid());
    }

    private LocalMessage loadMessageFromDatabase() throws MessagingException {
        return controller.loadMessage(accountId,
            LegacyFolderIdFactory.INSTANCE.of(messageReference.getFolderId()), messageReference.getUid());
    }

    public boolean isCreatedFor(MessageReference messageReference) {
        return this.messageReference.equals(messageReference);
    }
}
