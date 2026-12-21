# Dreamoria Android APK

This Android wrapper supports both:
- Local Wi-Fi: connect to the Spring Boot server running on your PC.
- Online: connect to a publicly hosted Dreamoria Spring Boot server.

## Requirements on Windows
- Node.js 20 LTS or newer
- Android Studio with Android SDK and platform tools
- JDK 17
- Android SDK environment variable: ANDROID_HOME (or ANDROID_SDK_ROOT)

## Build
Open PowerShell in this folder and run:

```powershell
Set-ExecutionPolicy -Scope Process Bypass
.\BUILD-APK.ps1
```

The debug APK is copied to `Dreamoria.apk`.

## Connect from the phone
1. For local mode, start Dreamoria Spring Boot on the PC and ensure the phone and PC are on the same Wi-Fi. Enter the PC's LAN IPv4 address with port 8080, e.g. `http://192.168.1.50:8080`.
2. Allow inbound TCP port 8080 in Windows Firewall for your private network.
3. For online mode, enter the public HTTPS URL of your deployed Spring Boot backend.
4. The app checks `/api/health` before opening the existing Dreamoria web UI.

## Data safety
The Android app is a client. It does not create, drop, migrate, or reset MySQL databases. It uses the database configured by the selected Spring Boot server. A local PC database and an online host database are distinct unless you deliberately configure them to use the same database. Keep database backups before changing server configuration.

## Notes
- This first build is a debug APK for installation/testing, not a Play Store release.
- Portrait generation and other server-side features require their configured server credentials/services.
- Online mode requires a deployed backend URL; this repository does not assume or hard-code one.


## Automated APK build
The repository builds a debug APK with the GitHub Actions workflow `.github/workflows/android-apk.yml`. Open the Actions tab and download the `Dreamoria-Android-APK` artifact after a successful run.
