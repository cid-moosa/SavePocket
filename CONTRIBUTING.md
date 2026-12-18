# Contributing to SavePocket

Thanks for helping improve SavePocket! Contributions, bug reports, and UI/engine improvements are very welcome.

## Getting Started

1. Fork the repository on GitHub and clone your fork:
   ```bash
   git clone https://github.com/<your-username>/SavePocket.git
   cd SavePocket
   ```
2. Install **JDK 17+** and the **Android SDK** (`compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`).
3. Create `local.properties` (ignored by Git) pointing to your Android SDK:
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```
4. Create a feature branch:
   ```bash
   git checkout -b fix/my-improvement
   ```

## Running Tests & Checks

Before opening a pull request, make sure all unit tests, Robolectric Compose UI tests, and Android Lint checks pass:

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

On Windows, replace `./gradlew` with `.\gradlew.bat`.

## Pull Request Guidelines

- Keep changes focused and add/update tests in `app/src/test/java/com/example/` for new behavior.
- Never commit `.env`, `local.properties`, keystores (`*.jks`, `*.keystore`), or build outputs (`build/`).
- Describe what changed and how you verified it in your pull request description.
