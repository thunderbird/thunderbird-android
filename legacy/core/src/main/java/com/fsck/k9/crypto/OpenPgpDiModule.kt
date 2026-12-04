package com.fsck.k9.crypto

import androidx.lifecycle.LifecycleOwner
import org.koin.dsl.module
import org.openintents.openpgp.OpenPgpApiManager

internal val openPgpDiModule = module {
    factory { (lifecycleOwner: LifecycleOwner) ->
        OpenPgpApiManager(get(), lifecycleOwner, get())
    }
}
