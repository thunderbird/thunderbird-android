package com.fsck.k9.storage

import app.k9mail.legacy.mailstore.MessageStoreFactory
import com.fsck.k9.mailstore.SchemaDefinitionFactory
import com.fsck.k9.notification.NotificationStoreProvider
import com.fsck.k9.storage.messages.DefaultMessageStoreFactory
import com.fsck.k9.storage.notifications.K9NotificationStoreProvider
import org.koin.dsl.module

val legacyStorageDiModule = module {
    single<SchemaDefinitionFactory> { K9SchemaDefinitionFactory(logger = get()) }
    single<MessageStoreFactory> {
        DefaultMessageStoreFactory(
            accountManager = get(),
            localStoreProvider = get(),
            storageFilesProviderFactory = get(),
            basicPartInfoExtractor = get(),
            generalSettingsManager = get(),
            localMessageUidPrefixProvider = get(),
            logger = get(),
        )
    }
    single<NotificationStoreProvider> {
        K9NotificationStoreProvider(localStoreProvider = get())
    }
}
