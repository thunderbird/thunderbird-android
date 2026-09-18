plugins {
    id(ThunderbirdPlugins.Library.androidCompose)
}

android {
    namespace = "net.thunderbird.feature.navigation.drawer.api"
    resourcePrefix = "navigation_drawer_"
}

dependencies {
    implementation(projects.feature.mail.folder.api)
}

codeCoverage {
    lineCoverage = 0
}

dependencies {
    api(projects.feature.account.api)
    api(projects.feature.mail.folder.api)
}
