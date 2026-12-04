package com.fsck.k9.job

import android.content.Context
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import kotlin.time.ExperimentalTime
import net.thunderbird.components.core.logging.Logger
import org.koin.core.qualifier.named
import org.koin.dsl.module

internal val jobDiModule = module {
    single { WorkManagerConfigurationProvider(workerFactory = get()) }
    single<WorkerFactory> { K9WorkerFactory() }
    single { WorkManager.getInstance(get<Context>()) }
    single {
        K9JobManager(
            workManager = get(),
            accountManager = get(),
            mailSyncWorkerManager = get(),
            syncDebugFileLogManager = get(),
            logger = get(),
        )
    }
    factory {
        @OptIn(ExperimentalTime::class)
        MailSyncWorkerManager(
            workManager = get(),
            clock = get(),
            syncDebugLogger = get<Logger>(named("syncDebug")),
            generalSettingsManager = get(),
            logger = get(),
        )
    }
    factory { (parameters: WorkerParameters) ->
        MailSyncWorker(
            messagingController = get(),
            accountManager = get(),
            context = get(),
            generalSettingsManager = get(),
            logger = get(),
            parameters = parameters,
        )
    }
    factory {
        FileLogLimitWorkManager(workManager = get())
    }
    factory { (parameters: WorkerParameters) ->
        SyncDebugWorker(
            context = get(),
            baseLogger = get<Logger>(),
            logExporter = get(),
            debugLogConfigurator = get(),
            generalSettingsManager = get(),
            parameters = parameters,
        )
    }
}
