plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mdhaarishussain.findyourshot"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mdhaarishussain.findyourshot"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        // x86_64 is only for the test phone in the cloud. It stays in, so that the file that was tested is the file people install.
        // A test build sits beside the published app instead of asking people to remove it first.
        manifestPlaceholders["label"] = "@string/app_name"
        if (project.hasProperty("testBuild")) { applicationIdSuffix = ".test"; versionNameSuffix = "-test"; manifestPlaceholders["label"] = "Find Your Shot test" }
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Signed with the building machine's own throwaway key, for testing only. The Release workflow signs again with the app's own key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
        jniLibs.useLegacyPackaging = true
    }
    lint { abortOnError = false }
}

// The models are not kept in this repository. This stops a build without them early, with the reason.
val models = layout.projectDirectory.dir("src/main/assets/models")
tasks.named("preBuild") {
    doFirst { listOf("crop", "rating", "things").forEach { check(models.file("$it.onnx").asFile.exists()) { "Run tools/models/convert.py first: it fetches the models into $models" } } }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.onnxruntime.android)
}
