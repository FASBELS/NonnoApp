plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val mapsApiKey =
    providers
        .environmentVariable("NONNO_MAPS_API_KEY")
        .orElse(
            providers.fileContents(rootProject.layout.projectDirectory.file(".env")).asText.map {
                text ->
                val entry = Regex("""^\s*NONNO_MAPS_API_KEY\s*=\s*(.*)$""")
                text
                    .lineSequence()
                    .mapNotNull { entry.matchEntire(it)?.groupValues?.get(1) }
                    .lastOrNull()
                    ?.substringBefore(" #")
                    ?.trim()
                    ?.removeSurrounding("\"")
                    ?.removeSurrounding("'")
                    .orEmpty()
            },
        )
        .orElse("")
        .get()
        .trim()

// Compile only the provider selected for this installation.
val useGoogleMaps = mapsApiKey.isNotEmpty()

android {
    sourceSets.getByName("main").kotlin.srcDir(
        if (useGoogleMaps) "src/google/kotlin" else "src/maplibre/kotlin",
    )
    namespace = "com.example.nonnoapp"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.nonnoapp"
        minSdk = 24
        targetSdk = 37
        versionCode = 43
        versionName = "1.4.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        manifestPlaceholders["mapsApiKey"] = mapsApiKey

        providers.gradleProperty("nonno.firebaseAppId").orNull?.let { appId ->
            resValue("string", "google_app_id", appId)
            resValue(
                "string",
                "google_api_key",
                providers.gradleProperty("nonno.firebaseApiKey").get(),
            )
            resValue(
                "string",
                "project_id",
                providers.gradleProperty("nonno.firebaseProjectId").get(),
            )
            resValue(
                "string",
                "gcm_defaultSenderId",
                providers.gradleProperty("nonno.firebaseSenderId").get(),
            )
        }
    }

    buildTypes {
        debug {
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"${providers.gradleProperty("nonno.apiUrl").orElse("http://127.0.0.1:8088/").get()}\"",
            )
        }
        release {
            buildConfigField(
                "String",
                "API_BASE_URL",
                "\"${providers.gradleProperty("nonno.apiUrl").orElse("").get()}\"",
            )
            optimization {
                // Scoped library optimization produced an invalid Kotlin class hierarchy at startup.
                enable = false
            }
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        buildConfig = true
        compose = true
        resValues = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    implementation(platform("com.google.firebase:firebase-bom:34.1.0"))
    implementation("com.google.firebase:firebase-messaging")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.work.runtime)
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation("com.google.android.gms:play-services-location:21.3.0")
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.navigation.compose)
    implementation(if (useGoogleMaps) libs.google.maps.android else libs.maplibre.android)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.1")

    debugImplementation(libs.androidx.compose.ui.tooling)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
