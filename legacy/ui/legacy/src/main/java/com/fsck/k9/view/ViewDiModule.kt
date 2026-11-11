package com.fsck.k9.view

import com.fsck.k9.helper.ReplyToParser
import com.fsck.k9.mail.Message
import com.fsck.k9.mailstore.AttachmentResolver
import com.fsck.k9.message.LegacyReplyActionStrategy
import com.fsck.k9.ui.helper.RelativeDateTimeFormatter
import com.fsck.k9.view.MessageWebView.OnPageFinishedListener
import kotlin.time.ExperimentalTime
import net.thunderbird.core.android.account.LegacyAccount
import net.thunderbird.feature.mail.message.reader.api.strategy.ReplyActionStrategy
import org.koin.dsl.module

internal val viewDiModule = module {
    single { WebViewConfigProvider(themeManager = get(), generalSettingsManager = get()) }
    factory {
        @OptIn(ExperimentalTime::class)
        RelativeDateTimeFormatter(context = get(), clock = get())
    }
    factory { ReplyToParser(get()) }
    factory<ReplyActionStrategy<LegacyAccount, Message>> {
        LegacyReplyActionStrategy(
            replyRoParser = get(),
        )
    }
    factory { (attachmentResolver: AttachmentResolver?, onPageFinishedListener: OnPageFinishedListener?) ->
        K9WebViewClient(
            clipboardManager = get(),
            attachmentResolver = attachmentResolver,
            onPageFinishedListener = onPageFinishedListener,
            logger = get(),
        )
    }
    factory { WebViewClientFactory() }
    factory { UserInputEmailAddressParser(logger = get()) }
}
