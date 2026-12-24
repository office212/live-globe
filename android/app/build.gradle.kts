import java.util.Properties
import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Release signing comes from the environment (CI repository secrets) or from android/keystore.properties
// on a developer machine. Neither the key nor its passwords are ever committed.
val keyProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun signing(name: String): String? = System.getenv(name) ?: keyProps.getProperty(name)

// versionCode grows with every CI build; local builds use 1
val ciBuild = (System.getenv("GITHUB_RUN_NUMBER") ?: "0").toInt()

android {
    namespace = "com.office212.liveglobe"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.office212.liveglobe"
        minSdk = 26
        targetSdk = 35
        versionCode = 100 + ciBuild
        versionName = "0.1.$ciBuild"
    }

    signingConfigs {
        create("release") {
            val store = signing("LG_KEYSTORE_FILE")
            if (store != null) {
                storeFile = file(store)
                storePassword = signing("LG_KEYSTORE_PASSWORD")
                keyAlias = signing("LG_KEY_ALIAS")
                keyPassword = signing("LG_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // no key, no release: a release build without the permanent key fails instead of producing an APK that cannot update
            signingConfig = if (signing("LG_KEYSTORE_FILE") != null) signingConfigs.getByName("release") else null
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    androidResources { noCompress += listOf("bin") }
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { it.systemProperty("roborazzi.test.record", "true"); it.maxHeapSize = "3g"; it.maxParallelForks = 3
            // a failed test says in the log what it found, not only where: on GitHub the log is all there is
            it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            // the libraries that go into the APK, for LicensesTest: each needs its line on the licences screen
            it.jvmArgumentProviders.add { listOf("-Dapp.libraries=" + configurations["releaseRuntimeClasspath"].incoming.resolutionResult.allComponents
                .mapNotNull { c -> (c.id as? ModuleComponentIdentifier)?.run { "$group:$module" } }.joinToString(",")) } }
    }
}

// The shared station and country list: the same file the website reads, copied in at build time
// so the app opens with it even before its first network refresh.
val copyCatalog by tasks.registering(Copy::class) {
    from(rootProject.file("../data/catalog.json"))
    into(layout.buildDirectory.dir("generated/catalog"))
    // the website's own flag files, so both sides show the same flags
    from(rootProject.file("../vendor/flags")) { into("flags") }
    // the website's feature list, shown as "מה חדש וכל היכולות"
    from(rootProject.file("../features.json"))
    // the licences the repository keeps already, for "רישיונות קוד פתוח"; those of the app alone are in src/main/assets/licenses
    for ((file, name) in listOf("LICENSE" to "live-globe", "vendor/COUNTRIES-110M-LICENSE.txt" to "world-atlas", "vendor/FLAGS-LICENSE.txt" to "country-flag-icons",
        "vendor/FEATHER-LICENSE.txt" to "feather", "fonts/heebo-OFL.txt" to "heebo", "fonts/karantina-OFL.txt" to "karantina", "data/WORLD-COUNTRIES-LICENSE.txt" to "world-countries",
        "data/COUNTRY-NAMES-LICENSE.txt" to "i18n-iso-countries", "data/TIMEZONES-LICENSE.txt" to "countries-and-timezones", "data/CONTINENTS-LICENSE.txt" to "countries-list"))
        from(rootProject.file("../$file")) { into("licenses"); rename { "$name.txt" } }
}
android.sourceSets.getByName("main").assets.srcDir(layout.buildDirectory.dir("generated/catalog"))
tasks.named("preBuild") { dependsOn(copyCatalog) }

dependencies {
    val media3 = "1.5.1"
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.media3:media3-exoplayer:$media3")
    implementation("androidx.media3:media3-exoplayer-hls:$media3")
    implementation("androidx.media3:media3-session:$media3")
    implementation("androidx.media3:media3-ui:$media3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    implementation("com.google.zxing:core:3.5.3") // QR codes, drawn locally
    testImplementation("junit:junit:4.13.2")
    // screens rendered on the JVM (Robolectric native graphics), for design review without a GPU
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.39.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.39.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("org.json:json:20240303")
}
