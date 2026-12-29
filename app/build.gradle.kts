import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// GitHub Actions'ta derleme numarası, yerelde 1. İş akışındaki sürüm etiketiyle aynı kalmalıdır.
val buildNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "app.tapfetch"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.tapfetch"
        minSdk = 29
        targetSdk = 35
        versionCode = buildNumber
        versionName = "3.0.$buildNumber"
    }

    defaultConfig {
        ndk {
            // Telefonlar ARM kullanır; emülatör için -PemulatorAbi ile derleyin.
            abiFilters += if (project.hasProperty("emulatorAbi")) listOf("x86_64") else listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    packaging {
        // yt-dlp'nin Python'u çalıştırılabilir dosya olarak diske açılmalıdır.
        jniLibs.useLegacyPackaging = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    // GPL-3.0: uygulamanın lisansını da belirler.
    implementation("io.github.junkfood02.youtubedl-android:library:0.18.1")

    testImplementation("junit:junit:4.13.2")
    // android.jar içindeki org.json yalnızca boş gövdelerden oluşur; JVM testleri gerçeğini ister.
    testImplementation("org.json:json:20240303")
}
