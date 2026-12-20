// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Dustin Hebecker

pluginManagement {
    repositories {
        google()
        maven("https://repo1.maven.org/maven2") // Maven Central
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://repo1.maven.org/maven2") // Maven Central
    }
}
rootProject.name = "WeatherClock"
include(":app")
