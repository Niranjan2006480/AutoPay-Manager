# AutoPay Manager — Mobile Setup & Run Guide

## 1. Prerequisites

- **Flutter SDK:** `3.47.1` (Dart `3.13.1`) or newer compatible release
- **Android SDK & `adb`:** Configured via Android Studio or command-line tools
- **Docker Desktop:** To run the shared Spring Boot backend and MySQL 8 database (recommended; no local Maven or MySQL install required)
- **Android Emulator** or **Physical Android device** (with USB debugging enabled)

---

## 2. Start the Shared Backend & Database

From the repository root:

```powershell
docker compose up -d --build mysql backend
```

*(Optionally run `docker compose up -d --build` if you also want the React web app at `http://localhost:3001` for side-by-side sync testing.)*

Verify backend readiness:

```powershell
docker compose ps
curl.exe http://localhost:8080/api/auth/csrf
```

- Docker exposes Spring Boot on **`http://localhost:8080`** (mapped to container port `8090`).
- MySQL 8 is exposed on host port `3307` (`autopay_manager`, credentials `root`/`root`).

---

## 3. Install Flutter Dependencies

```powershell
cd mobile
flutter pub get
```

---

## 4. Run on an Android Emulator

`ApiConfig` defaults to `http://10.0.2.2:8080` in debug builds on Android, which reaches your host machine's Docker Compose backend automatically:

```powershell
cd mobile
flutter run
```

*(Debug builds include [network_security_config.xml](file:///c:/Users/anike/Projects/Super-30/AutoPay-Manager/mobile/android/app/src/debug/res/xml/network_security_config.xml) allowing cleartext HTTP strictly in debug mode.)*

---

## 5. Run on a Physical Android Device

1. Connect your PC and Android phone to the **same Wi-Fi network**.
2. Find your PC's IPv4 address using `ipconfig` (e.g., `192.168.1.42`).
3. Allow inbound TCP port `8080` in Windows Defender Firewall if blocked.
4. Launch Flutter pointing at your LAN IP:

```powershell
cd mobile
flutter run --dart-define=API_BASE_URL=http://192.168.1.42:8080
```

---

## 6. Build APK

### Debug APK (local testing)

```powershell
cd mobile
flutter build apk --debug
```

Output: `mobile/build/app/outputs/flutter-apk/app-debug.apk`

### Release APK (production)

Release builds **require** an explicit HTTPS `API_BASE_URL` (localhost and plain HTTP are rejected by `ApiConfig.validateForEnvironment()`):

```powershell
cd mobile
flutter build apk --release --dart-define=API_BASE_URL=https://api.yourdomain.com
```

> **Note:** Configure a proper Android release keystore in `mobile/android/app/build.gradle.kts` before publishing to production.

---

## 7. Running Analysis & Tests

```powershell
cd mobile
flutter analyze
flutter test
```

---

## 8. Backend URL Configuration Summary

| Environment | Command / Flag | Effective URL |
|---|---|---|
| Android Emulator (debug) | Default (no flag needed) | `http://10.0.2.2:8080` |
| Physical Android Device | `--dart-define=API_BASE_URL=http://<LAN-IP>:8080` | `http://<LAN-IP>:8080` |
| Production Release | `--dart-define=API_BASE_URL=https://<domain>` | `https://<domain>` (HTTPS enforced) |

If running Spring Boot **without** Docker (`mvn spring-boot:run`), remember `application.properties` uses port `8090` — pass `--dart-define=API_BASE_URL=http://10.0.2.2:8090` (emulator) or `http://<LAN-IP>:8090` (device).

---

## 9. Known Limitations

- Password recovery / reset, change password, email updates, account deletion, file uploads, server push notifications (FCM), and pagination are not yet supported by the Spring Boot backend.
- Session cookie idle timeout is **30 minutes** (`RestAuthSessionService`); reopening the app after 30+ minutes of inactivity prompts re-authentication cleanly.
- If running `mvn test` on the backend locally, note that `src/test/resources/application-test.properties` currently targets `localhost:3306/autopay_manager` with `ddl-auto=create-drop` — do not run it against a database whose data you need to keep.
