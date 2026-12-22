plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.mercurysama.themask"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.mercurysama.themask"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "0.2.3"
    }
    val devKey = System.getenv("THE_MASK_DEBUG_KEYSTORE")
    if (!devKey.isNullOrBlank()) {
        signingConfigs.getByName("debug") { storeFile = file(devKey); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies { testImplementation("junit:junit:4.13.2") }
