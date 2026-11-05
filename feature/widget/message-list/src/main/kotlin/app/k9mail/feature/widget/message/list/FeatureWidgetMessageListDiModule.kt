package app.k9mail.feature.widget.message.list

import org.koin.dsl.module

val featureWidgetMessageListDiModule = module {
    single {
        MessageListWidgetManager(
            context = get(),
            messageListRepository = get(),
            config = get(),
            logger = get(),
        )
    }
    factory {
        MessageListLoader(
            accountManager = get(),
            messageListRepository = get(),
            messageHelper = get(),
            messageListPreferencesManager = get(),
            outboxFolderManager = get(),
            logger = get(),
        )
    }
}
