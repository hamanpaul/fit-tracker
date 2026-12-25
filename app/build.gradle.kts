import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

base.archivesName = "fit-tracker"

val version = rootProject.file("VERSION").readText().trim()

// 手機只接受同一把金鑰簽的更新，所以正式版固定用一把，放在 repo 外面（docs/release.md）。
// 沒有這把金鑰時只產出裝不上去的未簽章 APK，不改用別把。
val signing = File(System.getProperty("user.home"), ".config/fit-tracker/signing.properties")

android {
    // namespace 與 applicationId 沿用改名前的值：applicationId 一換，手機會視為另一個 app，既有訓練紀錄讀不到。
    namespace = "com.hamanpaul.healthintegrator"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.hamanpaul.healthintegrator"
        minSdk = 26
        targetSdk = 34
        versionCode = version.split(".").map(String::toInt).let { (major, minor, patch) -> major * 10_000 + minor * 100 + patch }
        versionName = version
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if (signing.exists()) {
        val key = Properties().apply { signing.inputStream().use(::load) }
        signingConfigs.create("release") {
            storeFile = signing.resolveSibling(key.getProperty("storeFile"))
            storePassword = key.getProperty("storePassword")
            keyAlias = key.getProperty("keyAlias")
            keyPassword = key.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.kotlinx.coroutines.test)
}
