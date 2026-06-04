pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        // AppGallery Connect Gradle plugin (com.huawei.agconnect → agcp) lives here.
        maven { url = uri("https://developer.huawei.com/repo/") }
    }
    plugins {
        id("com.android.library") version "8.2.2"
        id("org.jetbrains.kotlin.android") version "1.9.22"
        id("org.jetbrains.dokka") version "1.9.20"
    }
    resolutionStrategy {
        eachPlugin {
            // The AGConnect plugin is not on the Gradle Plugin Portal — map the
            // plugin id onto its artifact coordinate from the Huawei Maven repo.
            if (requested.id.id == "com.huawei.agconnect") {
                useModule("com.huawei.agconnect:agcp:1.9.1.301")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Huawei HMS (Push Kit, AGConnect core) artifacts.
        maven { url = uri("https://developer.huawei.com/repo/") }
        // visionpush-android is consumed as a published artifact. During local
        // development run `./gradlew publishToMavenLocal` in ../android first.
        mavenLocal()
    }
}

rootProject.name = "visionpush-huawei"
