plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.fodorico.turnos"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "com.fodorico.turnos"
        minSdk = 29
        targetSdk = 37
        versionCode = 123
        versionName = "0.123.0"
    }

    // Releases are signed with a stable key kept outside the repo (CI reads it from the Actions
    // secrets), so a new APK installs as an update over the previous one.
    signingConfigs {
        create("release") {
            providers.gradleProperty("TURNOS_RELEASE_STORE_FILE").orNull?.let { storeFile = file(it) }
            storePassword = providers.gradleProperty("TURNOS_RELEASE_STORE_PASSWORD").orNull
            keyAlias = providers.gradleProperty("TURNOS_RELEASE_KEY_ALIAS").orNull
            keyPassword = providers.gradleProperty("TURNOS_RELEASE_KEY_PASSWORD").orNull
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Screenshots of the screens only when asked for (-Pshots=true), as in the Screenshots
        // workflow: they draw with Robolectric's native graphics, which is slower.
        unitTests.all {
            val shots = providers.gradleProperty("shots").orNull == "true"
            it.systemProperty("shots", shots.toString())
            it.systemProperty("roborazzi.test.record", shots.toString())
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)

    testImplementation(libs.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// A failing test prints its whole message in the CI log.
tasks.withType<Test>().configureEach {
    testLogging {
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        events("failed")
    }
}
