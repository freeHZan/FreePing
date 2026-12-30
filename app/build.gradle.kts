import java.io.File
import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.reed.speed2"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.reed.speed2"
        minSdk = 26
        targetSdk = 34
        versionCode = 165
        versionName = "165.0"
    }

    signingConfigs {
        // Sign debug builds with the SAME keystore as the hand-built
        // Java app (../build.sh), so a Compose build installs as an
        // upgrade over the existing com.reed.speed instead of failing
        // with a signature mismatch.
        getByName("debug") {
            storeFile = rootProject.file("../debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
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
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // 本地离线 Robolectric 依赖仓（仅作者机器存在时启用，克隆构建走默认远程）
                val roboDeps = File("/home/hatch/workspace/android-build/robolectric-deps")
                if (roboDeps.isDirectory) it.systemProperty("robolectric.dependency.repo.url", roboDeps.toURI().toString())
                // preview-shot.sh 参数透传（只影响单元测试，不进 APK）
                listOf("preview.page", "preview.light", "preview.out", "preview.fontScale", "preview.amoled", "preview.lang").forEach { k ->
                    System.getProperty(k)?.let { v -> it.systemProperty(k, v) }
                }
                // preview 参数不进 Gradle 输入指纹，强制重跑防拿到旧图
                it.outputs.upToDateWhen { false }
            }
        }
    }
    packaging {
        resources {
            excludes += "nonJvmMain/**"
            excludes += "commonMain/**"
            excludes += "nativeMain/**"
            excludes += "jvmMain/**"
            excludes += "META-INF/*.kotlin_module"
            excludes += "META-INF/kotlin-project-structure-metadata.json"
            excludes += "META-INF/*.version"
            pickFirsts += "META-INF/**"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // v88 交付前视觉核实：Robolectric 原生图形渲染真实 Compose 页面截图（只在 test，不进 APK）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
}


// 开源仓库图标以 base64 文本存 assets-b64/（纯文本推送），构建前解码回 res；
// 本地源码已有 webp 且无 assets-b64 时跳过。
val decodeAssetsB64 by tasks.registering {
    val srcDir = rootProject.file("assets-b64")
    onlyIf { srcDir.isDirectory }
    doLast {
        srcDir.walkTopDown().filter { it.isFile && it.name.endsWith(".b64") }.forEach { f ->
            val rel = f.relativeTo(srcDir).path.removeSuffix(".b64")
            val out = rootProject.file(rel)
            out.parentFile.mkdirs()
            out.writeBytes(Base64.getMimeDecoder().decode(f.readText()))
        }
    }
}
tasks.named("preBuild") { dependsOn(decodeAssetsB64) }
