buildscript {
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.3.20")
    }
}

plugins {
    id("com.android.application") version "9.0.1"
}

android {
    namespace = "de.obxy.stayon"
    compileSdk = 36

    defaultConfig {
        applicationId = "de.obxy.stayon"
        minSdk = 33
        targetSdk = 36
        versionCode = providers.gradleProperty("stayOnVersionCode").map(String::toInt).getOrElse(2)
        versionName = providers.gradleProperty("stayOnVersionName").getOrElse("1.0.0")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
