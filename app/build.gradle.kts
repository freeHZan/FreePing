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
        versionCode = 145
        versionName = "145.0"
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
                // preview-shot.sh 参数透传（只影响单元测试，不进 APK）
                listOf("preview.page", "preview.light", "preview.out", "preview.fontScale").forEach { k ->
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
    implementation("io.github.kyant0:backdrop:1.0.0")
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    // v88 交付前视觉核实：Robolectric 原生图形渲染真实 Compose 页面截图（只在 test，不进 APK）
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("androidx.compose.ui:ui-test-manifest")
}

// 图标以 base64 文本存放在 ../assets-b64，构建前自动解码到 res（见 README）
val decodeAssetsB64 by tasks.registering {
    doLast {
        val root = rootProject.file("assets-b64")
        if (root.exists()) {
            root.walkTopDown().filter { it.isFile && it.name.endsWith(".webp.b64") }.forEach { f ->
                val rel = f.relativeTo(root).path.removeSuffix(".b64")
                val out = rootProject.file(rel)
                val bytes = java.util.Base64.getMimeDecoder().decode(f.readText())
                if (!out.exists() || !out.readBytes().contentEquals(bytes)) {
                    out.parentFile.mkdirs()
                    out.writeBytes(bytes)
                }
            }
        }
    }
}
tasks.named("preBuild") { dependsOn(decodeAssetsB64) }
