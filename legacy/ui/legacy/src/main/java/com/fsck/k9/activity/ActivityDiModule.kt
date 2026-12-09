package com.fsck.k9.activity

import app.k9mail.feature.launcher.FeatureLauncherExternalContract
import com.fsck.k9.ui.messageview.AttachmentLoadingController
import com.fsck.k9.ui.messageview.DefaultAttachmentLoadingController
import org.koin.dsl.module

internal val activityDiModule = module {
    single {
        MessageLoaderHelperFactory(
            messageViewInfoExtractorFactory = get(),
            messageReaderHtmlSettingsProvider = get(),
            messageComposerHtmlSettingsProvider = get(),
            accountManager = get(),
            messageExtractor = get(),
            messageCryptoStructureDetector = get(),
            logger = get(),
        )
    }
    factory<AttachmentLoadingController> {
        DefaultAttachmentLoadingController(messagingController = get())
    }
    single<FeatureLauncherExternalContract.AccountManageIdentitiesLauncher> {
        DefaultAccountManageIdentitiesLauncher()
    }
}
