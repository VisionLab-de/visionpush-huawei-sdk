package de.visionlab.visionpush.hms

import android.content.Context
import android.util.Log
import com.huawei.agconnect.config.AGConnectServicesConfig
import com.huawei.hms.aaid.HmsInstanceId
import de.visionlab.visionpush.VisionPush
import de.visionlab.visionpush.VisionPushConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Entry point for VisionPush on Huawei devices (HMS Push Kit transport).
 *
 * Call [initialize] **instead of** `VisionPush.initialize` on devices that use
 * HMS (no Google Play Services). It does exactly three things on top of the core
 * SDK and then hands off to it:
 *
 *  1. Marks this device's [VisionPushConfig.platform] as `"huawei"`, so the
 *     backend routes its pushes through HMS Push Kit instead of FCM.
 *  2. Installs an HMS push-token provider ([VisionPush.pushTokenProvider]) so the
 *     core registrar fetches the token from HMS Core, never from Firebase.
 *  3. Wires the HMS messaging service's sealed-key provider to this device's keys.
 *
 * Everything else — device registration, the REST API client, notification
 * building, sealed-payload (Mode A/B) decryption, tags, events, in-app messages —
 * is the unchanged core `visionpush-android` code, so behaviour is identical to
 * the FCM build.
 *
 * After [initialize] the full [VisionPush] API is available as usual
 * (`VisionPush.setNotificationHandler`, `VisionPush.trackEvent`, …).
 *
 * **Prerequisite:** the host app must ship an `agconnect-services.json`
 * (downloaded from AppGallery Connect) at its module root, and apply the
 * `com.huawei.agconnect` Gradle plugin (this module already depends on it).
 */
object VisionPushHms {

    private const val TAG = "VP.Hms"

    /** HMS token scope for Push Kit registration tokens. */
    private const val TOKEN_SCOPE = "HCM"

    /**
     * Initializes VisionPush with HMS as the push transport, using a pre-built
     * [VisionPushConfig]. The config's `platform` is forced to `"huawei"`.
     *
     * @param context     Any context; only the application context is retained.
     * @param config      VisionPush configuration (appId, apiKey, …).
     * @param initialTags Tags to attach to this device on first registration.
     */
    @JvmStatic
    @JvmOverloads
    fun initialize(
        context: Context,
        config: VisionPushConfig,
        initialTags: Map<String, String> = emptyMap()
    ) {
        val appContext = context.applicationContext

        // Route through HMS: platform tag + token source. Keep an explicit copy so
        // a caller passing platform="android" by mistake still ends up on HMS.
        val hmsConfig = if (config.platform == "huawei") config else config.copy(platform = "huawei")

        VisionPush.pushTokenProvider = { fetchHmsToken(appContext) }
        VisionPushHmsMessagingService.sealedKeysProvider = { VisionPush.sealedDeviceKeys }

        VisionPush.initializeWithConfig(appContext, hmsConfig, initialTags)
    }

    /**
     * Convenience overload mirroring `VisionPush.initialize(context, appId, apiKey, …)`.
     *
     * @param context         Any context; only the application context is retained.
     * @param appId           UUID identifying the VisionPush application.
     * @param apiKey          Secret key with prefix `vp_live_` or `vp_test_`.
     * @param logLevel        SDK console verbosity (default: WARN).
     * @param consentRequired When true, no data is sent until consent is granted.
     */
    @JvmStatic
    @JvmOverloads
    fun initialize(
        context: Context,
        appId: String,
        apiKey: String,
        logLevel: VisionPushConfig.LogLevel = VisionPushConfig.LogLevel.WARN,
        consentRequired: Boolean = false
    ) {
        initialize(
            context,
            VisionPushConfig(
                appId = appId,
                apiKey = apiKey,
                logLevel = logLevel,
                consentRequired = consentRequired,
                platform = "huawei"
            )
        )
    }

    /**
     * Fetches the current HMS Push token off the main thread.
     *
     * Reads the HMS `app_id` from the bundled `agconnect-services.json` and asks
     * HMS Core for a token in the [TOKEN_SCOPE] scope. Returns `null` when HMS Core
     * is unavailable, the config is missing, or the token cannot be obtained — the
     * core registrar then schedules a WorkManager retry, and HMS will also push a
     * token via [VisionPushHmsMessagingService.onNewToken] once it becomes ready.
     */
    // AGConnectServicesConfig.getString("client/app_id") is annotated @Deprecated in
    // recent AGConnect releases but remains the documented way to read the HMS app_id
    // for getToken across the versions this SDK targets — suppress until the
    // replacement API is stable across our supported AGConnect range.
    @Suppress("DEPRECATION")
    suspend fun fetchHmsToken(context: Context): String? = withContext(Dispatchers.IO) {
        try {
            val appId = AGConnectServicesConfig.fromContext(context).getString("client/app_id")
            if (appId.isNullOrBlank()) {
                Log.e(TAG, "HMS app_id missing — is agconnect-services.json present in the host app?")
                return@withContext null
            }
            HmsInstanceId.getInstance(context).getToken(appId, TOKEN_SCOPE)
                ?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            // ApiException etc. — HMS Core not installed / no network / throttled.
            Log.e(TAG, "HMS token fetch failed: ${e.message}")
            null
        }
    }

    /**
     * Deletes this device's HMS Push token (call on logout for good hygiene).
     *
     * Best-effort and safe to ignore failures; the backend record is removed
     * separately by `VisionPush.logout()` / `VisionPush.deleteDevice()`.
     */
    @Suppress("DEPRECATION") // AGConnectServicesConfig — see fetchHmsToken note.
    suspend fun deleteHmsToken(context: Context) {
        withContext(Dispatchers.IO) {
            try {
                val appId = AGConnectServicesConfig.fromContext(context).getString("client/app_id")
                if (!appId.isNullOrBlank()) {
                    HmsInstanceId.getInstance(context).deleteToken(appId, TOKEN_SCOPE)
                }
                Unit
            } catch (e: Exception) {
                Log.w(TAG, "HMS token deletion failed (ignored): ${e.message}")
                Unit
            }
        }
    }
}
