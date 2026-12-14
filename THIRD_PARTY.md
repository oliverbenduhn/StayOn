# Component notices

StayOn uses Android system fonts and framework components supplied by the device. Its [artwork](GRAPHICS.md) has separate terms. The [Apache 2.0 license](LICENSE) covers original code, documentation and translations.

* [Gradle Wrapper](https://github.com/gradle/gradle) in `gradle/wrapper` and the launch scripts come from Gradle under Apache 2.0. Preserve upstream headers and notices.
* [Kotlin](https://github.com/JetBrains/kotlin) including the standard library and [Android Gradle Plugin](https://android.googlesource.com/platform/tools/base/) use Apache 2.0. Retain the license and any applicable notices when redistributing these components.
* [JUnit 4](https://github.com/junit-team/junit4) uses Eclipse Public License 1.0, [Robolectric](https://github.com/robolectric/robolectric) uses MIT and [AndroidX Test](https://github.com/android/android-test) and [UI Automator](https://android.googlesource.com/platform/frameworks/support/) use Apache 2.0. These are development and test dependencies.

Check `./gradlew :app:dependencies --configuration releaseRuntimeClasspath` and upstream notices whenever changing dependencies.
