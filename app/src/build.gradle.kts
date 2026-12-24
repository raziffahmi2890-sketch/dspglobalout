plugins {
	id("com.android.application")
	id("org.jetbrains.kotlin.android")
	id("org.jetbrains.kotlin.plugin.compose")
}

android {
	namespace = "com.rafaaudio.dspglobalout"
	compileSdk = 35
	
	defaultConfig {
		applicationId = "com.rafaaudio.dspglobalout"
		minSdk = 28
		targetSdk = 35
		versionCode = 1
		versionName = "1.0"
		
		testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
		
		externalNativeBuild {
			cmake {
				cppFlags += "-std=c++17"
				arguments += "-DANDROID_STL=c++_shared"
			}
		}
		
		ndk {
			abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
		}
	}
	
	buildTypes {
		release {
			isMinifyEnabled = false
			proguardFiles(
				getDefaultProguardFile("proguard-android-optimize.txt"),
				"proguard-rules.pro"
			)
		}
	}
	
	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_17
		targetCompatibility = JavaVersion.VERSION_17
	}
	
	kotlinOptions {
		jvmTarget = "17"
	}
	
	buildFeatures {
		compose = true
		prefab = true
	}
	
	externalNativeBuild {
		cmake {
			path = file("src/main/cpp/CMakeLists.txt")
			version = "3.22.1"
		}
	}
	
	packaging {
		jniLibs {
			pickFirsts += "**/libc++_shared.so"
		}
		resources {
			excludes += "/META-INF/{AL2.0,LGPL2.1}"
		}
	}
}

dependencies {
	// Core & Lifecycle
	implementation("androidx.core:core-ktx:1.15.0")
	implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
	implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
	implementation("androidx.activity:activity-compose:1.9.3")
	
	// Jetpack Compose BOM
	val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
	implementation(composeBom)
	androidTestImplementation(composeBom)
	
	implementation("androidx.compose.ui:ui")
	implementation("androidx.compose.ui:ui-graphics")
	implementation("androidx.compose.ui:ui-tooling-preview")
	implementation("androidx.compose.material3:material3")
	implementation("androidx.compose.material:material-icons-extended")
	
	// Google Oboe (Real-time Low-latency Audio DSP)
	implementation("com.google.oboe:oboe:1.9.0")
	
	// Debug & Testing
	testImplementation("junit:junit:4.13.2")
	androidTestImplementation("androidx.test.ext:junit:1.2.1")
	androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
	androidTestImplementation("androidx.compose.ui:ui-test-junit4")
	debugImplementation("androidx.compose.ui:ui-tooling")
	debugImplementation("androidx.compose.ui:ui-test-manifest")
}