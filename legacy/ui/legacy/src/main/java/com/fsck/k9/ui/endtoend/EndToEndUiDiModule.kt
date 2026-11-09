package com.fsck.k9.ui.endtoend

import androidx.lifecycle.LifecycleOwner
import org.koin.core.module.dsl.viewModel
import org.koin.core.parameter.parametersOf
import org.koin.dsl.module

internal val endToEndUiDiModule = module {
    factory { AutocryptSetupMessageLiveEvent(get(), get()) }
    factory { AutocryptSetupTransferLiveEvent(get(), get()) }
    factory { (lifecycleOwner: LifecycleOwner, autocryptTransferView: AutocryptKeyTransferActivity) ->
        AutocryptKeyTransferPresenter(
            lifecycleOwner,
            get { parametersOf(lifecycleOwner) },
            get(),
            get(),
            autocryptTransferView,
            get(),
        )
    }
    viewModel { AutocryptKeyTransferViewModel(get(), get()) }
}
