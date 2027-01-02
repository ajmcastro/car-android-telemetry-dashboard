# Play checklist

For a public release of the `store` flavour, if it is ever wanted. **Nothing here is needed for internal testing**, and `personal`
must never go to a public track.

Checked on 25 December 2026 against Google's
[car app quality guidelines](https://developer.android.com/docs/quality-guidelines/car-app-quality), for a weather app made of templates on Android
Automotive OS.

## Quality guidelines

| ID | In short | `store` |
|---|---|---|
| PC-1 | Only features of an allowed app type | ✅ Weather and alerts about it. ⚠️ Low fuel and lost car data aren't weather; a reviewer may object |
| PE-1 | Own screens only for setup, settings and sign-in | ✅ Only Set up. No dashboard, trips or Canopy Check in this build |
| EP-1 | Works as described | ⚠️ `store` hasn't been in a car yet; `personal` has, with the same driving screens |
| EP-2 | Comes back in the same state | ✅ Same data after a restart. It opens on the first screen |
| EP-4 | Listing has car screenshots | ✅ Pictures ready in `docs/images/store` |
| AR-1 | Nothing under system bars or cutouts | ✅ Set up keeps clear of them |
| SA-1, ST-1 | No animation, no scrolling text | ✅ |
| AD-1, NA-1 | No advertising | ✅ |
| IU-1 | No decorative images | ✅ Only weather and alert icons |
| AC-1 | At most five screens per task | ✅ Two |
| DR-1 | Buttons answer within 2 s | ✅ On the emulators and in the car |
| DR-2, DR-3 | Opens and loads within 10 s | ✅ On the emulators the app opens in less than half a second |
| VD-1 | Contrast of icons | ✅ One colour, set by the host |
| IN-1 | Notifications only about imminent alerts here or ahead | ✅ ⚠️ Low fuel and lost data: as for PC-1 |
| WE-1 | Weather for where the user is or chose | ✅ |
| WE-2, WE-5 | Weather maps | – No maps |
| WE-3 | Readable forecast icons | ✅ |
| WE-4 | No choice of forecast intervals | ✅ None |
| DL-2 | Deep links | ❌ None. Only for the highest tier |
| TH-1, PA-1, MR-1 | Own colours, purchases, maps | – Not used |

If a reviewer objects to the car alerts, take `LOW_FUEL` and `DATA_LOST` out of `store`.

## Data safety form

Not needed while an app is only on internal testing. For any other track, suggested answers:

| Question | Answer |
|---|---|
| Collects or shares data? | Yes, location |
| Which location? | **Precise.** The app sends positions rounded to about 1 km, but Google calls an area below 3 km² precise |
| Collected | Yes, not only for a moment: Open-Meteo says it keeps logs for up to 90 days |
| Shared | Yes, with the weather service |
| Purpose | App functionality |
| Required? | Optional. Without it there is no forecast |
| Encrypted on the way | Yes, HTTPS |
| Can users ask for deletion? | No. There is no account to find their data by |
| Car values | Not collected. They never leave the car |

Privacy policy: the address of [PRIVACY.md](../PRIVACY.md) on GitHub.

## Other declarations

- **Foreground service, type location:** the text is in the [upload guide](PLAY_INTERNAL_TESTING.md#if-play-asks-about-foreground-services).
- **Ads:** none. **Sign-in:** none. **Audience:** adults, because it is for drivers.
- **Weather licence:** Open-Meteo's free service is for non-commercial use. A paid app or one with advertising needs its paid plan.

## Store listing

Google asks for at least two landscape and two upright screenshots of the current version, from an emulator, without a car brand. They are in [images/store](images/store): two landscape, two upright, taken with 0.9.0.
The [app icon](images/store/icon.png) is 512 × 512 px, a full square, because Google Play rounds the corners itself. It matches the launcher icon since 0.13.2.

| Text | English | Portuguese |
|---|---|---|
| Name | Canopy Drive | Canopy Drive |
| Short description | Weather here and ahead, with short alerts for the road. | Meteorologia aqui e mais à frente, com avisos curtos para a estrada. |

> **Full description:** Canopy Drive shows the weather where you are and in the direction you're driving, and warns about possible ice, heavy
> rain, snow, fog, strong gusts and low fuel. No account, no advertising. Advisory only: the forecast can be wrong, and your car's
> instruments always come first. Weather data by Open-Meteo.com.

> **Descrição completa:** O Canopy Drive mostra a meteorologia onde está e na direção em que conduz, e avisa sobre possível gelo, chuva forte,
> neve, nevoeiro, rajadas fortes e pouco combustível. Sem conta e sem publicidade. Serve apenas de apoio: a previsão pode falhar, e os
> instrumentos do carro estão sempre primeiro. Dados meteorológicos de Open-Meteo.com.

## Before production

- [ ] `store` tried in a car, through closed testing
- [ ] For a personal developer account created after 13 November 2023: a closed test with at least 12 testers for 14 days
- [ ] Data safety form, content rating and target audience filled in
- [ ] Google's car review passed. It blocks open testing and production
