# MedReminder Android app

A small, offline-first Android medication reminder app.

## Included
- Add a medication and choose a daily reminder time.
- Medication names and times are stored locally on the phone.
- Daily reminder notifications.
- Reminders are recreated after the phone restarts.
- No account, server, or internet connection is required by the app.

## Build the APK using GitHub on your phone
1. Create a GitHub repository named `MedReminder`.
2. Upload the **contents** of this folder to the repository (including the hidden `.github` folder).
3. Open the repository's **Actions** tab.
4. Select **Build MedReminder APK** and tap **Run workflow**, or wait for the push-triggered build.
5. Open the completed workflow run, scroll to **Artifacts**, and download `MedReminder-debug-apk`.
6. Extract the downloaded ZIP and install `app-debug.apk`. Android may ask you to allow installs from your browser or file manager.

## Important
- Allow notifications when the app asks.
- Android may delay inexact repeating alarms to save battery, so reminders are not guaranteed to fire at the exact minute.
- This app is a reminder tool, not a medication or dosing advice system.
