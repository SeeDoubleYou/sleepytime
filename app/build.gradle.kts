import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/** The signing properties and the folder that they are in, or null when this machine doesn't have the key. */
val signing = providers.environmentVariable("SLEEPYTIME_SIGNING").orNull?.let(::File)?.let { file ->
    Properties().apply { file.inputStream().use(::load) } to file.parentFile
}

android {
    namespace = "dev.seedoubleyou.sleepytime"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.seedoubleyou.sleepytime"
        minSdk = 28
        targetSdk = 34
        versionCode = 4
        versionName = "1.2.1"
    }

    signingConfigs {
        // The key for published versions is not in the repository. See "Publish a version" in the README.
        signing?.let { (properties, folder) ->
            create("release") {
                storeFile = folder.resolve(properties.getProperty("storeFile"))
                storePassword = properties.getProperty("password")
                keyAlias = properties.getProperty("alias")
                keyPassword = properties.getProperty("password")
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions.unitTests.isIncludeAndroidResources = true
}

kotlin {
    compilerOptions.jvmTarget = JvmTarget.JVM_17
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
}
