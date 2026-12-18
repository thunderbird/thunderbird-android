plugins {
    id(ThunderbirdPlugins.Library.androidCompose)
}

android {
    namespace = "net.zzr.thunderbird.translate"
    resourcePrefix = "tt_"

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }
}

dependencies {
    implementation(projects.core.ui.compose.common)
    implementation(libs.jetbrains.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.preference)
    implementation(libs.okhttp)
    implementation(libs.jsoup)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.koin.android)
    implementation(libs.koin.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
