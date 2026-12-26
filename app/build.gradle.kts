import java.util.Properties
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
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
fun versionCodeOf(releaseVersion: String): Int {
    val parts = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(releaseVersion)?.destructured?.toList()?.map { it.toInt() }
        ?: throw GradleException("releaseVersion \"$releaseVersion\" isn't major.minor.patch, such as 0.0.1.")
    if (parts.any { it > 99 }) throw GradleException("releaseVersion \"$releaseVersion\" has a part over 99.")
    val (major, minor, patch) = parts
    val code = major * 10000 + minor * 100 + patch
    if (code < 1) {
        throw GradleException("releaseVersion \"$releaseVersion\" gives versionCode 0, which Android doesn't accept.")
    }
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
 * The version Android and Settings show. A clean build of a release tag is just `0.0.1`; N commits after it, it is
 * `0.0.2-dev.<N>+<hash>`, with `-dirty` after the hash for uncommitted changes.
 * Nobody knows the next bump yet, so the next patch is assumed: it still sorts above the release and below any real next one.
 */
class BuildVersion(val name: String, val hash: String, val isRelease: Boolean)

fun buildVersionOf(releaseVersion: String): BuildVersion {
    val match = describe?.let { Regex("""v(\d+)\.(\d+)\.(\d+)-(\d+)-g([0-9a-f]+)(-dirty)?""").matchEntire(it) }
        ?: return BuildVersion("$releaseVersion+unknown", "unknown", isRelease = false)
    val (major, minor, patch, ahead, hash, dirty) = match.destructured
    val tagged = "$major.$minor.$patch"
    if (tagged != releaseVersion) {
        logger.warn(
            "The latest tag v$tagged doesn't match releaseVersion \"$releaseVersion\"; " +
                "the version file and the tags have drifted apart.",
        )
    }
    val name = when {
        ahead != "0" -> "$major.$minor.${patch.toInt() + 1}-dev.$ahead+$hash$dirty"
        dirty.isNotEmpty() -> "$tagged+$hash$dirty"
        else -> tagged
    }
    return BuildVersion(name, hash, isRelease = name == tagged)
}

val releaseVersion = "0.0.5"
val buildVersion = buildVersionOf(releaseVersion)

android {
    namespace = "com.danjolabs.goyo"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.danjolabs.goyo"
        minSdk = 26
        targetSdk = 37
        versionName = buildVersion.name
        versionCode = versionCodeOf(releaseVersion)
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
            // Only the release itself goes by the bare version.
            if (buildVersion.isRelease) versionNameSuffix = "+${buildVersion.hash}"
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

// A test checks that each group of the libraries in a release has its license in the app.
androidComponents.onVariants(androidComponents.selector().withBuildType("release")) { variant ->
    val groups = variant.runtimeConfiguration.incoming.artifacts.resolvedArtifacts.map { artifacts ->
        artifacts.mapNotNull { (it.id.componentIdentifier as? ModuleComponentIdentifier)?.group }.distinct()
    }
    tasks.withType<Test>().configureEach {
        jvmArgumentProviders.add(
            CommandLineArgumentProvider { listOf("-Dgoyo.shippedGroups=${groups.get().joinToString(",")}") },
        )
    }
}

// Each version's tables, which a later version's migration is written and tested against.
room {
    schemaDirectory("$projectDir/schemas")
}

// goyo-<version>-<build type>.apk, so a file says which commit it came from.
base {
    archivesName = "goyo-${buildVersion.name}"
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.datastore.preferences)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.glance.appwidget)
    // Glance alone pulls in WorkManager 2.7.1 on Room 2.2.5, whose keep rules don't hold up under R8: release builds
    // crashed at start, unable to create WorkDatabase.
    implementation(libs.androidx.work.runtime)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.glance.appwidget.testing)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
