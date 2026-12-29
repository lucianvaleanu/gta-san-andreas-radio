# SA Radio

An Android radio in which all 11 San Andreas stations are always on air. Switching station drops you
into the middle of its broadcast. Kotlin, Jetpack Compose and Media3; minSdk 26, targetSdk 36.

## Controls

| Gesture | Effect |
|---|---|
| Swipe left / right | Previous / next station, wrapping around at both ends |
| Tap the left / right half | Show the previous / next logo in gray for 2 s; tap the same side again to hide it |

Play, pause, next and previous are also in the notification, on the lock screen and on headset buttons.
There is no pause button in the app itself. After a pause, swiping turns the radio back on.

To make a left swipe mean "next", swap `previous()` and `next()` in the drag handler in `RadioScreen.kt`.

## Build and install

You need the Android SDK with platform 36, and a full JDK that includes `jlink`. JDK 27 is the tested one.
JetBrains' bundled runtime (`jbr`) may lack `jlink`, which makes the build fail.

    echo "sdk.dir=$HOME/Android/Sdk" > local.properties
    ./gradlew :app:testDebugUnitTest
    ./gradlew :app:installDebug

`installDebug` needs a device with USB debugging on (`adb devices` lists it). The APK is about 1.4 GB, so
keep at least 3 GB free on the device and expect the install to take a few minutes.
The APK is at `app/build/outputs/apk/debug/app-debug.apk`.

## Assets

`resources/` holds the originals.

| Original | In the app | Why |
|---|---|---|
| `radio-stations/*.mp3` | `assets/`, original names | Added as an asset folder in `app/build.gradle.kts`, so there is no second 1.3 GB copy in the source tree. Assets allow spaces and dots, so nothing is renamed. |
| `radio-stations-logos/*.png` | `res/drawable-nodpi/logo_*.png` | Resource names allow only `a-z`, `0-9` and `_` |
| `changeradiosfx.mp3` | `res/raw/changeradio.mp3` | |
| `Bank-Gothic-Font/*.otf` | Not packaged | The screen shows only logos, no text |

`Station.kt` ties each MP3 to its logo, name and duration. Its order follows the number prefix of the MP3s:

| # | Station | Logo file | Resource |
|---|---|---|---|
| 1 | Playback FM | `PlaybackFM.png` | `logo_playback_fm` |
| 2 | K-Rose | `K-Rose.png` | `logo_k_rose` |
| 3 | K-DST | `K-DST.png` | `logo_k_dst` |
| 4 | Bounce FM | `BounceFM.png` | `logo_bounce_fm` |
| 5 | SF-UR | `SFUR.png` | `logo_sf_ur` |
| 6 | Radio Los Santos | `RadioLosSantoS.png` | `logo_radio_los_santos` |
| 7 | Radio X | `RadioX.png` | `logo_radio_x` |
| 8 | CSR 103.9 | `CSR1039.png` | `logo_csr_1039` |
| 9 | K-JAH West | `KJAHWest.png` | `logo_k_jah_west` |
| 10 | Master Sounds 98.3 | `MasterSounds983.png` | `logo_master_sounds_983` |
| 11 | WCTR | `WCTR.png` | `logo_wctr` |

The station MP3s are ignored by git because most are over GitHub's 100 MB file limit. A fresh clone builds
without them, but plays nothing until they are back in `resources/radio-stations/`.

## The broadcast clock

One timestamp, `epochStartMs`, is saved on first launch. It is a random moment 30 to 365 days in the past.
Whenever a position is needed, it is calculated:

    positionMs = (now - epochStartMs) mod stationDurationMs

Nothing runs for the ten stations you are not hearing, and the broadcast survives the app being killed and
the phone being rebooted. Station durations differ, so the one timestamp gives each station its own offset.

The position is recalculated when a switch completes, when you press play after a pause, and when a call ends.

## Switching station

`RadioPlayer` receives every switch, whether from a swipe, the notification or a headset.

1. It stops any tuning sound, cancels the pending switch and increments `switchGeneration`.
2. The main player moves to the new station and runs at volume 0. The logo changes now. Because the player
   never stops, the app keeps audio focus and its foreground service.
3. The one tuning-sound player loops for a random 1 to 3 times its length, ending in an 80 ms fade.
4. The main player seeks to the live position at that moment and gets its volume back.

A new swipe during steps 2 and 3 starts again at step 1, so two tuning sounds cannot overlap.

## Edge cases

- **VBR seek accuracy.** The MP3s have a variable bitrate. Durations come from the exact frame count in each
  file's header, and a unit test checks them. Seeking uses the header's 100-point table, so the audio you
  land on can be some seconds away from the calculated position. You can't hear this when tuning in. For
  exact seeks, convert the files to a constant bitrate or to Ogg/M4A.
- **Replacing an MP3.** Update its duration in `Station.kt`; the unit test fails until you do.
- **Changing the device clock.** The broadcast follows the wall clock, so changing the time moves every
  station. Time zones have no effect.
- **Notification permission (Android 13+).** The app asks on first launch. Playback works without it.
- **Battery restrictions.** Some manufacturers stop foreground services anyway. If playback stops with the
  screen off, set the app's battery use to "Unrestricted". The broadcast position is not affected.
- **Calls and other audio.** A call silences the radio, which returns at the live position. Another music app
  or an unplugged headset pauses it.
- **Back gesture.** With gesture navigation, a swipe that starts at the very edge of the screen is Android's
  back gesture. Start a little further in.
- **App stores.** The APK is far above Google Play's size limits, so it can only be sideloaded.
- **Rights.** The audio and logos belong to their owners. Keep builds for personal use.
