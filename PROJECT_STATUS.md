# Project status — AuraMusic 2.0

- Project files and GitHub Actions workflow are included.
- Archive integrity is checked after packaging.
- A full Android Gradle build has NOT been confirmed in this environment.
- GitHub Actions is configured to build `assembleDebug` and upload the APK artifact.
- Do not treat a successful workflow run as an APK build unless the `Build debug APK` step succeeds and the artifact is present.
