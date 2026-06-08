/**
 * VisionPush Huawei (HMS) SDK – Module-level Gradle build script (Kotlin DSL)
 *
 * A thin HMS Push Kit add-on on top of the core `visionpush-android` SDK. It
 * reuses all of the core SDK's registration, API, notification, sealed-payload
 * and model logic and only swaps the *transport*: the push token comes from HMS
 * (not Firebase) and inbound messages arrive through an [HmsMessageService]
 * instead of a FirebaseMessagingService. Devices registered through this module
 * report `platform = "huawei"`, so the backend routes them via HMS Push Kit.
 *
 * Targets Android API 21+. Requires the host app to ship an
 * `agconnect-services.json` (from AppGallery Connect) at its module root.
 */

import java.net.URI

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    // Processes the host app's agconnect-services.json (HMS app_id, etc.).
    id("com.huawei.agconnect")
    id("maven-publish")
    id("org.jetbrains.dokka")
}

android {
    namespace = "de.visionlab.visionpush.hms"
    compileSdk = 34

    defaultConfig {
        minSdk = 21
        targetSdk = 34

        buildConfigField("String", "VISIONPUSH_HMS_SDK_VERSION", "\"1.0.0\"")

        consumerProguardFiles("consumer-rules.pro")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf("-Xjvm-default=all")
    }

    publishing {
        singleVariant("release") {
            withSourcesJar()
            withJavadocJar()
        }
    }
}

dependencies {
    // ── VisionPush Android core ───────────────────────────────────────────────
    // `api` so host apps get the full VisionPush surface (setNotificationHandler,
    // trackEvent, tags, …) alongside VisionPushHms. Firebase arrives transitively
    // on the *runtime* classpath only (visionpush-android declares it as
    // `implementation`); it is never invoked on an HMS device because the token
    // provider is overridden — see DeviceRegistrar.fetchToken.
    api("de.visionlab:visionpush-android:1.0.0")

    // ── Huawei Push Kit + AppGallery Connect core ────────────────────────────
    implementation("com.huawei.hms:push:6.12.0.300")
    implementation("com.huawei.agconnect:agconnect-core:1.9.1.301")

    // ── Kotlin Coroutines (token fetch off the main thread) ──────────────────
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // ── Unit tests ────────────────────────────────────────────────────────────
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
}

// ── Dokka API documentation ───────────────────────────────────────────────────
tasks.withType<org.jetbrains.dokka.gradle.DokkaTask>().configureEach {
    dokkaSourceSets {
        named("main") {
            moduleName.set("VisionPush Huawei SDK")
            includes.from("Module.md")
            sourceLink {
                localDirectory.set(file("src/main/kotlin"))
                remoteUrl.set(URI("https://github.com/visionlab-de/visionpush/tree/main/sdks/huawei/src/main/kotlin").toURL())
                remoteLineSuffix.set("#L")
            }
        }
    }
}

// ── Maven publication ─────────────────────────────────────────────────────────
publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "de.visionlab"
            artifactId = "visionpush-huawei"
            version = "1.0.0"

            afterEvaluate {
                from(components["release"])
            }

            pom {
                name.set("VisionPush Huawei SDK")
                description.set("Huawei HMS Push Kit transport for the VisionPush push notification service.")
                url.set("https://visionpush.de")

                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }

                developers {
                    developer {
                        id.set("visionlab")
                        name.set("VisionLab GmbH & Co. KG")
                        email.set("sdk@visionpush.de")
                    }
                }
            }
        }
    }

    repositories {
        mavenLocal()
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/visionlab-de/visionpush")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: project.findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN") ?: project.findProperty("gpr.token") as String?
            }
        }
    }
}
