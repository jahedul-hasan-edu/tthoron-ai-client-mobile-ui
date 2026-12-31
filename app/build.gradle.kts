import com.github.triplet.gradle.androidpublisher.ReleaseStatus
import com.github.triplet.gradle.androidpublisher.ResolutionStrategy
import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.tthoron.android.application.compose)
    alias(libs.plugins.tthoron.android.hilt)
    alias(libs.plugins.play.publisher)
    alias(libs.plugins.roborazzi)
}

/** Raw value of a JSON setting: the environment variable [name] if set (CI), else `NAME='{...}'` in .env. */
fun envSetting(name: String): String? = providers.environmentVariable(name).orNull?.takeIf { it.isNotBlank() }
    ?: providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.orNull
        ?.let { Regex("(?ms)^$name='(.*?)'\\s*$").find(it)?.groupValues?.get(1) }

// Settings come from ONE variable, APP_CONFIG (a JSON object), in mobile-ui/.env — this app's own env
// file, separate from backend-api/.env and client-ui/.env. An APP_CONFIG environment variable (CI) wins over
// the file. Each build type has its own section; its values become BuildConfig fields. Never put
// secrets here: they ship inside the APK.
val appConfigKeys = setOf("app_env", "api_base_url", "web_url")
val appConfig: Map<String, Map<String, String>> = run {
    val raw = envSetting("APP_CONFIG") ?: return@run emptyMap()
    val parsed = runCatching { JsonSlurper().parseText(raw) }.getOrElse {
        throw GradleException("APP_CONFIG in mobile-ui/.env is not valid JSON: ${it.message}")
    } as? Map<*, *> ?: throw GradleException("APP_CONFIG in mobile-ui/.env must be a JSON object")
    parsed.map { (type, section) ->
        val fields = section as? Map<*, *> ?: throw GradleException("APP_CONFIG.$type must be an object")
        val unknown = fields.keys.map { it.toString() }.filterNot { it in appConfigKeys }
        if (unknown.isNotEmpty()) throw GradleException("APP_CONFIG.$type has unknown settings: ${unknown.joinToString()}")
        type.toString() to fields.entries.associate { (k, v) -> k.toString() to (v?.toString() ?: "") }
    }.toMap()
}
val appConfigDefaults = mapOf(
    "debug" to mapOf("app_env" to "local", "api_base_url" to "http://10.0.2.2:1000", "web_url" to "http://10.0.2.2:1001"),
    "release" to mapOf("app_env" to "prod", "api_base_url" to "https://api.tthoron.ai", "web_url" to "https://tthoron.ai"),
)
val unknownTypes = appConfig.keys - appConfigDefaults.keys
if (unknownTypes.isNotEmpty()) throw GradleException("APP_CONFIG has unknown build types: ${unknownTypes.joinToString()} (use debug, release)")

// Release signing and Play credentials: SIGNING_CONFIG, a flat JSON object. SECRET: never put its values in
// BuildConfig, logs or error messages. Without it, release builds are unsigned.
val keystoreKeys = listOf("store_file", "store_password", "key_alias", "key_password")
val signingValues: Map<String, String> = run {
    val raw = envSetting("SIGNING_CONFIG") ?: return@run emptyMap()
    // The parser's own message quotes the input, so it is left out.
    val parsed = runCatching { JsonSlurper().parseText(raw) }.getOrNull() as? Map<*, *>
        ?: throw GradleException("SIGNING_CONFIG must be a valid JSON object")
    val unknown = parsed.keys.map { it.toString() } - keystoreKeys.toSet() - "play_credentials_file"
    if (unknown.isNotEmpty()) throw GradleException("SIGNING_CONFIG has unknown settings: ${unknown.joinToString()}")
    parsed.entries.associate { (k, v) -> k.toString() to (v?.toString() ?: "") }.filterValues { it.isNotBlank() }
}
val missingKeystoreKeys = keystoreKeys.filterNot { it in signingValues }
val hasKeystore = missingKeystoreKeys.isEmpty()
if (!hasKeystore && missingKeystoreKeys.size < keystoreKeys.size) {
    throw GradleException("SIGNING_CONFIG is missing: ${missingKeystoreKeys.joinToString()}")
}

// What `publishToPlay -Ptarget=<name>` does: PLAY_CONFIG, a JSON object with a section per target. A section
// replaces the default of the same name.
class PlayTarget(val upload: Boolean, val track: String, val fromTrack: String?, val status: ReleaseStatus, val userFraction: Double?)

