import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // KSP — Kotlin Symbol Processing: Room dùng annotation @Entity, @Dao, @Database
    // KSP sẽ đọc các annotation này và tự sinh code SQL thực thi khi compile
    alias(libs.plugins.ksp)
}

// Chỉ bật plugin google-services khi đã có file app/google-services.json để app vẫn build được nếu thiếu file
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Đọc file local.properties để lấy GEMINI_API_KEY mà không bao giờ ghi khóa bí mật vào mã nguồn
val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val geminiApiKey: String = localProperties.getProperty("GEMINI_API_KEY", "").trim()
val escapedGeminiApiKey: String = geminiApiKey
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

// Kiểm tra xem người dùng đã thêm file google-services.json của Firebase chưa
val hasGoogleServicesFile: Boolean = file("google-services.json").exists()

android {
    namespace = "com.example.aimentor"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.aimentor"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Đưa API key và cờ cấu hình vào BuildConfig để code kiểm tra an toàn khi chạy
        buildConfigField("String", "GEMINI_API_KEY", "\"$escapedGeminiApiKey\"")
        buildConfigField("boolean", "HAS_GEMINI_API_KEY", geminiApiKey.isNotEmpty().toString())
        buildConfigField("boolean", "HAS_GOOGLE_SERVICES", hasGoogleServicesFile.toString())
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
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.kotlinx.coroutines.play.services)

    // Room — SQLite wrapper hướng đối tượng để lưu lịch sử câu hỏi/trả lời cục bộ
    // Ưu điểm: type-safe queries, migration tự động, hỗ trợ coroutines/Flow
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    // ksp thay cho annotationProcessor: nhanh hơn, tương thích Kotlin tốt hơn
    ksp(libs.androidx.room.compiler)

    // WorkManager — đảm bảo tác vụ nền chạy dù app bị kill, thiết bị restart
    // Dùng cho: retry câu hỏi offline, nhắc nhở bookmark
    implementation(libs.androidx.work.runtime.ktx)

    // Security Crypto — EncryptedSharedPreferences bảo vệ dữ liệu nhạy cảm
    implementation(libs.androidx.security.crypto)

    testImplementation(libs.junit)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.kotlin)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
