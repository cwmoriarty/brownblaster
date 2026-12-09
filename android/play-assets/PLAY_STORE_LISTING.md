# BrownBlaster — Google Play Console Submission Guide

## App Identity
- **App name**: `BrownBlaster`
- **Package ID**: `com.cwmoriarty.brownblaster`
- **Version**: `1.0.0` (`versionCode = 1`)
- **Min / Target SDK**: API `26` (Android 8.0) / API `36` (Android 16)
- **Category**: Health & Fitness (or Music & Audio)
- **Free / Paid**: Free, no ads, no in-app purchases
- **Privacy Policy URL**: `https://brownblaster.app/privacy.html`
- **Website**: `https://brownblaster.app/`
- **Support email**: `cwm@cwmoriarty.com`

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
- **App icon (`512 × 512`)**: `android/play-assets/play_icon_512.png`
- **Feature graphic (`1024 × 500`)**: `android/play-assets/play_feature_1024x500.png`
- **Phone screenshots**: `android/play-assets/screenshots-phone/01_*.png` through `05_*.png`

---

## Play Console Declarations Checklist

### 1. App Content → Privacy Policy
- URL: `https://brownblaster.app/privacy.html`

### 2. App Content → Data Safety
- Does your app collect or share any of the required user data types? **No**
- All EQ, volume, and theme preferences stay on-device in `SharedPreferences`. Local Wi-Fi mDNS discovery for Google Cast stays strictly on the user's LAN.

### 3. App Content → Ads
- Contains ads: **No**

### 4. App Content → App Access
- All functionality is available without special access (no login required).

### 5. App Content → Foreground Service Permissions
- Declared permission: `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (`mediaPlayback`)
- Justification (if asked):
  > BrownBlaster generates continuous real-time stereo brown noise for sleep and focus. It runs a `mediaPlayback` foreground service while playback is active so audio continues reliably when the screen locks or the user switches apps, with a persistent media notification providing Play/Pause controls.

### 6. App Content → Target Audience & Content Rating
- Target age group: **13+** (or General Audience — not specifically directed at children)
- Content Rating (IARC): Answer **No** to violence, sexual content, language, controlled substances, user interaction, and data sharing → **Everyone / PEGI 3**.

### 7. Google Cast Developer Console (Optional Sender Link)
- Receiver App ID `19158F09` (`https://cast.brownblaster.app/`) is already published and works from Android immediately. Once the Play listing URL is live, you can optionally add `com.cwmoriarty.brownblaster` under Android Sender Details in Google Cast Developer Console.

---

## Building Future Releases
Bump `versionCode` and `versionName` in `android/app/build.gradle.kts`, then run:

```bash
./Scripts/build_android_release.sh
```

Upload keys are stored outside the repository in `~/Documents/dev/AndroidKeys/brownblaster-upload.jks`.
