package com.fsck.k9.message.extractors;


import androidx.annotation.NonNull;

import app.k9mail.legacy.message.extractors.PreviewResult;
import com.fsck.k9.mail.Message;
import com.fsck.k9.mail.Part;
import com.fsck.k9.mail.internet.MessageExtractor;
import net.thunderbird.components.core.logging.Logger;



public class MessagePreviewCreator {
    private static final String TAG = "MessagePreviewCreator";

    private final TextPartFinder textPartFinder;
    private final PreviewTextExtractor previewTextExtractor;
    private final Logger logger;


    MessagePreviewCreator(TextPartFinder textPartFinder, PreviewTextExtractor previewTextExtractor, Logger logger) {
        this.textPartFinder = textPartFinder;
        this.previewTextExtractor = previewTextExtractor;
        this.logger = logger;
    }

    public static MessagePreviewCreator newInstance(MessageExtractor messageExtractor, Logger logger) {
        TextPartFinder textPartFinder = new TextPartFinder();
        PreviewTextExtractor previewTextExtractor = new PreviewTextExtractor(messageExtractor);
        return new MessagePreviewCreator(textPartFinder, previewTextExtractor, logger);
    }

    public PreviewResult createPreview(@NonNull Message message) {
        Part textPart = textPartFinder.findFirstTextPart(message);
        if (textPart == null || hasEmptyBody(textPart)) {
            return PreviewResult.none();
        }

        try {
            String previewText = previewTextExtractor.extractPreview(textPart);
            return PreviewResult.text(previewText);
        } catch (PreviewExtractionException e) {
            logger.warn(TAG, e, () -> "Failed to extract preview text");
            return PreviewResult.error();
        } catch (Exception e) {
            logger.error(TAG, e, () -> "Unexpected error while trying to extract preview text");
            return PreviewResult.error();
        }
    }

    private boolean hasEmptyBody(Part textPart) {
        return textPart.getBody() == null;
    }
}