val playTarget: PlayTarget? = providers.gradleProperty("target").orNull?.let { name ->
    val defaults = mapOf(
        "internal" to mapOf("action" to "upload", "track" to "internal", "status" to "completed"),
        "production" to mapOf(
            "action" to "promote",
            "from_track" to "internal",
            "track" to "production",
            "status" to "inProgress",
            "user_fraction" to "0.1",
        ),
    )
    val configured = envSetting("PLAY_CONFIG")?.let { raw ->
        runCatching { JsonSlurper().parseText(raw) }.getOrNull() as? Map<*, *>
            ?: throw GradleException("PLAY_CONFIG must be a valid JSON object")
    }.orEmpty()
    val targets = defaults + configured.entries.associate { (k, v) -> k.toString() to v }
    val where = "PLAY_CONFIG.$name"
    if (name !in targets) throw GradleException("Unknown publish target '$name' (use ${targets.keys.joinToString()})")
    val section = (targets[name] as? Map<*, *> ?: throw GradleException("$where must be an object"))
        .entries.associate { (k, v) -> k.toString() to (v?.toString() ?: "") }.filterValues { it.isNotBlank() }
    val unknown = section.keys - setOf("action", "track", "from_track", "status", "user_fraction")
    if (unknown.isNotEmpty()) throw GradleException("$where has unknown settings: ${unknown.joinToString()}")

    val upload = when (section["action"]) {
        "upload" -> true
        "promote" -> false
        else -> throw GradleException("$where.action must be upload or promote")
    }
    val status = when (section["status"]) {
        "draft" -> ReleaseStatus.DRAFT
        "inProgress" -> ReleaseStatus.IN_PROGRESS
        "completed" -> ReleaseStatus.COMPLETED
        else -> throw GradleException("$where.status must be draft, inProgress or completed")
    }
    val fraction = if (status != ReleaseStatus.IN_PROGRESS) {
        null
    } else {
        section["user_fraction"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it < 1.0 }
            ?: throw GradleException("$where.user_fraction must be between 0 and 1 (exclusive) when status is inProgress")
    }
    val fromTrack = section["from_track"]
    if (!upload && fromTrack == null) throw GradleException("$where.from_track is required when action is promote")

    // Fail before a long build, not after it.
    if (upload && !hasKeystore) throw GradleException("Publishing '$name' needs the keystore settings in SIGNING_CONFIG")
    if (upload && !file(signingValues.getValue("store_file")).isFile) throw GradleException("SIGNING_CONFIG.store_file does not exist")
    val credentials = signingValues["play_credentials_file"]
    if (credentials != null && !file(credentials).isFile) throw GradleException("SIGNING_CONFIG.play_credentials_file does not exist")
    if (credentials == null && !providers.environmentVariable("ANDROID_PUBLISHER_CREDENTIALS").isPresent) {
        throw GradleException("Publishing '$name' needs SIGNING_CONFIG.play_credentials_file (or ANDROID_PUBLISHER_CREDENTIALS)")
    }
    PlayTarget(upload, section["track"] ?: throw GradleException("$where.track is required"), fromTrack, status, fraction)
}

fun com.android.build.api.dsl.ApplicationBuildType.appConfigFields(type: String) {
    val values = appConfigDefaults.getValue(type) + appConfig[type].orEmpty().filterValues { it.isNotBlank() }
    buildConfigField("String", "APP_ENV", "\"${values.getValue("app_env")}\"")
    buildConfigField("String", "API_BASE_URL", "\"${values.getValue("api_base_url").trimEnd('/')}\"")
    buildConfigField("String", "WEB_URL", "\"${values.getValue("web_url").trimEnd('/')}\"")
}

android {
    namespace = "ai.tthoron.app"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "ai.tthoron.app"
        versionCode = 1
        versionName = "0.1.0"
    }

    // local.properties is machine-specific and written by Android Studio.
    lint.disable += "PropertyEscape"

    testOptions.unitTests.isIncludeAndroidResources = true

    signingConfigs {
        if (hasKeystore) {
            create("release") {
                storeFile = file(signingValues.getValue("store_file"))
                storePassword = signingValues.getValue("store_password")
                keyAlias = signingValues.getValue("key_alias")
                keyPassword = signingValues.getValue("key_password")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            appConfigFields("debug")
        }
        release {
            appConfigFields("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            // TODO(APP-001): flavors per build-logic SPEC §4.
        }
    }
}

// Baseline screenshots of every screen (src/test/.../ScreenshotTest.kt), committed to git.
roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

play {
    signingValues["play_credentials_file"]?.let { serviceAccountCredentials.set(file(it)) }
    playTarget?.let { target ->
        track.set(target.track)
        releaseStatus.set(target.status)
        target.userFraction?.let { userFraction.set(it) }
        if (target.upload) {
            // Asks Play for the next free versionCode, so it is only on while uploading: other builds stay offline.
            resolutionStrategy.set(ResolutionStrategy.AUTO)
        } else {
            fromTrack.set(target.fromTrack)
            promoteTrack.set(target.track)
        }
    }
}

tasks.register("publishToPlay") {
    group = "publishing"
    description = "Publishes to Google Play as set in PLAY_CONFIG. Needs -Ptarget=internal or -Ptarget=production."
    when (playTarget?.upload) {
        true -> dependsOn("publishReleaseBundle")
        false -> dependsOn("promoteReleaseArtifact")
        null -> doFirst { throw GradleException("Choose a target: -Ptarget=internal or -Ptarget=production") }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:datastore"))
    implementation(project(":core:navigation"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:desk"))
    implementation(project(":feature:thread"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:lens"))
    implementation(project(":feature:workspace"))
    implementation(project(":feature:library"))
    implementation(project(":feature:agents"))
    implementation(project(":feature:docs"))
    implementation(project(":feature:image"))
    implementation(project(":feature:usage"))
    implementation(project(":feature:wallet"))
    implementation(project(":feature:plans"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:onboarding"))

    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    kspTest(libs.hilt.compiler)
}
