plugins {
    id(ThunderbirdPlugins.Library.kmp)
}

kotlin {
    android {
        namespace = "net.thunderbird.feature.search.legacy"
    }
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.mail.account.api)
            implementation(projects.feature.mail.folder.api)
            implementation(projects.feature.mail.message.api)
        }
    }
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
