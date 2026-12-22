plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.clipforge.ai"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.clipforge.ai"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }
}

dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
