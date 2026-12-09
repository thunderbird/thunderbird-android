package com.fsck.k9.message.extractors;


import androidx.annotation.NonNull;

import com.fsck.k9.mail.Part;
import com.fsck.k9.mail.internet.MessageExtractor;
import com.fsck.k9.mail.internet.MimeUtility;
import com.fsck.k9.message.SimpleMessageFormat;
import com.fsck.k9.message.html.HtmlConverter;
import net.thunderbird.components.core.logging.Logger;


//TODO: Get rid of this class and use MessageViewInfoExtractor instead
public class BodyTextExtractor {
    private static final String TAG = "BodyTextExtractor";

    private final MessageExtractor messageExtractor;
    private final Logger logger;

    public BodyTextExtractor(MessageExtractor messageExtractor, Logger logger) {
        this.messageExtractor = messageExtractor;
        this.logger = logger;
    }

    /** Fetch the body text from a messagePart in the desired messagePart format. This method handles
     * conversions between formats (html to text and vice versa) if necessary.
     */
    @NonNull
    public String getBodyTextFromMessage(Part messagePart, SimpleMessageFormat format) {
        Part part;
        if (format == SimpleMessageFormat.HTML) {
            // HTML takes precedence, then text.
            part = MimeUtility.findFirstPartByMimeType(messagePart, "text/html");
            if (part != null) {
                logger.debug(TAG, null, () -> "getBodyTextFromMessage: HTML requested, HTML found.");
                return getTextFromPartOrEmpty(part);
            }

            part = MimeUtility.findFirstPartByMimeType(messagePart, "text/plain");
            if (part != null) {
                logger.debug(TAG, null, () -> "getBodyTextFromMessage: HTML requested, text found.");
                String text = getTextFromPartOrEmpty(part);
                return HtmlConverter.textToHtml(text);
            }
        } else if (format == SimpleMessageFormat.TEXT) {
            // Text takes precedence, then html.
            part = MimeUtility.findFirstPartByMimeType(messagePart, "text/plain");
            if (part != null) {
                logger.debug(TAG, null, () -> "getBodyTextFromMessage: Text requested, text found.");
                return getTextFromPartOrEmpty(part);
            }

            part = MimeUtility.findFirstPartByMimeType(messagePart, "text/html");
            if (part != null) {
                logger.debug(TAG, null, () -> "getBodyTextFromMessage: Text requested, HTML found.");
                String text = getTextFromPartOrEmpty(part);
                return HtmlConverter.htmlToText(text);
            }
        }

        // If we had nothing interesting, return an empty string.
        return "";
    }

    @NonNull
    private String getTextFromPartOrEmpty(Part part) {
        String text = messageExtractor.getTextFromPart(part);
        return text != null ? text : "";
    }
}
