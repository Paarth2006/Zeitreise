# Contributing to Zeitreise

Thank you for helping! Bug reports, corrections to facts or borders, ideas and code are all welcome. Everyone taking
part is expected to follow the [code of conduct](CODE_OF_CONDUCT.md).

## Reporting a problem or an idea

[Open an issue](https://github.com/Paarth2006/Zeitreise/issues/new/choose) and pick the form that fits. Please search
the existing issues first. Report security problems privately instead, as the [security policy](SECURITY.md) explains.

For a larger change, open an issue before you write the code, so we can agree on the approach first.

## Setting up

You need JDK 21 and IntelliJ IDEA with the Kotlin Multiplatform plugin, or Android Studio. Building for iOS also needs
a Mac with Xcode. No API key or account is needed. The steps for each platform are in the
[README](README.md#how-to-run).

## Making a change

1. Fork the repository and create a branch from `main`.
2. Make your change. Keep each pull request to one topic.
3. Add or update tests in `commonTest` for logic you change.
4. Run the checks:
   ```bash
   ./gradlew ktlintCheck detekt allTests
   ```
   The iOS tests only run on a Mac. On other systems, GitHub runs them for you.
5. Try the change on at least one platform, and say in the pull request which ones you tried.
6. Open a pull request against `main`. It can be merged once the checks pass.

## Rules for the code

* **Shared first.** Code and UI belong in `shared/src/commonMain`. Use `expect`/`actual` only where nothing else works.
* **Kotlin conventions.** Follow the [official conventions](https://kotlinlang.org/docs/coding-conventions.html).
  `./gradlew ktlintFormat` fixes most formatting. Kotlin warnings count as errors.
* **Nothing invented.** The AI guide never supplies coordinates or image addresses. Places are checked against
  Wikipedia, and stories are written from its articles.
* **It must work without a key.** Every feature needs a sensible result with no Gemini key and no account.
* **No secrets.** Keys belong in `local.properties`, which Git ignores. `scripts/check-secrets.sh` looks for leaks.
* **Check the licence of new data.** The historical borders are under the GPL, so the app downloads them while it runs.
  Don't add them to the repository.

## Licence

By contributing, you agree that your work is published under the project's [MIT License](LICENSE).
