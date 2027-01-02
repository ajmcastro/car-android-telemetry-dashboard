# Public release: what it takes

A note for later, written on 2 January 2027 with version 0.13.2. Nothing in it has been started. Google changes its rules often: read the
[sources](#sources) again before starting.

> [!NOTE]
> **Decided on 2 January 2027: no public release for now.** It would lose the gauges, trips and fuel use, and a simpler weather app isn't worth the
> effort. Others can build the full version for their own car from this repository. This page stays in case that changes.

## Answer

**Yes, Canopy can go public on Google Play, but not the version in the owner's car, and not for every car.**

- **Allowed:** Google accepts weather apps for cars on every track, production included.
- **Which version:** `store`, the one with the driving screens and Set up only. It already builds and passes the automatic tests.
- **Who can install it:** drivers of cars with *Google built-in* whose system can show template apps. It won't install on phones, and it doesn't
  work through Android Auto.
- **Hardest step:** 12 testers who stay in a closed test for 14 days without a break.
- **Time:** at least a month from the first closed test, more if Google objects to something.

## What the public version has

| | `personal` | `store` |
|---|---|---|
| Weather, Ahead, Alerts, Vehicle while driving | Yes | Yes |
| Set up | Yes | Yes |
| Gauges, dashboard, trips, fuel use, refuelling | Yes | **No** |
| Canopy Check, alert sound | Yes | **No** |

Google's rule PE-1 forbids weather apps any screens of their own, except for setup, settings and sign-in. So the dashboard can't be
public in its present form. The owner can keep using `personal` through internal testing, which Google's car review doesn't cover. Both can be
installed side by side, because they have different application IDs.

## What is missing

### In the app

| # | What | Why | Size |
|---|---|---|---|
| 1 | Privacy policy inside the app | Google wants it in the store listing **and** in the app. Set up doesn't show it yet | Small |
| 2 | A clear notice before the location permission | The app goes on reading behind other apps and sends a rounded position to a weather service. Google may want this explained, and agreed to, before Android's question | Small |
| 3 | Decide about *low fuel* and *car data lost* | They aren't weather, and rule PC-1 allows only features of the app's type. Safest: leave them out of `store`. The Vehicle page raises the same question | Small |
| 4 | Background reading of type *location* | Google's listed uses are sharing a location, navigation and geofencing. Weather alerts on the way aren't listed. Needs a good explanation and a video, and **may be refused**. Without it, alerts would only come while Canopy is in front | Small to large |
| 5 | Test `store` in a real car | It has only run on emulators | One drive |
| 6 | Newer target version, if due by then | Cars need API 35 since 31 August 2026, and Canopy has it. Expect a higher one in later years | Small |

### The weather service

Open-Meteo is free for non-commercial use: no advertising, no subscriptions. It must be named, which Canopy does. The free limit is 10,000
requests a day and 300,000 a month. Its terms count "by IP addresses and application", so **all users together may share it**.

An estimate, not a measurement: on a motorway Canopy asks about every 10 km, for up to six places. If each place counts, that is about 60
requests per hour of driving, or some 160 hours a day for all users together. Enough for a start, not for a success. Ask
Open-Meteo before the release, and know the price of a paid plan. A paid plan needs a key, and a key inside an app can be read by anyone,
so it would also need a small server.

### In Play Console

1. **A new app entry** for `io.github.ajmcastro.telemetrydashboard`. The existing one belongs to `.personal` for good. Add Android Automotive
   OS with its own release track, as in the [upload guide](PLAY_INTERNAL_TESTING.md#3-create-the-app-in-play-console-once).
2. **Store listing:** texts and [icon](images/store/icon.png) are ready. Missing: a feature graphic of 1024 × 500 px, and new screenshots, at
   least two landscape and two upright. The present ones are from 0.9.0.
3. **App content:** privacy policy, data safety, content rating, target audience, advertising, background service with video. Most answers are in the
   [checklist](PLAY_CHECKLIST.md).
4. **Countries:** start with Portugal, then add more. The app speaks English and European Portuguese.

### The developer account

> [!IMPORTANT]
> Once the app is public, Google Play shows the developer's **legal name, country and developer email**. Use an address made for this, not a
> private one. The full postal address is shown if the app earns money, and some regions ask for more. In the European Economic Area, Google
> also asks whether the developer is a *trader*. Check what that would show before answering.

The rule of 12 testers applies to **personal** accounts created after 13 November 2023. Check the account type in Play Console first.

## The 12 testers

- They must be opted in at the same time, for 14 days in a row. Someone who leaves and returns starts again.
- Google asks how they used the app, what they said and what was changed because of it. Names on a list aren't enough.
- The app installs only on cars with Google built-in, so friends with just a phone can't try it. Look in owners' forums for Mazda, Volvo,
  Polestar, Renault and others, and among users of the GitHub project.
- Invite 15 to 20 people, because some will leave.
- **Not clear from Google's pages:** whether a tester counts who opts in but has no such car. Don't rely on it. Ask Play Console support.

## Order of work

1. Finish 1.0 of `personal`.
2. Decide on points 3 and 4, then build points 1 and 2. Ask Open-Meteo about the limits.
3. Create the new app, and put `store` on **internal testing**, in the owner's car. No Google car review, no 12 testers.
4. Fill in listing and app content.
5. **Closed test**, 14 days or more. Google's car review already looks at it but doesn't block, so its objections come early and cheaply.
6. Fix what Google and the testers found, then apply for production access. Google usually answers within seven days.
7. **Production**, starting with Portugal. Here the car review blocks: an app that breaks a rule is refused.

## Risks

| Risk | How likely | What to do |
|---|---|---|
| Too few testers with the right car | High | Start looking before the closed test |
| Background service refused | Medium | Explain it well. Otherwise alerts only while Canopy is in front |
| Car alerts judged not to be weather | Medium | Leave them out of `store` from the start |
| Users expect the gauges from the pictures on GitHub | Medium | Say clearly in the listing what it does |
| Other cars behave differently | Medium | Only the Mazda CX-5 was tried. Learn from the closed test |
| Weather limit reached | Low at first | Paid plan, or fewer requests |

The likelihoods are judgements, not figures from Google.

## Is it worth it?

Without the gauges and trips, the public version is a simple weather app with alerts for the road. The public repository already lets others build the
full version for their own car, each with their own developer account. Going public makes sense for reaching drivers who won't do that. It also
brings duties: answering users, yearly updates for Google's rules, and a public name.

## Sources

Read on 2 January 2027:

- [Supported app categories for cars](https://developer.android.com/training/cars)
- [Distribute to cars: tracks and review](https://developer.android.com/training/cars/distribute)
- [Car app quality guidelines](https://developer.android.com/docs/quality-guidelines/car-app-quality)
- [Testing requirements for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465)
- [Target API level](https://support.google.com/googleplay/android-developer/answer/11926878)
- [Foreground services](https://support.google.com/googleplay/android-developer/answer/13392821)
- [User data and privacy policy](https://support.google.com/googleplay/android-developer/answer/10144311)
- [What Google shows about developers](https://support.google.com/googleplay/android-developer/answer/13628312)
- [Graphics for the store listing](https://support.google.com/googleplay/android-developer/answer/9866151)
- [Open-Meteo terms](https://open-meteo.com/en/terms) and [pricing](https://open-meteo.com/en/pricing)
