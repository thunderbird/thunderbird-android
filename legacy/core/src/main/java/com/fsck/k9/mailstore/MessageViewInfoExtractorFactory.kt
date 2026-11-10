package com.fsck.k9.mailstore

import com.fsck.k9.CoreResourceProvider
import com.fsck.k9.crypto.MessageCryptoStructureDetector
import com.fsck.k9.mail.internet.MessageExtractor
import com.fsck.k9.message.extractors.AttachmentInfoExtractor
import com.fsck.k9.message.html.HtmlProcessorFactory
import net.thunderbird.components.core.logging.Logger
import net.thunderbird.core.common.mail.html.HtmlSettings

class MessageViewInfoExtractorFactory(
    private val attachmentInfoExtractor: AttachmentInfoExtractor,
    private val htmlProcessorFactory: HtmlProcessorFactory,
    private val resourceProvider: CoreResourceProvider,
    private val messageExtractor: MessageExtractor,
    private val messageCryptoStructureDetector: MessageCryptoStructureDetector,
    private val logger: Logger,
) {
    fun create(settings: HtmlSettings): MessageViewInfoExtractor {
        val htmlProcessor = htmlProcessorFactory.create(settings)
        return MessageViewInfoExtractor(
            attachmentInfoExtractor,
            htmlProcessor,
            resourceProvider,
            messageExtractor,
            messageCryptoStructureDetector,
            logger,
        )
    }
}
