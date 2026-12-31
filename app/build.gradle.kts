plugins {
    alias(libs.plugins.android.application)
    // AGP 9 compiles Kotlin by itself; these two add Compose and code generation for Room.
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.diegodavid.supersave"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.diegodavid.supersave"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // "SuperSave Test": a second app with its own data, to try things on a phone
        // without touching the real SuperSave. Install it with installSandbox.
        create("sandbox") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".sandbox"
            matchingFallbacks += "debug"
        }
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
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Lets MigrationTest read the exported schemas.
                it.systemProperty("schemas", "$projectDir/schemas")
                it.maxHeapSize = "1536m"
                it.maxParallelForks = 2
                it.systemProperty("robolectric.graphicsMode", "NATIVE")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.systemProperty("roborazzi.test.record", "true")
            }
        }
    }
    // D22: only English and Spanish resources are packaged.
    androidResources {
        localeFilters += listOf("en", "es")
        generateLocaleConfig = true
    }
}

ksp {
    // Room writes the database schema to this folder, so schema changes show up in git.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.androidx.work.runtime.ktx)

    testImplementation(libs.junit)
    // The repository is tested on the PC with a real in-memory Room database (Robolectric).
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    // Screens are drawn to PNGs on the PC (build/screenshots) to check how they look.
    testImplementation(libs.roborazzi)
    testImplementation(libs.androidx.junit)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
