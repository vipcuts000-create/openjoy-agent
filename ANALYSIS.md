# Joyride APK — high-level analysis (for inspiration only)

File examined: `Joyride_0_emu7.apk` (21 MB, 68 entries). Only file listing, asset names,
timing config, and DEX string *categories* were inspected. No code was copied.

Observed components:
- Kotlin + Jetpack Compose app (`inc.fun.joyride`), AGP 9.4.1 metadata.
- Native WebRTC (`libjingle_peerconnection_so.so`) + QuickJS (`libquickjs.so`).
- `assets/skydive/*.mjs` — a JS "Skydive" session/commands/peer layer; timing config shows
  hold-to-talk (10 s), handshake (15 s), call cap (600 s), overlay announcements.
- AccessibilityService with gestures + node inspection; overlay windows; foreground service;
  Quick Settings tile + widget entry points.
- "Sign in with ChatGPT", account-id header, `chatgpt.com/realtime/...` endpoint strings —
  i.e. it appears to use an official/partner realtime voice session tied to a ChatGPT account,
  with usage limits ("Skydive usage limit reached", "access required").

Conclusion: the magic is (1) realtime voice over WebRTC, (2) screen context, and
(3) accessibility gestures, gated by a ChatGPT-account session this project cannot replicate.
OpenJoy Agent re-implements (3) + a text version of (2) from scratch, with the user's own API key.
