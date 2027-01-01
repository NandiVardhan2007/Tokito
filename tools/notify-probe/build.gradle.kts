// A tiny test-only app that posts notifications so Tokito's capture can be checked on a real phone.
// It is never shipped. Build: ./gradlew -p tools/notify-probe assembleDebug
plugins { id("com.android.application") version "9.4.1" }

android {
    namespace = "com.teamtokito.probe"
    compileSdk = 37
    defaultConfig { applicationId = "com.teamtokito.probe"; minSdk = 26; targetSdk = 36; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
