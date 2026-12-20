// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker
// Additional terms under GPLv3 section 7 apply; see NOTICE.

import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Optional release signing: values are read from keystore.properties (not committed)
// or from environment variables, so a stable key can be used for updates.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signingValue(key: String, env: String): String? =
    keystoreProps.getProperty(key) ?: System.getenv(env)

android {
    namespace = "io.github.hebecked.weatherclock"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "io.github.hebecked.weatherclock"
        minSdk = 31
        targetSdk = 37
        versionCode = 7
        versionName = "1.3.1"
    }

    signingConfigs {
        create("release") {
            val storePath = signingValue("storeFile", "WC_STORE_FILE")
            if (storePath != null) {
                storeFile = rootProject.file(storePath)
                storePassword = signingValue("storePassword", "WC_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "WC_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "WC_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val release = signingConfigs.getByName("release")
            signingConfig = if (release.storeFile != null) release else signingConfigs.getByName("debug")
        }
    }

    androidResources {
        // Only ship the languages the app is translated to (drops ~80 library locales).
        localeFilters += listOf("en", "de")
    }

    lint {
        disable += setOf("NewerVersionAvailable", "GradleDependency", "AndroidGradlePluginVersion")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.logging.enabled", "false")
                // ./gradlew testDebugUnitTest -PliveApi  runs the tests against the real Open-Meteo API
                it.systemProperty("liveApi", project.hasProperty("liveApi").toString())
                // ./gradlew testDebugUnitTest -Pshowcase  also renders the preview images into build/showcase
                it.systemProperty("showcase", project.hasProperty("showcase").toString())
            }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "DebugProbesKt.bin")
    }

    dependenciesInfo {
        // No Google-encrypted dependency metadata blob in the APK.
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.androidx.test.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
