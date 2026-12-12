plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.bahman.vectorx"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.bahman.vectorx"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "1.3"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}
configurations.configureEach {
    resolutionStrategy.force(
        "androidx.camera:camera-core:1.3.4",
        "androidx.camera:camera-camera2:1.3.4",
        "androidx.camera:camera-lifecycle:1.3.4",
        "androidx.camera:camera-view:1.3.4"
    )
}

dependencies {
    val cameraXVersion = "1.3.4"
    implementation("androidx.camera:camera-core:$cameraXVersion")
    implementation("androidx.camera:camera-camera2:$cameraXVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraXVersion")
    implementation("androidx.camera:camera-view:$cameraXVersion")
    implementation("com.google.mlkit:face-detection:16.1.7")
}