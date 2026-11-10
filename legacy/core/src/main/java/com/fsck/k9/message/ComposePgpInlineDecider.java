package com.fsck.k9.message;


import java.util.List;

import com.fsck.k9.crypto.MessageCryptoStructureDetector;
import com.fsck.k9.mail.Message;
import com.fsck.k9.mail.Part;


public class ComposePgpInlineDecider {
    private final MessageCryptoStructureDetector messageCryptoStructureDetector;

    public ComposePgpInlineDecider(MessageCryptoStructureDetector messageCryptoStructureDetector) {
        this.messageCryptoStructureDetector = messageCryptoStructureDetector;
    }

    public boolean shouldReplyInline(Message localMessage) {
        // TODO more criteria for this? maybe check the User-Agent header?
        return messageHasPgpInlineParts(localMessage);
    }

    private boolean messageHasPgpInlineParts(Message localMessage) {
        List<Part> inlineParts = messageCryptoStructureDetector.findPgpInlineParts(localMessage);
        return !inlineParts.isEmpty();
    }
}
