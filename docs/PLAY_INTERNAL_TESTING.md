# Upload to Play internal testing

How the `personal` flavour gets into your own car. In a real car, only an app from Google Play may be used while driving,
so a build copied to the car by hand isn't enough.

Play Console changes its menus now and then. The names below are from December 2026.

## 1. Create the upload key, once

Google signs what the car installs. Your upload key only proves that an upload comes from you. Keep it outside the
repository. The command asks for a password; choose your own and store it in your password manager.

```bash
mkdir -p ~/keys && keytool -genkeypair -keystore ~/keys/canopy-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Canopy Drive"
```

Create `keystore.properties` in the project folder, with your own path and password. Git ignores this file.

```properties
storeFile=/Users/you/keys/canopy-upload.jks
storePassword=your password
keyAlias=upload
```

Let only your own account read both files:

```bash
chmod 700 ~/keys && chmod 600 ~/keys/canopy-upload.jks keystore.properties
```

Back up the key file. If it is lost, Google can accept a new upload key, but that takes time.

## 2. Build the bundle

Every upload needs a higher `versionCode` in `app/build.gradle.kts` than the one before.

```bash
./gradlew :app:bundlePersonalRelease
```

The result is `app/build/outputs/bundle/personalRelease/app-personal-release.aab`. Without `keystore.properties` it is
unsigned, and Play refuses it.

## 3. Create the app in Play Console, once

Google must have verified your identity first.

1. **Create app**: name *Canopy Drive*, type *App*, *Free*.
2. **Test and release > Advanced settings > Form factors**: add **Android Automotive OS**, then choose **Use a dedicated
   release track for Android Automotive OS**. Play says this choice can't be changed later. It is the right one here,
   because this app is only for cars.

> [!IMPORTANT]
> The first upload fixes the application ID for good: `io.github.ajmcastro.telemetrydashboard.personal`. If you forked
> this project, change it first.

## 4. Release to internal testing

1. **Test and release > Testing > Internal testing**. Choose the **Android Automotive OS** track in the form factor menu.
2. **Testers**: create an email list with the Google account that is signed in to the car. Owning the developer account
   doesn't make you a tester.
3. **Create new release**, upload the `.aab`, and roll it out.
4. Copy the opt-in link, open it on any device with the car's Google account, and accept.

The first link can take several hours to work.

## 5. Install in the car

1. Park. Open Google Play in the car and search for *Canopy Drive*, or look under your apps.
2. If it isn't there, check the account in Play, that you accepted the opt-in link, and that the release is on the
   Automotive track. In Play Console, the **device catalogue** shows whether Play excludes your car, and why.
3. Continue with the [car test](CAR_TEST.md).

Never promote `personal` to open testing or production. Its parked screens break Google's rule PE-1 for weather apps.
