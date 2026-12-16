# User Live Chat Admin — Native Android app

This Android project wraps the existing admin website and adds native Firebase Cloud Messaging (FCM) notifications.

## App identity
- Android package: `com.newviwedata40.userlivechatadmin`
- App name: `User Live Chat Admin`
- Admin web page: `https://newviwedata40.github.io/user-live-chat-admin/`

## Firebase Android app setup
1. Open Firebase Console and select project `user-live-chat-web`.
2. Add an Android app.
3. Enter package name exactly: `com.newviwedata40.userlivechatadmin`.
4. Download `google-services.json`.
5. Add that file to this repository at `android/app/google-services.json`.
6. Confirm Firebase Cloud Messaging API is enabled for the Firebase project.

## Supabase Edge Function secret
In Supabase Dashboard → Edge Functions → Secrets, add:
- Name: `FCM_SERVICE_ACCOUNT_JSON`
- Value: the complete contents of the Firebase service-account JSON key file.

Generate that key in Firebase Project Settings → Service accounts → Generate new private key. Keep it private: never upload it to GitHub, never put it in the APK, and never send it in chat.

The Supabase backend already has:
- `admin_push_devices` table with admin-only RLS
- `register-admin-push-device` Edge Function (validates the signed-in admin)
- `send-admin-chat-push` Edge Function (validates the server-side service-role bearer)
- A database trigger that calls the sender when a user message is inserted

## Build APK
The GitHub Actions workflow `.github/workflows/build-admin-android.yml` builds a debug APK when manually started or when Android project files change. After the Firebase config file is added, open the repository's Actions tab, select **Build Admin Android APK**, and run it. Download the artifact named `user-live-chat-admin-debug`.

A debug APK is suitable for testing. A separately signed release APK can be prepared later.
