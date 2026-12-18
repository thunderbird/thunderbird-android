plugins {
    id(ThunderbirdPlugins.Library.androidCompose)
    alias(libs.plugins.tb.piisafe)
}

android {
    namespace = "net.thunderbird.app.common"

    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(projects.appComposition)

    api(projects.legacy.common)
    api(projects.legacy.ui.legacy)

    api(projects.feature.account.core)
    api(projects.feature.account.internal)
    api(projects.feature.launcher)
    api(projects.feature.navigation.drawer.api)

    implementation(projects.legacy.core)
    implementation(projects.legacy.ui.base)
    implementation(projects.core.android.account)
    implementation(projects.core.android.common)

    implementation(libs.tb.mobile.components.core.logging.file)
    implementation(libs.filekit.core)
    implementation(projects.core.logging.internal)
    implementation(projects.core.configstore.api)
    implementation(projects.core.configstore.implBackend)

    implementation(projects.core.featureflag)
    implementation(projects.core.file)

    implementation(projects.core.ui.setting.api)
    implementation(projects.core.ui.setting.implDialog)
    implementation(projects.core.ui.legacy.theme2.common)

    implementation(projects.feature.account.avatar.api)
    implementation(projects.feature.account.avatar.impl)
    implementation(projects.feature.account.settings.api)
    implementation(projects.feature.account.setup)
    implementation(projects.feature.changelog.internal)
    implementation(projects.feature.funding.api)
    implementation(projects.feature.mail.account.api)
    implementation(projects.feature.mail.message.composer.internal)
    implementation(projects.feature.migration.provider)
    implementation(projects.feature.navigation.drawer.dropdown)
    implementation(projects.feature.notification.api)
    implementation(projects.feature.widget.messageList)

    implementation(projects.feature.mail.message.api)
    implementation(projects.feature.mail.message.export.api)
    implementation(projects.feature.mail.message.export.implEml)
    implementation(projects.feature.mail.message.list.api)
    implementation(projects.feature.mail.message.reader.api)

    implementation(projects.mail.protocols.imap)
    implementation(projects.backend.imap)

    implementation(projects.feature.thundermail.api)
    implementation(projects.feature.thundermail.internal)

    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.lifecycle.process)

    implementation(libs.okio)

    testImplementation(projects.core.android.account.fake)
    testImplementation(projects.feature.account.fake)
    testImplementation(projects.feature.mail.folder.testing)
    testImplementation(projects.core.testing)
    testImplementation(projects.core.android.testing)
    testImplementation(projects.core.configstore.testing)
    testImplementation(projects.legacy.storage)

    testImplementation(libs.mockito.kotlin)
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
