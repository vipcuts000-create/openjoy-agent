# OpenJoy Agent

An original, open-source Android phone-control assistant inspired by the *idea* of
voice-driven phone agents (e.g. Joyride/Skydive-style apps). **No proprietary code,
assets, branding, or protocol from any other app is included.** Written from scratch in Kotlin.

## What it does
- Reads the current screen through Android **Accessibility** (visible text + bounds).
- Sends the task + screen summary to an AI model **you** choose, which replies with actions.
- Executes `tap / swipe / text / back / home / wait` through accessibility gestures.
- Optional floating **AI bubble** (overlay), speech input, and spoken replies (TTS).
- Asks for your confirmation before each action batch (default ON).

## ChatGPT Free / Plus — read this first
- **ChatGPT Free and ChatGPT Plus (including the ~₹300 plans) are subscriptions for
  chatgpt.com / the ChatGPT app. They do NOT include an API key and cannot legally or
  technically be used as one.** Any app claiming "free ChatGPT API via your Plus login"
  is using unofficial endpoints that can break or get accounts banned — this project does not do that.
- Two honest ways to use it:
  1. **Phone control:** bring your own **OpenAI API key** from platform.openai.com
     (separate pay-as-you-go billing; a small balance goes a long way with `gpt-4o-mini`).
     The key is encrypted with Android Keystore and only sent to `api.openai.com`.
  2. **Free/Plus chat:** tap **Open ChatGPT** in the app to use your normal account in the
     browser. That gives chat/voice, but **no phone control** — OpenAI does not expose
     phone-control actions to third-party apps through a Plus subscription.

## Build (GitHub-ready)
Requirements: JDK 17, Android SDK 35.
```bash
./gradlew assembleDebug   # if you add the Gradle wrapper, or:
gradle assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```
Or open the folder in Android Studio and press Run. A GitHub Actions workflow
(`.github/workflows/build.yml`) builds a debug APK on every push — download it from
the run's Artifacts, no local setup needed.

> Note: this source zip was prepared without an Android SDK in the build environment,
> so the APK was not compiled/verified there. The CI workflow is the verification path.

## Use
1. Install the APK, open OpenJoy Agent.
2. Paste your OpenAI API key, tap **Save API key**.
3. **Enable Accessibility** → OpenJoy Agent control → Allow.
4. (Optional) Allow overlay, start the bubble.
5. Type or speak a task, tap **Run task**, approve each action batch.

## Safety
- Never let any agent enter passwords, OTPs, or payment details. The system prompt forbids it,
  and confirmation is on by default — keep it on.
- Accessibility control is powerful: only install builds you trust / built yourself.
- Google Play restricts accessibility-service apps; this is intended for sideload/GitHub distribution.

## Limitations vs. commercial voice agents
- No realtime WebRTC voice call, no screen-video streaming, no server-side agent:
  it is a step-by-step loop (screen text → model → actions), so it is slower.
- Vision is not used yet; apps with no readable text (games, canvas UIs) will confuse it.
  Screenshot + vision model support is the natural next step (`canTakeScreenshot` is already declared).
- Model quality/cost depends on the model and key you supply.

## License
MIT — see LICENSE.
