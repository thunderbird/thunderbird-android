plugins {
    id(ThunderbirdPlugins.Library.androidCompose)
}

android {
    namespace = "net.thunderbird.feature.mail.message.composer.internal"
}

dependencies {
    implementation(projects.feature.mail.message.composer.api)

    implementation(libs.ksoup)
    implementation(projects.core.common)
    implementation(projects.core.preference.api)
    implementation(projects.core.ui.compose.common)
    implementation(projects.core.ui.contract)
    implementation(projects.core.ui.theme.api)

    testImplementation(projects.core.ui.compose.testing)
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
