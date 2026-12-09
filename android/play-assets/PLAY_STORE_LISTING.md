# BrownBlaster — Google Play Console Submission Guide

## App Identity
- **App name**: `BrownBlaster`
- **Package ID**: `com.cwmoriarty.brownblaster`
- **Version**: `1.0.0` (`versionCode = 1`)
- **Min / Target SDK**: API `26` (Android 8.0) / API `36` (Android 16)
- **Recommended Category**: **Music & Audio** (avoids unnecessary Health Apps clinical declarations while letting you add sleep/focus/sound tags)
- **Tags**: `Audio`, `Sleep`, `Relaxation`, `White noise`, `Sound`
- **Free / Paid**: Free, no ads, no in-app purchases
- **Privacy Policy URL**: `https://brownblaster.app/privacy.html`
- **Website**: `https://brownblaster.app/`
- **Developer contact email**: `cwm@cwmoriarty.com`

---

## Store Listing Copy

### Short description (57 / 80 characters)
```
Real-time 12-band stereo brown noise generator with Cast.
```

### Full description
```
BrownBlaster is a real-time stereo brown noise generator with a tactile 12-band equalizer, live spectrum analyzer, sleep timer, and Google Cast support.

All audio is synthesized live at 48 kHz with independent left and right channels — no looped audio files, no seams, and exact silence when sliders are pulled to OFF.

Features:
- 12-band equalizer from 32 Hz to 2 kHz (-12 dB to +12 dB) with steep -48 dB/octave band isolation and center 0 dB haptic detents
- Live spectrum analyzer: tap the speaker grille to inspect frequency energy in real time and drag or sweep across bands
- Rotary volume dial with stepped haptic feedback
- Sleep timer with 15, 30, 45, and 60 minute quick-add keys, a 7-segment display, and a smooth 5-second fade-out
- Background playback with lock screen and notification media controls
- Output switching for Phone/Tablet speaker, Bluetooth audio, and Google Cast speakers on your local Wi-Fi
- Light, Dark, and System appearance modes in portrait and landscape layouts
- Private and offline: no accounts, no analytics, no ads, and no tracking
```

### Release notes (`1.0.0`)
```
Initial Android release of BrownBlaster: real-time 48 kHz stereo brown noise synthesizer, 12-band equalizer, live FFT spectrum analyzer, sleep timer, background playback, and Google Cast support.
```

---

## Upload & Graphic Assets (`android/play-assets/`)
- **Signed App Bundle (`.aab`)**: `android/app/build/outputs/bundle/release/app-release.aab`
- **App icon (`512 × 512`, opaque PNG)**: `android/play-assets/play_icon_512.png`
- **Feature graphic (`1024 × 500`, opaque PNG)**: `android/play-assets/play_feature_1024x500.png`
- **Phone screenshots** (`1080×2400` / `2400×1080`): `android/play-assets/screenshots-phone/01_*.png` – `05_*.png`
- **Tablet screenshots (7-inch & 10-inch slots)**: `android/play-assets/screenshots-tablet/01_*.png` – `03_*.png`
- **Foreground service demo video (`14s`, MP4)**: `android/play-assets/foreground_service_demo.mp4`

---

## Play Console App Content Declarations (Exact Answers)

1. **Privacy policy**: `https://brownblaster.app/privacy.html`
2. **App access**: All functionality is available without special access (no login or credentials required).
3. **Ads**: **No**, my app does not contain ads.
4. **Content rating (IARC)**:
   - Category: **All other app types**
   - Violence, Sexuality, Language, Controlled Substances, User Interaction, Shares Location, Digital Purchases, Gambling, Unrestricted Web Access: **No** to all → **Everyone / PEGI 3**.
5. **Target audience and content**:
   - Age groups: **13–15, 16–17, 18 and over** (not primarily directed at children under 13).
   - Appeal to children: **No**.
6. **Data safety**:
   - Does your app collect or share any of the required user data types? **No**.
   - All EQ, volume, and appearance settings stay locally on-device (`SharedPreferences`). Local Wi-Fi mDNS discovery for Google Cast stays strictly on the user's LAN.
7. **News apps / COVID-19 / Government apps / Financial features / Health apps**:
   - News app: **No**
   - Government app: **No**
   - Financial features: **My app doesn't provide any financial features**
   - Health apps: **My app does not have any health features** (general ambient audio / sound synthesizer)
8. **Advertising ID**: **No** (app does not use Ad ID).
9. **Foreground service permissions (`FOREGROUND_SERVICE_MEDIA_PLAYBACK`)**:
   - Upload `android/play-assets/foreground_service_demo.mp4` to Google Drive (link sharing: "Anyone with the link can view") or unlisted YouTube, and paste the link into the Play Console form.
   - Justification text:
     > BrownBlaster generates continuous real-time stereo brown noise for sleep and focus. It runs a `mediaPlayback` foreground service while playback is active so audio continues reliably when the screen locks or the user switches apps, showing a persistent media notification with Play/Pause controls.

---

## Testing & Rollout Track Notes
- **First upload**: Create the app in Google Play Console and upload `android/app/build/outputs/bundle/release/app-release.aab` via the web UI (Google Play App Signing enrolls automatically on first upload).
- **Personal vs Organization developer account**:
  - Personal accounts created after Nov 2023 require a **Closed test with at least 12 opted-in testers for 14 continuous days** before applying for Production access.
  - Organization accounts can publish straight to Production or Internal testing.
- **Google Cast Developer Console (Optional)**:
  - Receiver App ID `19158F09` (`https://cast.brownblaster.app/`) is already published and works from Android now. Once your Play listing URL is live, you can optionally add `com.cwmoriarty.brownblaster` under Android Sender Details.

---

## Building Future Releases
Bump `versionCode` and `versionName` in `android/app/build.gradle.kts`, then run:

```bash
./Scripts/build_android_release.sh
```

Upload keys are stored outside the repository in `~/Documents/dev/AndroidKeys/brownblaster-upload.jks`.
