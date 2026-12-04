plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "org.fosssuite"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.fosssuite"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        // Release is deliberately left unsigned here. CI signs it afterwards with apksigner (see
        // .github/workflows/release.yml), so the Gradle output is the same bytes F-Droid builds and
        // compares against, which is what makes the build reproducible.
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            // Keeps the git revision out of META-INF so the APK does not depend on checkout state.
            vcsInfo.include = false
        }
        // For testing speed on a real phone. Same optimisation as release (R8 shrinking, not debuggable),
        // but signed with the debug key so it installs. Debug builds are much slower in Compose,
        // so judge scrolling on this one, never on the debug APK. Not for distribution.
        create("preview") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }

    testOptions {
        unitTests.all { it.testLogging { showStandardStreams = true } }
    }

    // Reproducible builds matter for F-Droid inclusion: no dependency metadata blobs.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    // Material 3 Expressive APIs (MaterialExpressiveTheme, MotionScheme.expressive, LoadingIndicator,
    // wavy progress, MaterialShapes) are internal in 1.4.0 and public from 1.5.0-alpha. 1.5.0 stable needs compileSdk 37, so we
    // stay on an early alpha until AGP and compileSdk move. Pinned explicitly
    // so the BOM cannot downgrade it.
    implementation("androidx.compose.material3:material3:1.5.0-alpha04")
    implementation("androidx.compose.ui:ui")
    // Icons for categories, bundles and install states. Debug builds are not shrunk, so the size is fine.
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Streaming JSON reader for the large F-Droid index (reads tens of MB without building a tree).
    implementation("com.google.code.gson:gson:2.11.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
