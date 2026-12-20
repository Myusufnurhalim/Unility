plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.unility"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.example.unility"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    // Navigation Component untuk navigasi antar Fragment / tujuan di aplikasi
    implementation("androidx.navigation:navigation-fragment-ktx:2.8.5")
    implementation("androidx.navigation:navigation-ui-ktx:2.8.5")
    // MapLibre Native Android SDK untuk menampilkan peta vector tiles (OpenFreeMap)
    implementation("org.maplibre.gl:android-sdk:13.6.1")
    // Google Play Services Location (FusedLocationProviderClient) untuk lokasi pengguna
    implementation("com.google.android.gms:play-services-location:21.3.0")
    // MapLibre Native SDK untuk menampilkan peta vektor & garis rute
    implementation("org.maplibre.gl:android-sdk:11.5.2")
    // FusedLocationProviderClient untuk mengambil lokasi pengguna saat ini
    implementation("com.google.android.gms:play-services-location:21.3.0")
}