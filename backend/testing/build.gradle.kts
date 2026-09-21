plugins {
    id(ThunderbirdPlugins.Library.jvm)
    alias(libs.plugins.android.lint)
}

dependencies {
    implementation(projects.backend.api)
    implementation(projects.core.common)
    implementation(projects.feature.mail.folder.api)

    implementation(libs.okio)
    implementation(libs.assertk)
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
