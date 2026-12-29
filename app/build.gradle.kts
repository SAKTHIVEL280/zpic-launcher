import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
}

android {
    namespace = "com.zpic.launcher"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.zpic.launcher"
        minSdk = 29
        targetSdk = 37
        versionCode = 49
        versionName = "2.5.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    // The key every published Zpic is signed with, so each update installs over the last one. It comes from
    // keystore.properties here or ZPIC_KEYSTORE* variables in CI, and is never committed. Without one, release
    // builds fall back to the debug key: fine for trying a build, but such an APK can't update a published one.
    val keyProps = Properties().apply {
        rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }
    fun key(name: String, env: String): String? = keyProps.getProperty(name) ?: System.getenv(env)?.takeIf { it.isNotBlank() }
    val storePath = key("storeFile", "ZPIC_KEYSTORE")
    signingConfigs {
        if (storePath != null) create("zpic") {
            storeFile = rootProject.file(storePath)
            storePassword = key("storePassword", "ZPIC_KEYSTORE_PASSWORD")
            keyAlias = key("keyAlias", "ZPIC_KEY_ALIAS")
            keyPassword = key("keyPassword", "ZPIC_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("zpic") ?: signingConfigs.getByName("debug")
        }
    }
    buildFeatures { compose = true }
    // Zpic is in English only: the libraries' strings in eighty other languages were a third of resources.arsc.
    androidResources { localeFilters += listOf("en") }
    // Nothing reads these at run time: licence texts, Kotlin's reflection metadata (no kotlin-reflect here) and
    // version files only made the APK bigger. The dependency list is Google Play's, and F-Droid asks for it gone.
    packaging {
        // The code compressed in the APK. Stored raw (the default) it was 4.6 of the APK's 4.8 MB, and Zpic is
        // downloaded whole, from GitHub and by its own updater, with no store compressing it on the way. Android unpacks
        // it once at install; it runs the same after.
        dex { useLegacyPackaging = true }
        resources {
            excludes += listOf(
                "META-INF/**/LICENSE*", "META-INF/*.version", "META-INF/*.kotlin_module", "META-INF/**/*.properties",
                "kotlin/**", "**/*.kotlin_builtins", "DebugProbesKt.bin",
            )
        }
    }
    dependenciesInfo { includeInApk = false; includeInBundle = false }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        optIn.addAll(
            "androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
            "androidx.compose.foundation.ExperimentalFoundationApi",
            "androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.material3)
    implementation(libs.icons)
    implementation(libs.ui)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.datastore)
    implementation(libs.graphics.shapes)
    implementation(libs.serialization)
    implementation(libs.profileinstaller)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    // Driving the real screens on a device: home's gestures, arranging and settings search (HomeOnDeviceTest).
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test)
    debugImplementation(libs.compose.ui.test.manifest)
}
