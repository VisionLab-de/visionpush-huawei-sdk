# Module VisionPush Huawei SDK

HMS Push Kit transport for the [VisionPush](https://visionpush.de) push
notification service — a thin add-on over the core `visionpush-android` SDK for
Huawei devices without Google Play Services.

It swaps only the push transport: the registration token comes from HMS Core
(not Firebase) and inbound messages arrive via an `HmsMessageService`. Everything
else — device registration, REST client, notification building, sealed-payload
(Mode A/B) decryption, tags, events, in-app messages — is the unchanged core SDK.

## Entry point

Call `VisionPushHms.initialize(context, appId, apiKey)` from
`Application.onCreate()` instead of `VisionPush.initialize`. Devices then register
with `platform = "huawei"` and the backend routes them through HMS Push Kit.

# Package de.visionlab.visionpush.hms

HMS-specific glue: the `VisionPushHms` facade (initialization + token handling)
and `VisionPushHmsMessagingService` (the HMS Push Kit message/token callbacks).
