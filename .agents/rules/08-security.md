# Module 8: Security, Privacy & System Permissions (`SECURITY`)

**Applicability:** AndroidManifest configurations, platform components, DND / Zen policies, and permissions in `spring-launcher-app`.  
**Key Enforcement:** Manifest checks, secret scanners, Android Lint security checks.  
**Review Gate:** Automated (Stage 1) & Review Gate (Stage 3).

---

## Overview

As a custom home screen interface managing Zen (Do Not Disturb) policy rules, notification filtering, contact access, and system appearance, Fairphone Moments requires strict adherence to Android platform security guidelines and permission governance.

---

## Rules

### Rule 8.1: Android Permissions & System Policies
- **Minimal Permissions:** Only request permissions strictly necessary for launcher functionality.
- **Runtime Consent & System Checks:**
  - **Contacts:** Verify `READ_CONTACTS` before querying contacts via `DeviceContactDataSource`.
  - **Notification Policy Access (DND / Zen Rules):** Verify `NotificationManager.isNotificationPolicyAccessGranted()` before attempting to add, modify, or remove `AutomaticZenRule` instances in `ZenNotificationManager`.
  - **Notification Listener Service:** Verify notification access before binding notification listener callbacks.
- **Permission Justification:** Document any new permission added to `AndroidManifest.xml` with an XML comment explaining its architectural necessity.

### Rule 8.2: Platform Hardening & Component Exposure
- **Explicit Component Exporting:** Explicitly declare `android:exported="true"` or `android:exported="false"` on every Activity, Service, and BroadcastReceiver in `AndroidManifest.xml`.
- **Foreground Service Type:** On Android 14+ (targetSdk 35), define `android:foregroundServiceType` on all foreground services to avoid `SecurityException`.
- **Ban Cleartext Traffic:** Ensure `android:usesCleartextTraffic="false"` in the application manifest.
- **No Secrets in Source:** Never commit credentials, private tokens, API keys, certificates, or keystores (`spring_launcher_release_key.jks`, `play-store-service-account.json`).

---

## Examples

### ❌ Non-Compliant

```xml
<!-- Unexported component missing explicit attribute, cleartext traffic enabled -->
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <application android:usesCleartextTraffic="true">
        <service android:name=".service.MomentsNotificationListener">
            <intent-filter>
                <action android:name="android.service.notification.NotificationListenerService" />
            </intent-filter>
        </service>
    </application>
</manifest>
```

### ✅ Compliant

```xml
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <!-- 
      Justification: Required for focus mode Zen (DND) rule filtering and allowed notification badges.
      Runtime Consent: System settings toggle required via ACTION_NOTIFICATION_LISTENER_SETTINGS.
    -->
    <service
        android:name=".service.MomentsNotificationListener"
        android:exported="true"
        android:permission="android.permission.BIND_NOTIFICATION_LISTENER_SERVICE">
        <intent-filter>
            <action android:name="android.service.notification.NotificationListenerService" />
        </intent-filter>
    </service>
</manifest>
```

---

## Verification & Audit Checklist

- [ ] Every declared permission has an explanatory XML justification comment.
- [ ] `android:exported` attribute explicitly set on all activities, services, and receivers.
- [ ] `android:foregroundServiceType` declared for all foreground services.
- [ ] `android:usesCleartextTraffic="false"` configured.
- [ ] Zero secrets, API keys, or keystores present in source files or commits.
