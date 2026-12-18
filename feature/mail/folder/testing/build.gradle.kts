plugins {
    id(ThunderbirdPlugins.Library.kmp)
}

kotlin {
    android {
        namespace = "net.thunderbird.feature.mail.folder.testing"
    }
    sourceSets {
        commonMain.dependencies {
            api(projects.feature.account.api)
            api(projects.feature.mail.folder.api)
        }
    }
}

codeCoverage {
    branchCoverage = 0
    lineCoverage = 0
}
