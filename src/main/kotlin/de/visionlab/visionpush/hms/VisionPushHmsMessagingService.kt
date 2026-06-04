package de.visionlab.visionpush.hms

import android.util.Log
import com.huawei.hms.push.HmsMessageService
import com.huawei.hms.push.RemoteMessage
import de.visionlab.visionpush.VisionPush
import de.visionlab.visionpush.VisionPushNotification
import de.visionlab.visionpush.VisionPushSeal

/**
 * HMS Push Kit service that handles incoming push messages and token rotation.
 *
 * This is the Huawei counterpart of the core SDK's `VisionPushMessagingService`
 * (FCM). It is registered in the SDK manifest for the
 * `com.huawei.push.action.MESSAGING_EVENT` action and receives:
 *
 * 1. **[onMessageReceived]** – fires for every VisionPush data message (HMS data
 *    messages always reach the app, foreground or background, mirroring the
 *    FCM data-only approach). The raw payload is forwarded into the **shared**
 *    [VisionPush.handleRemoteData] pipeline, so unsealing, parsing, caching and
 *    display are byte-for-byte identical to the FCM path.
 *
 * 2. **[onNewToken]** – fires whenever HMS rotates the push token. Forwarded to
 *    [VisionPush.handleNewToken], which re-registers the device (or schedules a
 *    WorkManager sync if the SDK is not yet initialized).
 *
 * ## Payload shape
 *
 * HMS delivers a data message as a single JSON string ([RemoteMessage.getData]),
 * whereas FCM nests the same JSON under a `vp_payload` key in a map. The VisionPush
 * worker sends the bare `vp_payload` object as the HMS data string, so this service
 * re-wraps it into the FCM-shaped map (`{"vp_payload": <json>}`) before handing it
 * to the shared pipeline — no duplicated parse/unseal logic.
 *
 * ## Subclassing
 *
 * Host apps that already extend [HmsMessageService] can subclass this service and
 * call `super`, then update the manifest `<service>` entry to their subclass.
 */
open class VisionPushHmsMessagingService : HmsMessageService() {

    /**
     * Called by HMS Core when a message is received.
     *
     * Non-VisionPush and empty messages are ignored (and remain available to
     * host-app subclasses via `super.onMessageReceived(message)`).
     */
    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)

        val raw = message.data
        if (raw.isNullOrEmpty()) {
            Log.d(TAG, "HMS message carries no data payload – skipping.")
            return
        }

        // HMS data == the bare vp_payload JSON object. Re-wrap into the FCM-shaped
        // map so the single shared receive pipeline (unseal → parse → cache →
        // dispatch) handles FCM and HMS identically. Fail-closed for sealed pushes
        // when keys are unavailable.
        val data = mapOf(VisionPushNotification.FCM_DATA_KEY to raw)
        VisionPush.handleRemoteData(data, sealedKeysProvider?.invoke())
    }

    /**
     * Called by HMS Core when the push token is refreshed.
     *
     * Delegates to the shared token pipeline: immediate re-registration when the
     * SDK is initialized, otherwise a WorkManager sync scheduled for after
     * [VisionPushHms.initialize] runs.
     */
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) {
            Log.w(TAG, "HMS onNewToken delivered an empty token – ignoring.")
            return
        }
        VisionPush.handleNewToken(applicationContext, token)
    }

    companion object {
        private const val TAG = "VP.HmsService"

        /**
         * Supplies this device's sealed-payload keys so a sealed push (Mode A/B)
         * can be decrypted in [onMessageReceived]. [VisionPushHms.initialize] wires
         * this to `{ VisionPush.sealedDeviceKeys }`. If unset or it returns null,
         * sealed pushes keep their neutral placeholder content (fail closed).
         */
        @JvmStatic
        var sealedKeysProvider: (() -> VisionPushSeal.DeviceKeys?)? = null
    }
}
