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
> The first upload fixes the application ID for good. `io.github.ajmcastro.telemetrydashboard.personal` is taken: with your own copy of this project,
> change `applicationId` in `app/build.gradle.kts` first. The build adds `.personal`.

## 4. Release to internal testing

1. **Test and release > Testing > Internal testing**. Choose the **Android Automotive OS** track in the form factor menu.
2. **Testers**: create an email list with the Google account that is signed in to the car. Owning the developer account
   doesn't make you a tester.
3. **Create new release**, upload the `.aab`, and roll it out.
4. Copy the opt-in link, open it on any device with the car's Google account, and accept.

The first link can take several hours to work.

### If Play asks about foreground services

From 0.2.0 the app keeps reading the car while another app is in front, so Play Console may ask for a declaration under
**Monitor and improve > App content**. Suggested answers:

- Type: **Location**. If none of the listed uses fits, choose the free text.
- Use: *"Shows the driver live vehicle data (speed, outside temperature, fuel, range), the weather at the car's position and on
  the way, and alerts such as possible ice. It also records the trip, which stays in the car. It goes on while the navigation app is in front. The user starts it by opening the app, sees a notification and can stop it there. It ends by itself after the
  ignition is switched off."*
- If a video is required: a screen recording of the emulator is enough to show opening the app, the notification and Stop.

## 5. Install in the car

**Searching doesn't work.** Google Play leaves internal tests out of its search results. Install from the app's own page:

1. On a computer or phone, accept the opt-in link with the car's Google account.
2. With the same account, open the app's page in a browser:
   `https://play.google.com/store/apps/details?id=` followed by your application ID, with `.personal` at the end
3. Choose **Install** and pick the car from the list of devices. The car needs an internet connection to receive it.
4. Until Google has reviewed the app once, Play may show a temporary name. Play Console shows it on the app's dashboard.
5. If the car isn't offered, check the account, the opt-in and that the release is on the Automotive track. In Play
   Console, the **device catalogue** shows whether Play excludes your car, and why.
6. Continue with the [car test](CAR_TEST.md).

**Updates come by themselves.** In the owner's car, Canopy has never appeared in the Play Store, neither in the shop nor in the list of
updates. Each new version was simply there after a while, sometimes a long one. **Canopy Check** shows the installed version, under "Canopy".

Never promote `personal` to open testing or production. Its parked screens break Google's rule PE-1 for weather apps.
