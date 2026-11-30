import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services") apply false
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Keep demo builds and CI usable without committing the owner's Firebase configuration.
val firebaseConfigured = file("google-services.json").isFile
val localConfig = Properties().apply {
    rootProject.file("local.properties").takeIf { it.isFile }?.inputStream()?.use { load(it) }
}
val recaptchaSiteKey = localConfig.getProperty("appCheck.recaptchaSiteKey", "").trim()
require(recaptchaSiteKey.isEmpty() || recaptchaSiteKey.matches(Regex("[A-Za-z0-9_-]{20,200}"))) {
    "appCheck.recaptchaSiteKey must be a reCAPTCHA site key."
}
if (firebaseConfigured) {
    apply(plugin = "com.google.gms.google-services")
}

android {
    namespace = "app.pocketpacer.android"
    compileSdk = 37
    defaultConfig {
        applicationId = "app.pocketpacer.android"
        minSdk = 26
        targetSdk = 37
        versionCode = 14
        versionName = "0.2.12"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "FIREBASE_CONFIGURED", firebaseConfigured.toString())
        buildConfigField("String", "RECAPTCHA_SITE_KEY", "\"\"")
    }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            buildConfigField("String", "RECAPTCHA_SITE_KEY", "\"${recaptchaSiteKey}\"")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-ai")
    ksp("com.google.firebase:firebase-ai-ksp-processor:17.0.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.10.0")
    implementation("com.google.firebase:firebase-ai-ondevice:16.0.0-beta08")
    // Same version brought by the on-device SDK; expose typed AICore error codes to diagnostics.
    implementation("com.google.mlkit:genai-common:1.0.0-beta5")
    releaseImplementation("com.google.firebase:firebase-appcheck-recaptcha")
    debugImplementation("com.google.firebase:firebase-appcheck-debug")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.09.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // Current stable Espresso reflects into InputManager.getInstance(), removed on API 37.
    // Preview test dependencies affect only the instrumentation APK, never the application.
    androidTestImplementation("androidx.test.ext:junit:1.4.0-alpha04")
    androidTestImplementation("androidx.test:runner:1.8.0-alpha04")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.8.0-alpha04")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
