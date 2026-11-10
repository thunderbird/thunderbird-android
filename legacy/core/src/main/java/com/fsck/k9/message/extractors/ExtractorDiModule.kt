package com.fsck.k9.message.extractors

import com.fsck.k9.crypto.MessageCryptoStructureDetector
import com.fsck.k9.mail.internet.MessageExtractor
import org.koin.dsl.module

internal val extractorDiModule = module {
    single { AttachmentInfoExtractor(get(), get()) }
    single { TextPartFinder() }
    single { BasicPartInfoExtractor() }
    single { MessageExtractor(get()) }
    single { MessageCryptoStructureDetector(get()) }
    single { BodyTextExtractor(get(), get()) }
}
