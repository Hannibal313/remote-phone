# Android App

This is a complete, buildable Android project (Gradle + Kotlin). You don't
need Android Studio installed - see `GETTING_STARTED.md` in the parent
folder, Part 5, for how to build this into an installable APK using GitHub
Actions for free.

## Structure
- `app/src/main/java/com/yourname/remotephone/` - all Kotlin source files
- `app/src/main/AndroidManifest.xml` - permissions and component declarations
- `app/src/main/res/` - the one simple layout screen
- `.github/workflows/build-apk.yml` - the GitHub Actions workflow that
  builds a debug APK automatically whenever this folder is pushed/uploaded

## If you ever want to build locally instead
If you later decide to install Android Studio after all, you can open this
`android-app` folder directly as an existing project (File -> Open) and it
will work as-is - no changes needed.
