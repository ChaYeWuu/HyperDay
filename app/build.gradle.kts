import java.util.Properties
import java.io.FileInputStream

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.chayewuu.hypermatter"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.chayewuu.hypermatter"
        minSdk = 24
        targetSdk = 36
        versionCode = 5
        versionName = "1.3.1"
        ndk { abiFilters += "arm64-v8a" }
    }

    // Release signing: reads credentials from keystore.properties (gitignored).
    // The keystore is generated with keytool; see README for details.
    val keystoreProperties = Properties().apply {
        val f = rootProject.file("keystore.properties")
        if (f.exists()) load(FileInputStream(f))
    }

    signingConfigs {
        create("release") {
            if (keystoreProperties.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // R8 code + resource shrinking: strips unused library code
            // (Compose/Miuix/backdrop ship megabytes; without this the APK
            // is ~9MB of mostly-dead library classes). Consumer rules from
            // the dependencies plus app/proguard-rules.pro keep the rest.
            optimization {
                enable = true
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (keystoreProperties.isNotEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        // miuix-nav-android ships JVM 21 bytecode; inlining requires >= 21.
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
        isCoreLibraryDesugaringEnabled = true
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    buildFeatures {
        compose = true
        // Shizuku UserService IPC (IPrivilegedService.aidl).
        aidl = true
        // About page reads BuildConfig.VERSION_NAME instead of a hardcoded string.
        buildConfig = true
    }
}

androidComponents {
    onVariants { variant ->
        // Rename the built APK to HyperDay-v<versionName>.apk so release
        // attachments (GitHub / Gitee) carry a meaningful filename instead
        // of the default app-{debug,release}.apk.
        variant.outputs.forEach { output ->
            output.outputFileName.set(
                output.versionName.map { name -> "HyperDay-v$name.apk" }
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigationevent.compose)

    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)

    implementation(libs.kotlinx.serialization.json)
    implementation(libs.miuix.ui)
    implementation(libs.miuix.preference)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.material)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.nav)
    implementation(libs.kyant.backdrop)

    // Shizuku: privileged UserService + Sui support (超级岛 XMSF bypass).
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
}
