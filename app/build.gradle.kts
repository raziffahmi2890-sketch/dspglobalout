import java.io.File
import java.util.Base64

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 1. Ambil kredensial dari Environment Variables (GitHub Secrets)
val envKeystorePath = System.getenv("KEYSTORE_PATH") ?: "release.jks"
val envKeystoreBase64 = System.getenv("KEYSTORE_BASE64") ?: System.getenv("SIGNING_KEY")
val envStorePassword = System.getenv("KEYSTORE_PASSWORD")
    ?: System.getenv("KEY_STORE_PASSWORD")
    ?: System.getenv("STORE_PASSWORD")
val envKeyAlias = System.getenv("KEY_ALIAS")
    ?: System.getenv("ALIAS")
    ?: "rafa-audio-key"
val envKeyPassword = System.getenv("KEY_PASSWORD") ?: envStorePassword

// 2. Cari file keystore di folder app/ atau root proyek, atau buat dari Base64 GitHub Secret
val resolvedKeystoreFile: File? = run {
    val appFile = File(projectDir, envKeystorePath)
    val rootFile = rootProject.file(envKeystorePath)
    val directFile = File(envKeystorePath)
    
    when {
        appFile.exists() -> appFile
        rootFile.exists() -> rootFile
        directFile.exists() -> directFile
        !envKeystoreBase64.isNullOrBlank() -> {
            val decodedFile = File(layout.buildDirectory.asFile.get(), "keystore/release-ci.jks")
            decodedFile.parentFile.mkdirs()
            val cleanBase64 = envKeystoreBase64.replace("\\s".toRegex(), "")
            decodedFile.writeBytes(Base64.getDecoder().decode(cleanBase64))
            decodedFile
        }
        else -> null
    }
}

val hasReleaseSigning: Boolean =
    resolvedKeystoreFile != null &&
            resolvedKeystoreFile.exists() &&
            !envStorePassword.isNullOrBlank() &&
            !envKeyPassword.isNullOrBlank()

if (hasReleaseSigning) {
    println("✅ Release signing aktif menggunakan keystore: ${resolvedKeystoreFile?.absolutePath}")
} else {
    println("⚠️ Release signing tidak lengkap, menggunakan debug signing sementara.")
}

android {
    namespace = "com.rafaaudio.dspglobalout"
    compileSdk = 36
    
    defaultConfig {
        applicationId = "com.rafaaudio.dspglobalout"
        minSdk = 28
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE")?.toIntOrNull() ?: 1)
        versionName = System.getenv("VERSION_NAME") ?: "1.0.0"
        
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
        
        externalNativeBuild {
            cmake {
                cppFlags += listOf("-std=c++17", "-O3", "-ffast-math", "-Wall")
                arguments += listOf(
                    "-DANDROID_STL=c++_shared",
                    "-DANDROID_TOOLCHAIN=clang"
                )
            }
        }
    }
    
    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = resolvedKeystoreFile
                storePassword = envStorePassword
                keyAlias = envKeyAlias
                keyPassword = envKeyPassword
                enableV1Signing = true
                enableV2Signing = true
            }
        }
    }
    
    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
        debug {
            applicationIdSuffix = ".debug"
            isDebuggable = true
        }
    }
    
    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    
    kotlin {
        jvmToolchain(17)
    }
    
    buildFeatures {
        compose = true
        prefab = true
        buildConfig = true
    }
    
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.02.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)
    
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.10.0")
    
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    
    // Coroutines & DataStore for presets persistence
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("androidx.datastore:datastore-preferences:1.1.2")
    
    // Low-latency C++ Audio Engine via Prefab
    implementation("com.google.oboe:oboe:1.9.0")
    
    // Unit & Instrumentation tests
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
