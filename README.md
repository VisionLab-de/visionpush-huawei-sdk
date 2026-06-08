# VisionPush Huawei (HMS) SDK

> **Status: Beta** — a functional HMS Push Kit transport, but not yet covered by automated tests or a CI release. Usable today; treat as beta until both land. See the [SDK maturity matrix](../MATURITY.md).

Push notifications for **Huawei devices without Google Play Services**, powered by
[HMS Push Kit](https://developer.huawei.com/consumer/en/hms/huawei-pushkit/).

This module is a thin transport add-on over the core
[`visionpush-android`](../android) SDK. It reuses **all** of the core logic —
device registration, the REST API client, notification building, sealed-payload
(end-to-end encryption, Mode A/B), tags, events and in-app messages — and only
swaps the push transport:

| | Core SDK (FCM) | Huawei SDK (HMS) |
|---|---|---|
| Token source | Firebase (`FirebaseMessaging`) | HMS Core (`HmsInstanceId`) |
| Inbound service | `FirebaseMessagingService` | `HmsMessageService` |
| Registered `platform` | `"android"` | `"huawei"` |
| Backend routing | FCM v1 | HMS Push Kit |

Because the receive pipeline is shared, a sealed (E2E-encrypted) push decrypts and
displays **identically** on FCM and HMS.

---

## 1. Prerequisites

1. A Huawei [AppGallery Connect](https://developer.huawei.com/consumer/en/service/josp/agc/index.html)
   project with **Push Kit** enabled.
2. The project's `agconnect-services.json`, placed at your **app module root**
   (e.g. `app/agconnect-services.json`). This file carries the HMS `app_id` the
   SDK needs to fetch a token.
3. The core `visionpush-android` artifact available to Gradle. During local
   development, publish it once:
   ```bash
   cd sdks/android && ./gradlew publishToMavenLocal
   ```

## 2. Gradle setup

**Project-level `settings.gradle.kts`** (or root `build.gradle` repositories) — add
the Huawei Maven repo and the AGConnect plugin mapping:

```kotlin
pluginManagement {
    repositories {
        google(); mavenCentral(); gradlePluginPortal()
        maven { url = uri("https://developer.huawei.com/repo/") }
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.huawei.agconnect") {
                useModule("com.huawei.agconnect:agcp:1.9.1.301")
            }
        }
    }
}
dependencyResolutionManagement {
    repositories {
        google(); mavenCentral()
        maven { url = uri("https://developer.huawei.com/repo/") }
        mavenLocal() // for visionpush-android during development
    }
}
```

**App-level `build.gradle.kts`:**

```kotlin
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("com.huawei.agconnect")            // processes agconnect-services.json
}

dependencies {
    implementation("de.visionlab:visionpush-huawei:1.0.0")
    // visionpush-android + HMS Push Kit arrive transitively.
}
```

> The core SDK pulls Firebase in transitively (runtime only). It is never invoked
> on an HMS device because the token provider is overridden. A pure-HMS build that
> wants to drop Firebase entirely can add
> `exclude(group = "com.google.firebase")` to the dependency — only do so if your
> app never runs the FCM path.

## 3. Initialize

Call `VisionPushHms.initialize` from `Application.onCreate()` — **instead of**
`VisionPush.initialize`:

```kotlin
import de.visionlab.visionpush.hms.VisionPushHms

class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        VisionPushHms.initialize(
            context = this,
            appId   = "YOUR-VISIONPUSH-APP-UUID",
            apiKey  = "vp_live_xxxxxxxxxxxxxxxx"
        )
    }
}
```

Or with a full config:

```kotlin
VisionPushHms.initialize(
    this,
    VisionPushConfig(
        appId = "…",
        apiKey = "…",
        consentRequired = true        // platform is forced to "huawei" internally
    )
)
```

That's it. After initialization the **entire** `VisionPush` API works exactly as on
the FCM build:

```kotlin
VisionPush.setNotificationHandler { notification -> /* … */ }
VisionPush.updateTags(mapOf("plan" to "pro"))
VisionPush.trackEvent("checkout_started")
```

## 4. Sealed payloads (E2E encryption)

No extra work. `VisionPushHms.initialize` wires the HMS messaging service to this
device's sealed keys, so Mode A / Mode B pushes decrypt on-device through the same
code path as FCM. If keys are unavailable the push fails closed to the server's
neutral placeholder (never the ciphertext, never a crash).

## 5. Logout

```kotlin
lifecycleScope.launch {
    VisionPush.logout()                 // clears backend registration + local state
    VisionPushHms.deleteHmsToken(this@MyActivity)  // optional token hygiene
}
```

## 6. Custom message handling (advanced)

To run your own logic on top of VisionPush, subclass the service and point the
manifest at your subclass:

```kotlin
class MyHmsService : VisionPushHmsMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)   // VisionPush handling first
        // … your additional handling …
    }
}
```

```xml
<service android:name=".MyHmsService" android:exported="false">
    <intent-filter>
        <action android:name="com.huawei.push.action.MESSAGING_EVENT" />
    </intent-filter>
</service>
```

---

## How it works

`VisionPushHms.initialize` does three things, then delegates to the core SDK:

1. Sets `VisionPushConfig.platform = "huawei"` → the device registers as a Huawei
   device and the backend dispatches via HMS Push Kit (`batch_huawei` worker).
2. Installs `VisionPush.pushTokenProvider` → the core `DeviceRegistrar` fetches the
   token from `HmsInstanceId` instead of Firebase (no FCM code runs).
3. Sets `VisionPushHmsMessagingService.sealedKeysProvider = { VisionPush.sealedDeviceKeys }`.

Inbound HMS data messages (a single JSON string == the `vp_payload` object) are
re-wrapped into the FCM-shaped map and handed to the shared
`VisionPush.handleRemoteData(...)` pipeline — so unsealing, parsing, caching and
display are the exact same code as FCM.

## License

MIT © VisionLab
