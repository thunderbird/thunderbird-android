package com.fsck.k9.controller;


import java.util.ArrayList;
import java.util.List;

import app.k9mail.legacy.message.controller.MessageReference;
import net.thunderbird.components.core.logging.Logger;


public class MessageReferenceHelper {
    private static final String TAG = "MessageReferenceHelper";

    public static List<MessageReference> toMessageReferenceList(List<String> messageReferenceStrings,
            Logger logger) {
        List<MessageReference> messageReferences = new ArrayList<>(messageReferenceStrings.size());
        for (String messageReferenceString : messageReferenceStrings) {
            MessageReference messageReference = MessageReference.parse(messageReferenceString);
            if (messageReference != null) {
                messageReferences.add(messageReference);
            } else {
                logger.warn(TAG, null, () -> "Invalid message reference: " + messageReferenceString);
            }
        }

        return messageReferences;
    }

    public static ArrayList<String> toMessageReferenceStringList(List<MessageReference> messageReferences) {
        ArrayList<String> messageReferenceStrings = new ArrayList<>(messageReferences.size());
        for (MessageReference messageReference : messageReferences) {
            String messageReferenceString = messageReference.toIdentityString();
            messageReferenceStrings.add(messageReferenceString);
        }

        return messageReferenceStrings;
    }
}
