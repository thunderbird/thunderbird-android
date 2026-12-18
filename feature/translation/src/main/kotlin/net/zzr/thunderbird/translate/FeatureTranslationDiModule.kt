package net.zzr.thunderbird.translate

import net.zzr.thunderbird.translate.api.TranslationManagerApi
import net.zzr.thunderbird.translate.internal.TranslationManager
import net.zzr.thunderbird.translate.providers.GoogleTranslateProvider
import net.zzr.thunderbird.translate.settings.TranslationSettingsStore
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val featureTranslationDiModule = module {
    single { TranslationSettingsStore(androidContext()) }
    single {
        TranslationManager(
            store = get(),
            client = GoogleTranslateProvider.defaultClient(),
        )
    }
    single<TranslationManagerApi> { get<TranslationManager>() }
}
