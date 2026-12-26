import org.gradle.api.tasks.testing.Test

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val appVersionName = providers.gradleProperty("APP_VERSION_NAME").getOrElse("1.0.0")
val appVersionCode = providers.gradleProperty("APP_VERSION_CODE").getOrElse("20261226").toIntOrNull()
    ?: error("APP_VERSION_CODE 必须是整数")

// -Pabi=arm64-v8a / x86_64 只构建指定 ABI；默认或用 both 时构建全部受支持 ABI。
val supportedAbis = listOf("arm64-v8a", "x86_64")
val requestedAbi = providers.gradleProperty("abi").orNull?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
val selectedAbis: List<String> = if (requestedAbi == null || requestedAbi == "all" || requestedAbi == "both") {
    supportedAbis
} else if (requestedAbi in supportedAbis) {
    listOf(requestedAbi)
} else {
    error("不支持的 ABI '$requestedAbi'。可选值：arm64-v8a、x86_64、both。")
}

android {
    namespace = "com.bmursic.bmusicdownloader"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.bmursic.bmusicdownloader"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = appVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
        // FFmpegKit 的 FFmpeg 原生库只发布 64 位 ABI；不要把只有 32 位辅助库的 APK 发给 32 位设备。
        ndk {
            abiFilters += selectedAbis
        }
    }

    // 这是公开的个人打包签名，只用于让自行构建的安装包能够覆盖安装。
    // 密钥并不保密，因此它不能证明 APK 的来源或可信度。
    signingConfigs {
        create("publicRelease") {
            storeFile = rootProject.file("signing/bmursic-public.keystore")
            storePassword = "bmursic-public"
            keyAlias = "bmursic"
            keyPassword = "bmursic-public"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.getByName("publicRelease")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.documentfile:documentfile:1.0.1")

    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")

    // FFmpegKit 的维护分支：使用 FFmpegKit 原 API 与包名，LGPL 音频构建。
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-audio:8.1.9")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")

    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:rules:1.6.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.6.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.12.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// 真实缓存夹具只从被 .gitignore 排除的目录读取；CI 未设置时相关测试会自动跳过。
tasks.withType<Test>().configureEach {
    systemProperty("bmursic.fixture.root", System.getenv("BMURSIC_FIXTURE_ROOT") ?: "")
}
