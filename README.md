# FocusGuard Blocker (Stub Conflict + Device Owner)

Blocks installation of **Instagram**, **Free Fire**, and **Free Fire MAX** by combining:
1. **Package Name Conflict Stubs** (`com.instagram.android`, `com.dts.freefireth`, `com.dts.freefiremax`, `com.garena.game.ffi`) with `versionCode = 2147483647` and your own signing key, so Play Store and third-party APKs fail with signature/package conflict.
2. **Device Owner Controller** (`com.focusguard.controller`) without `android:testOnly="true"`, so neither the controller nor the stub packages can be uninstalled from Settings or via `adb uninstall`.
3. **6-Month / 1-Year Unlock Timer** inside the controller app, in case you ever want to remove Device Owner later without factory resetting.

## 1. Build via GitHub Actions

1. Push this folder to a GitHub repository (branch `main` or `master`).
2. *(Recommended)* Add these **GitHub Repository Secrets** if you want a permanent custom signing key:
   - `KEYSTORE_BASE64`: Base64-encoded `.jks` keystore file
   - `KEYSTORE_PASSWORD`: Keystore password
   - `KEY_ALIAS`: Key alias
   - `KEY_PASSWORD`: Key password
   *(If omitted, the workflow automatically falls back to debug signing so you can test immediately.)*
3. Open the **Actions** tab, select the latest run, and download the **`focusguard-apks`** artifact zip containing:
   - `focusguard-controller.apk`
   - `stub-instagram.apk`
   - `stub-freefire.apk`
   - `stub-freefiremax.apk`

## 2. Phone Setup Steps

1. Uninstall real Instagram / Free Fire / Free Fire MAX if currently installed.
2. Install all 4 APKs on your phone (`focusguard-controller.apk` and the 3 `stub-*.apk` files).
3. Temporarily remove all Google / work / device accounts from **Settings → Accounts** (Android requires zero accounts on the device to set a Device Owner).
4. Connect to PC with USB Debugging enabled and run:
   ```bash
   adb shell dpm set-device-owner com.focusguard.controller/.FocusAdminReceiver
   ```
5. Re-add your Google account in **Settings → Accounts**.
6. Open **FocusGuard Controller**:
   - Tap **Lock & Hide Installed Stubs** (marks all 3 stubs as uninstall-blocked and hidden from the launcher).
   - Optionally tap **Block Unknown Sources (Sideloading)** to prevent installing APKs outside the Play Store.

> **Warning:** Because `testOnly` is disabled, `adb uninstall` and `adb shell dpm remove-active-admin` will fail. To remove protection later, either use the **6-Month (180d) or 1-Year (365d) Unlock Timer** inside the app or factory reset the device.
