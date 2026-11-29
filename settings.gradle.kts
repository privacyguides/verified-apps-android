// SPDX-FileCopyrightText: 2024-2025 soupslurpr
// SPDX-FileCopyrightText: 2026 Jonah Aragon
// SPDX-License-Identifier: ISC AND MIT

pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
// foojay-resolver-convention is left out on purpose: it can download non-free JDK binaries
// at build time, which breaks reproducible builds for F-Droid and IzzyOnDroid, and no
// project asks for a provisioned toolchain. Android Studio may offer to add it; don't.
// For the same reason there is no gradle/gradle-daemon-jvm.properties: the daemon runs
// on the build environment's JDK 17.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "VerifiedApps"
include(":app")
