import com.android.build.api.variant.ApplicationVariant
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}

fun eklemeliSigningValue(name: String): String? {
    System.getenv(name)?.takeIf { it.isNotBlank() }?.let { return it }
    val file = rootProject.file("keystore.properties")
    if (!file.exists()) return null
    val properties = Properties().apply { file.inputStream().use { load(it) } }
    return properties.getProperty(name)?.takeIf { it.isNotBlank() }
}

android {
    compileSdk = 37

    defaultConfig {
        applicationId = "io.github.kadirhas.eklemeli"
        minSdk = 21
        targetSdk = 37
        // Eklemeli has its own version line. Based on HeliBoard 4.3-beta2.
        versionCode = 29
        versionName = "0.17.1"
        ndk {
            abiFilters.clear()
            abiFilters.addAll(listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
        }
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }

    // Eklemeli: release builds are signed when a keystore is configured, either through the
    // environment or in keystore.properties (never in git). Without one they stay unsigned,
    // as in HeliBoard.
    val eklemeliKeystore = eklemeliSigningValue("EKLEMELI_KEYSTORE_FILE")
    val eklemeliKeystorePassword = eklemeliSigningValue("EKLEMELI_KEYSTORE_PASSWORD")
    if (eklemeliKeystore != null && eklemeliKeystorePassword != null) {
        signingConfigs {
            create("release") {
                storeFile = file(eklemeliKeystore)
                storePassword = eklemeliKeystorePassword
                keyAlias = "eklemeli"
                keyPassword = eklemeliKeystorePassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        // Eklemeli: the same as release, plus the recording mode (design 7.12). Same app id and
        // signing key, so either APK installs over the other.
        create("recording") {
            initWith(getByName("release"))
            versionNameSuffix = "-recording"
            matchingFallbacks += "release"
        }
        create("nouserlib") { // same as release, but does not allow the user to provide a library
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        debug {
            // "normal" debug has minify for smaller APK to fit the GitHub 25 MB limit when zipped
            // and for better performance in case users want to install a debug APK
            isMinifyEnabled = true
            isJniDebuggable = false
            applicationIdSuffix = ".debug"
        }
        create("runTests") { // build variant for running tests on CI that skips tests known to fail
            isMinifyEnabled = false
            isJniDebuggable = false
        }
        create("debugNoMinify") { // for faster builds in IDE
            isDebuggable = true
            isMinifyEnabled = false
            isJniDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            //isDefault = true // would be nice as default, but breaks unit test handling in Android Studio
        }

        androidComponents.onVariants { variant: ApplicationVariant ->
            if (variant.buildType == "debug") {
                // got a little too big for GitHub after some dependency upgrades, so we remove the largest dictionary
                variant.androidResources.ignoreAssetsPatterns = listOf("main_ro.dict")
                variant.proguardFiles = emptyList()
                //noinspection ProguardAndroidTxtUsage we intentionally use the "normal" file here
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/dontoptimize.pro"))
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/proguard-rules.pro"))
            }
            variant.outputs.forEach { output ->
                if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                    output.outputFileName = "Eklemeli_${defaultConfig.versionName}-${variant.buildType}.apk"
                }
            }
        }
    }

    // Eklemeli: the recorder's code is compiled into the recording APK and into the build types
    // used for tests and the emulator. The normal APK gets an empty stand-in instead.
    sourceSets {
        listOf("recording", "debug", "debugNoMinify", "runTests").forEach {
            getByName(it).kotlin.srcDir("src/recorder/java")
            getByName(it).res.srcDir("src/recorder/res")
            getByName(it).manifest.srcFile("src/recorder/AndroidManifest.xml")
        }
        listOf("release", "nouserlib").forEach {
            getByName(it).kotlin.srcDir("src/noRecorder/java")
        }
    }

    // Eklemeli: language packs are memory-mapped straight from the APK, which needs them stored as they are.
    androidResources {
        noCompress += "pack"
        noCompress += "next" // Eklemeli: the tables of word pairs are mapped like the pack
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    externalNativeBuild {
        ndkBuild {
            path = File("src/main/jni/Android.mk")
        }
    }
    ndkVersion = "28.0.13004108"

    packaging {
        jniLibs {
            // shrinks APK by 3 MB, zipped size unchanged
            useLegacyPackaging = true
        }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // see https://github.com/HeliBorg/HeliBoard/issues/477
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    namespace = "helium314.keyboard.latin"
    lint {
        abortOnError = true
    }
}

dependencies {
    // Eklemeli: the suffix engine, from the included build in suffix-engine/
    implementation("io.github.kadirhas.eklemeli:engine")

    // androidx
    implementation("androidx.core:core-ktx:1.17.0") // 1.18.0 requires minSdk 23
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.autofill:autofill:1.3.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // kotlin
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // compose
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2025.11.01")) // newer requires minSdk 23
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    "debugNoMinifyImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("sh.calvin.reorderable:reorderable:3.1.0") // for easier re-ordering
    implementation("com.github.skydoves:colorpicker-compose:1.1.3") // for user-defined colors, newer requires minSdk 23

    // test
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.test:core:1.7.0")
}
