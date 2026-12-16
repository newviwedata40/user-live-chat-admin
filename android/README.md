# User Live Chat Admin — Android

This is the native Android wrapper for the existing admin website.

## Firebase setup required before building
1. In Firebase Console, open project `user-live-chat-web`.
2. Add an Android app with package name `com.newviwedata40.userlivechatadmin`.
3. Download its `google-services.json` and place it at `android/app/google-services.json`.
4. Enable Firebase Cloud Messaging for the project.

Never commit Firebase service-account private keys or Supabase service-role keys.

## Build
The GitHub Actions workflow builds a debug APK after `google-services.json` has been added. The APK can be installed for testing; a release APK needs a separately configured signing key.

## Push delivery
The app receives FCM data messages and displays Android notifications. The secure server-side sender and device-token registration endpoint must be configured before notifications can be delivered.
