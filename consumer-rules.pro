# ── VisionPush Huawei (HMS) SDK consumer ProGuard/R8 rules ────────────────────
# Applied automatically to apps that depend on visionpush-huawei.
#
# The core visionpush-android and HMS Push Kit artifacts ship their own consumer
# rules; these only cover this module's public surface and the manifest-referenced
# messaging service.

# Public API entry points (kept so reflection / Java callers resolve them).
-keep class de.visionlab.visionpush.hms.VisionPushHms { *; }

# Messaging service is instantiated by HMS Core via the manifest — keep it and any
# host-app subclass intact.
-keep class de.visionlab.visionpush.hms.VisionPushHmsMessagingService { *; }
-keep class * extends com.huawei.hms.push.HmsMessageService { *; }
