import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.roborazzi)
}

// Optional, untracked release signing. Without it, release builds are signed
// with the debug key so they can still be installed on a personal device.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

/** major * 10000 + minor * 100 + patch, so each part has two digits and later versions always get a higher code. */
fun versionCodeOf(versionName: String): Int {
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(versionName)?.destructured?.toList()?.map { it.toInt() }
        ?: throw GradleException("versionName \"$versionName\" isn't major.minor.patch, such as 0.0.1.")
    if (parts.any { it > 99 }) throw GradleException("versionName \"$versionName\" has a part over 99.")
    val (major, minor, patch) = parts
    val code = major * 10000 + minor * 100 + patch
    if (code < 1) throw GradleException("versionName \"$versionName\" gives versionCode 0, which Android doesn't accept.")
    return code
}

val gitDescribe = providers.exec {
    commandLine("git", "describe", "--tags", "--long", "--match", "v*", "--abbrev=7", "--dirty")
    isIgnoreExitValue = true
}
// Not a git checkout, no v* tag, or no git at all (which throws), mustn't stop the build.
val describe = runCatching {
    gitDescribe.standardOutput.asText.get().trim().takeIf { gitDescribe.result.get().exitValue == 0 }
}.getOrNull()

/**
 * The version people read: `0.0.1+<hash>` at a release tag, and `0.0.2-dev.<N>+<hash>` N commits after it.
 * Nobody knows the next bump yet, so the next patch is assumed: it still sorts above the release and below any real next one.
 */
fun versionLabel(versionName: String): String {
    val match = describe?.let { Regex("""v(\d+)\.(\d+)\.(\d+)-(\d+)-g([0-9a-f]+)(-dirty)?""").matchEntire(it) }
        ?: return "$versionName+unknown"
    val (major, minor, patch, ahead, hash) = match.destructured
    val tagged = "$major.$minor.$patch"
    if (tagged != versionName) {
        logger.warn("The latest tag v$tagged doesn't match versionName \"$versionName\"; the version file and the tags have drifted apart.")
    }
    val build = hash + match.groupValues[6]
    return if (ahead == "0") "$tagged+$build" else "$major.$minor.${patch.toInt() + 1}-dev.$ahead+$build"
}

android {
    namespace = "com.danjolabs.goyo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.danjolabs.goyo"
        minSdk = 26
        targetSdk = 37
        versionName = "0.0.2"
        versionCode = versionCodeOf(versionName!!)
        buildConfigField("String", "VERSION_LABEL", "\"${versionLabel(versionName!!)}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystorePropertiesFile.exists()) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
                ?: signingConfigs.getByName("debug")
            // Whole-app R8. A packageScope limited to androidx/kotlin/kotlinx crashed at launch: R8 made a
            // kotlin.collections class inaccessible to a subclass outside the scope (IllegalAccessError).
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

// goyo-<label>-<build type>.apk, so a file says which commit it came from; a clean build of a release tag drops the
// hash, as the version alone names it.
base {
    archivesName = "goyo-" + versionLabel(android.defaultConfig.versionName!!).replace(Regex("""^(\d+\.\d+\.\d+)\+[0-9a-f]+$"""), "$1")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.datastore.preferences)
    implementation(libs.glance.appwidget)
    // Glance alone pulls in WorkManager 2.7.1 on Room 2.2.5, whose keep rules don't hold up under R8: release builds
    // crashed at start, unable to create WorkDatabase.
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.glance.appwidget.testing)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}