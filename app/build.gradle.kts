plugins {
	alias(libs.plugins.android.application)
	alias(libs.plugins.kotlin.compose)
	alias(libs.plugins.ksp)
	id("com.google.gms.google-services")
}

android {
	namespace = "com.technolifestyle.yaad"
	compileSdk {
		version = release(37) {
			minorApiLevel = 1
		}
	}
	
	buildFeatures { buildConfig = true }
	defaultConfig {
		val server = providers.gradleProperty("QUICKSTART_SERVER_URL").getOrElse("")
		buildConfigField("String", "QUICKSTART_SERVER_URL", "\"$server\"")
	}
	
	packaging { jniLibs.pickFirsts += "**/libaosl.so" } // two Agora libraries share it
	
	defaultConfig {
		applicationId = "com.technolifestyle.yaad"
		minSdk = 28
		targetSdk = 37
		versionCode = 1
		versionName = "1.0"
		
		testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
	}
	
	buildTypes {
		release {
			optimization {
				enable = true
				packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
			}
		}
	}
	compileOptions {
		sourceCompatibility = JavaVersion.VERSION_11
		targetCompatibility = JavaVersion.VERSION_11
	}
	buildFeatures {
		compose = true
		buildConfig = true
	}
}

dependencies {
	implementation(platform(libs.androidx.compose.bom))
	implementation(libs.androidx.activity.compose)
	implementation(libs.androidx.compose.material3)
	implementation(libs.androidx.compose.material.icons.extended)
	implementation(libs.androidx.compose.ui)
	implementation(libs.androidx.compose.ui.graphics)
	implementation(libs.androidx.compose.ui.tooling.preview)
	implementation(libs.androidx.core.ktx)
	implementation(libs.androidx.lifecycle.runtime.ktx)
	implementation(libs.androidx.lifecycle.runtime.compose)
	implementation(libs.androidx.lifecycle.viewmodel.compose)
	implementation(libs.coil.compose)
	implementation(libs.commonmark)
	implementation(libs.mlkit.text.recognition)
	implementation(libs.kotlinx.coroutines.play.services)
	testImplementation(libs.junit)
	testImplementation(libs.kotlinx.coroutines.test) // check Maven/Gradle for latest release
	testImplementation(libs.json)
	androidTestImplementation(platform(libs.androidx.compose.bom))
	androidTestImplementation(libs.androidx.compose.ui.test.junit4)
	androidTestImplementation(libs.androidx.espresso.core)
	androidTestImplementation(libs.androidx.junit)
	debugImplementation(libs.androidx.compose.ui.test.manifest)
	debugImplementation(libs.androidx.compose.ui.tooling)
	
	implementation(platform(libs.firebase.bom))
	implementation(libs.google.firebase.ai)
	implementation(libs.firebase.appcheck.playintegrity)
	debugImplementation(libs.firebase.appcheck.debug)
	implementation(libs.androidx.room.ktx)
	ksp(libs.androidx.room.compiler)
	implementation(libs.androidx.appfunctions)
	ksp(libs.androidx.appfunctions.compiler)
	
	implementation(libs.litertlm.android) // or newer
	
	implementation(libs.androidx.work.runtime.ktx) // or newer
	
	implementation(libs.kotlinx.serialization.json)
	
	implementation(libs.full.sdk)
	implementation(libs.rtm.sdk.lite)
	implementation(libs.retrofit)
	implementation(libs.converter.gson)
	implementation(libs.okhttp)
	implementation(libs.androidx.lifecycle.runtime.compose.v2100)
	implementation(libs.androidx.lifecycle.viewmodel.compose.v2100)
}