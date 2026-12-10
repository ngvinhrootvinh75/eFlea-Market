plugins {
    alias(libs.plugins.android.application)
    id("com.google.gms.google-services")
}

android {
    namespace = "com.example.efleamarket"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.efleamarket"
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
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)

    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // Google Sign-In
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // Credential Manager & Google ID (for modern Google Sign-In)
    implementation("androidx.credentials:credentials:1.6.0")
    implementation("androidx.credentials:credentials-play-services-auth:1.6.0")
    implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")

    // Facebook Login SDK
    implementation("com.facebook.android:facebook-login:19.0.1")

    // Tai anh tu internet
    implementation("com.github.bumptech.glide:glide:4.16.0")

    implementation("com.cloudinary:cloudinary-android:3.1.2")
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)

    implementation("org.osmdroid:osmdroid-android:6.1.20")

    implementation("com.google.firebase:firebase-messaging")
    implementation("androidx.work:work-runtime:2.10.0")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}