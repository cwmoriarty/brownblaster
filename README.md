# BrownBlaster

Real-time stereo brown noise synthesizer for iPhone and iPad, styled as a tactile hardware console in light and dark finishes.

Website & TestFlight beta: **[brownblaster.app](https://brownblaster.app)**

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs-preview/brownblaster-screenshot-dark.png">
  <source media="(prefers-color-scheme: light)" srcset="docs-preview/brownblaster-screenshot.png">
  <img alt="BrownBlaster console interface" src="docs-preview/brownblaster-screenshot.png">
</picture>

## Features

- **Real-time stereo DSP**: Generates independent left and right brown noise channels at 48 kHz using `AVAudioSourceNode` — no looped audio samples or seams.
- **12-band parametric EQ**: `32 Hz` to `2 kHz` (`-12 dB` to `+12 dB`) with center `0 dB` haptic detents.
- **Rotary master volume**: Circular or vertical drag with stepped haptic ticks.
- **Sleep timer**: Quick-add `15`, `30`, `45`, and `60` minute buttons with a smooth 5-second cosine fade-out.
- **System-adaptive Dark Mode + toggle**: Follows iOS/iPadOS system appearance (`AUTO`) with a one-tap hardware switch (`AUTO` → `DARK` → `LIGHT`), plus matching light and dark Home Screen app icons.
- **Universal iPhone & iPadOS layouts**: Reflows across iPhone landscape, iPad landscape and portrait (8.3" to 13"), Split View (`1/3`, `1/2`, `2/3`), Slide Over, and Stage Manager resizable windows.
- **Background & wireless audio**: Continues playing when the screen locks, with Lock Screen / AirPods controls and native Bluetooth & AirPlay device routing.
- **Offline & private**: Zero network requests, zero analytics, and local `UserDefaults` persistence for EQ, volume, and theme.

## Requirements

- iOS 18.0+ / iPadOS 18.0+
- Xcode 26+ / 27+

## Build & TestFlight

Open `BrownBlaster.xcodeproj` in Xcode, or archive and upload to TestFlight from the terminal:

```bash
./Scripts/upload_testflight.sh
```
