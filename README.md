# BrownBlaster

Real-time stereo brown noise synthesizer for iPhone, styled as a landscape hardware console.

Website & TestFlight beta: **[brownblaster.app](https://brownblaster.app)**

![BrownBlaster iPhone interface](docs-preview/brownblaster-screenshot.png)

## Features

- **Real-time stereo DSP**: Generates independent left and right brown noise channels at 48 kHz using `AVAudioSourceNode` — no looped audio samples or seams.
- **12-band parametric EQ**: `32 Hz` to `2 kHz` (`-12 dB` to `+12 dB`) with center `0 dB` haptic detents.
- **Rotary master volume**: Circular or vertical drag with stepped haptic ticks.
- **Sleep timer**: Quick-add `15`, `30`, `45`, and `60` minute buttons with a smooth 5-second cosine fade-out.
- **Background & wireless audio**: Continues playing when the screen locks, with Lock Screen / AirPods controls and native Bluetooth & AirPlay device routing.
- **Offline & private**: Zero network requests, zero analytics, and local `UserDefaults` persistence for EQ and volume.

## Requirements

- iOS 18.0 or later
- Xcode 26+ / 27+

## Build & TestFlight

Open `BrownBlaster.xcodeproj` in Xcode, or archive and upload to TestFlight from the terminal:

```bash
./Scripts/upload_testflight.sh
```
