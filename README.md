# RotRun for Android

Kotlin and Jetpack Compose port of the iOS RotRun app. Same screens, copy, colors, and scoring: onboarding, brain health, Brick Mode, Focus, interventions, stats, and settings.

Open `RotRun-Android` in Android Studio (compile SDK 37.2) and run the `app` configuration.

## Permissions

- **Usage access** loads today’s real screen time, pickups, and top apps. Home → Connect Screen Time.
- **Notifications** are requested during onboarding.
- **Brick Mode** and **Focus** start a foreground watcher. When a blocked app is in front, RotRun opens the shield and an Ask my brain intervention. Android cannot apply Apple Screen Time shields, so this is the on-device equivalent. Phone, Settings, and the launcher stay available.

## Premium

The release build, including Play internal testing, always shows the paywall. The paywall shows Google Play `formattedPrice` only. Until a product loads it says "Price from Google Play" and hides the percent badge. The app queries only these ids: `com.ahmed.rotrun.subscription.monthly`, `.yearly`, `.yearly70`, and lifetime `com.ahmed.rotrun.lifetime`. An intro price shows that Play price, then `then {regular}/year`. SAVE and the one-time offer percent use the live Play quote.

To match the App Store, Play Console needs these base plans and intro phases. The app does not hardcode them. Monthly base plan `monthly`: A$19.99 / US$12.99, no intro. Yearly base plan `yearly` on `com.ahmed.rotrun.subscription.yearly`: A$249.99 / US$155.99, offer id `first-year` tagged `intro`, first phase A$99.99 / US$59.99 for one year, then the base plan. Yearly 70% off uses the same `yearly` base plan on `com.ahmed.rotrun.subscription.yearly70`, offer id `first-year-70` tagged `intro`, first phase A$69.99 / US$46.99 for one year, then A$249.99 / US$155.99. Lifetime purchase option `buy`: A$299 / US$199, one time, not consumed.

A signed internal AAB, from the repo root, once `keystore.properties` points at the release keystore (that file stays off git):

```
./gradlew :app:bundleRelease
```

`keystore.properties` keys: `storeFile` (path relative to the repo root), `storePassword`, `keyAlias`, `keyPassword`. The AAB is `app/build/outputs/bundle/release/app-release.aab`.

## Blocking

The app picker lists launchable apps (MAIN/LAUNCHER). It does not use `QUERY_ALL_PACKAGES`. Free accounts block one app. Premium blocks unlimited apps. The shield is an Accessibility overlay, with a display-over-other-apps fallback. Schedules and per-app daily limits are enforced on Android. Signed-in blocker lists are backed up to Supabase with `client_id` prefixed `android:` so iOS rows are left alone.

## Deep links

`rotrun://blocked?app=Instagram`, `rotrun://focus?minutes=30`, `rotrun://focus?end=1`, `rotrun://bailout?from=Sam`, `rotrun://audioslap?from=Sam`, `rotrun://duel?vs=Sam`.
