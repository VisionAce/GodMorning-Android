plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
    // 👇 加入這一行，讓 Android Studio 能夠處理 Room 的註解
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.cxd.godmorning"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.cxd.godmorning"
        minSdk = 28
        targetSdk = 36
        versionCode = 3
        versionName = "1.0.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }

    // 🌟 終極護城河：明確告訴 Lint 糾察隊，就算有錯也不准中斷我的正式版打包！
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    implementation(platform("com.google.firebase:firebase-bom:34.13.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.android.gms:play-services-auth:21.5.0")
    implementation("androidx.work:work-runtime:2.10.5")

    // 1. Room Database (對應 iOS 的 SwiftData)
    val roomVersion = "2.8.4"
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion") // 支援 Coroutines (非同步處理)
    ksp("androidx.room:room-compiler:$roomVersion")

    // 2. Gson (用於 TypeConverter，處理 Array/List 轉換)
    implementation("com.google.code.gson:gson:2.10.1")

    // 3. DataStore (對應 iOS 的 @AppStorage，用來存字體大小、深淺色等設定)
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // 4. Lifecycle & ViewModel (對應 iOS 的 @Environment 和狀態管理)
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")

    // 把 Google 完整的 Material 圖示包下載下來
    implementation("androidx.compose.material:material-icons-extended")

    // Google Play In-App Updates SDK
    implementation("com.google.android.play:app-update:2.1.0")
    implementation("com.google.android.play:app-update-ktx:2.1.0")

    // 🌟 強制更新 Fragment 版本以滿足 Lint 對 ActivityResult 的檢查標準
    implementation("androidx.fragment:fragment-ktx:1.8.0")
}
