plugins {
    id(ThunderbirdPlugins.Library.android)
}

android {
    namespace = "app.k9mail.legacy.message"
}

dependencies {
    api(projects.feature.mail.folder.api)

    implementation(projects.core.android.account)
    implementation(projects.feature.search.implLegacy)

    implementation(projects.mail.common)
    implementation(projects.backend.api)
}

codeCoverage {
    branchCoverage = 50
    lineCoverage = 33
}
