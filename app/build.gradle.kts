// Tambahkan import ini di baris paling atas
import java.net.URL

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.google.android.libraries.mapsplatform.secrets.gradle.plugin)
    alias(libs.plugins.ksp)
    id("kotlin-parcelize")
    id("org.jetbrains.dokka")
}

android {
    namespace = "com.example.aplikasistockopnameperpus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.aplikasistockopnameperpus"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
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

    // PERBAIKAN UTAMA DI BLOK INI
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
        // 'jvmTarget' seharusnya tidak ada di sini untuk JavaCompile.
        // Konfigurasi ini dipindahkan ke blok kotlin { ... } di bawah.
    }

    // Ini adalah cara modern dan yang benar untuk mengatur target JVM Kotlin
    kotlin {
        jvmToolchain(11)
    }

    tasks.withType<org.gradle.api.tasks.compile.JavaCompile> {
        options.compilerArgs.add("-Xlint:deprecation")
        options.compilerArgs.add("-Xlint:unchecked")
    }
    buildFeatures {
        compose = true
        buildConfig = true
        viewBinding = true
        dataBinding = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Konfigurasi Dokka di luar blok `android { ... }`
// tasks.withType<org.jetbrains.dokka.gradle.DokkaTask>().configureEach {
//     dokkaSourceSets {
//         configureEach {
//             // Tentukan source set utama dari kode Kotlin Anda
//             sourceRoots.from(file("src/main/java")) // Folder source Kotlin biasanya di sini
//
//             // Sembunyikan package yang tidak relevan (opsional)
//             perPackageOption {
//                 matchingRegex.set(".*\\.internal.*") // Contoh: sembunyikan package internal
//                 suppress.set(true)
//             }
//
//             // Masukkan file README.md ke halaman utama dokumentasi (opsional)
//             includes.from("README.md")
//         }
//     }
// }



tasks.withType<org.jetbrains.dokka.gradle.DokkaTask>().configureEach {
    dokkaSourceSets {
        configureEach {
            // PASTIKAN BARIS INI BENAR
            sourceRoots.from(file("app/src/main/java"))


            // Verifikasi bahwa folder "src/main/java" di modul Anda
            // memang ada dan berisi package com.namaaplikasi.anda
        }
    }
}



dependencies {
    implementation(fileTree(mapOf("dir" to "libs", "include" to listOf("*.jar", "*.aar"))))

    implementation("com.opencsv:opencsv:5.7.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.activity:activity-ktx:1.9.0")
    implementation("androidx.fragment:fragment-ktx:1.8.1")

    val room_version = "2.6.1"
    implementation("androidx.room:room-runtime:$room_version")
    ksp("androidx.room:room-compiler:$room_version")
    implementation("androidx.room:room-ktx:$room_version")

    implementation("org.apache.poi:poi:5.2.5")
    implementation("org.apache.poi:poi-ooxml:5.2.5")

    implementation("com.google.android.flexbox:flexbox:3.0.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("com.google.android.material:material:1.12.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.generativeai)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.ui.test.junit4)
    debugImplementation(libs.androidx.ui.tooling)
    debugImplementation(libs.androidx.ui.test.manifest)
    implementation("androidx.glance:glance:1.1.0")
    implementation("androidx.glance:glance-appwidget:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}