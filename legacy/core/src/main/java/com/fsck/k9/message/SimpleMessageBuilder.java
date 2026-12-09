package com.fsck.k9.message;


import android.content.Intent;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import com.fsck.k9.CoreResourceProvider;
import app.k9mail.legacy.di.DI;
import com.fsck.k9.mail.BoundaryGenerator;
import net.thunderbird.core.common.exception.MessagingException;
import com.fsck.k9.mail.internet.MessageIdGenerator;
import com.fsck.k9.mail.internet.MimeMessage;
import net.thunderbird.core.preference.GeneralSettingsManager;
import net.thunderbird.components.core.logging.Logger;
import net.thunderbird.feature.mail.message.composer.html.HtmlMessageBodySanitizer;
import net.thunderbird.feature.mail.message.composer.signature.HtmlSignatureSanitizer;


public class SimpleMessageBuilder extends MessageBuilder {

    public static SimpleMessageBuilder newInstance(Logger logger) {
        MessageIdGenerator messageIdGenerator = MessageIdGenerator.getInstance();
        BoundaryGenerator boundaryGenerator = BoundaryGenerator.getInstance();
        CoreResourceProvider resourceProvider = DI.get(CoreResourceProvider.class);
        GeneralSettingsManager settingsManager = DI.get(GeneralSettingsManager.class);
        final HtmlSignatureSanitizer htmlSignatureSanitizer = DI.get(HtmlSignatureSanitizer.class);
        final HtmlMessageBodySanitizer htmlMessageBodySanitizer = DI.get(HtmlMessageBodySanitizer.class);
        return new SimpleMessageBuilder(
            messageIdGenerator,
            boundaryGenerator,
            resourceProvider,
            settingsManager,
            htmlSignatureSanitizer,
            logger,
            htmlMessageBodySanitizer
        );
    }

    @VisibleForTesting
    SimpleMessageBuilder(
        MessageIdGenerator messageIdGenerator,
        BoundaryGenerator boundaryGenerator,
        CoreResourceProvider resourceProvider,
        GeneralSettingsManager settingsManager,
        HtmlSignatureSanitizer htmlSignatureSanitizer,
        Logger logger
        ) {
        this(
            messageIdGenerator,
            boundaryGenerator,
            resourceProvider,
            settingsManager,
            htmlSignatureSanitizer,
            logger,
            null
        );
    }

    @VisibleForTesting
    SimpleMessageBuilder(
        MessageIdGenerator messageIdGenerator,
        BoundaryGenerator boundaryGenerator,
        CoreResourceProvider resourceProvider,
        GeneralSettingsManager settingsManager,
        HtmlSignatureSanitizer htmlSignatureSanitizer,
        Logger logger,
        @Nullable HtmlMessageBodySanitizer htmlMessageBodySanitizer
        ) {
        super(
            messageIdGenerator,
            boundaryGenerator,
            resourceProvider,
            settingsManager,
            htmlSignatureSanitizer,
            logger,
            htmlMessageBodySanitizer
        );
    }

    @Override
    protected void buildMessageInternal() {
        try {
            MimeMessage message = build();
            queueMessageBuildSuccess(message);
        } catch (MessagingException me) {
            queueMessageBuildException(me);
        }
    }

    @Override
    protected void buildMessageOnActivityResult(int requestCode, Intent data) {
        throw new UnsupportedOperationException();
    }
}
