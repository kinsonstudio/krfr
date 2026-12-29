plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }

    namespace = "com.github.krfr"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.github.krfr"
        minSdk = 26
        targetSdk = 35
        versionCode = 21
        versionName = "2.4.4"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "dist"

    productFlavors {
        // 官方版：完整功能，GitHub Release / 官网分发
        create("official") {
            dimension = "dist"
            applicationId = "com.github.krfr"
            buildConfigField("boolean", "OSS", "false")
        }
        // 开源版：仓库源码默认构建，功能裁剪、包名独立、界面固定原生风格
        create("oss") {
            dimension = "dist"
            applicationId = "com.github.krfr.oss"
            buildConfigField("boolean", "OSS", "true")
        }
    }

    signingConfigs {
        create("release") {
            val keystoreProps = file(System.getProperty("user.home") + "/.keystore/krfr.properties")
            if (keystoreProps.exists()) {
                val props = keystoreProps.readLines().mapNotNull { line ->
                    val idx = line.indexOf('=')
                    if (idx > 0) line.substring(0, idx) to line.substring(idx + 1) else null
                }.toMap()
                storeFile = file(props.getValue("storeFile"))
                storePassword = props.getValue("storePassword")
                keyAlias = props.getValue("keyAlias")
                keyPassword = props.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            // 正式签名发布；关闭混淆避免 Shizuku 反射调用被剥离
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Compose 1.9.5 显式版本（与 Liquid Glass 库要求一致）
    implementation("androidx.compose.ui:ui:1.9.5")
    implementation("androidx.compose.ui:ui-graphics:1.9.5")
    implementation("androidx.compose.ui:ui-tooling-preview:1.9.5")
    implementation("androidx.compose.foundation:foundation:1.9.5")
    implementation("androidx.compose.material3:material3:1.3.2")
    implementation("androidx.compose.material:material-icons-extended:1.7.8")

    // Liquid Glass（Kyant0/AndroidLiquidGlass）
    implementation("io.github.kyant0:backdrop:1.0.1")

    // 小米官方开源 MIUI 组件（Apache-2.0）
    implementation("top.yukonga.miuix.kmp:miuix-ui:0.9.0")

    // On-device Android 11+ wireless debugging. Use the platform TLS provider.
    implementation("com.github.MuntashirAkon:libadb-android:3.1.1")
    implementation("org.bouncycastle:bcpkix-jdk15to18:1.81")

    // Shizuku
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:4.3")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.9.5")
    debugImplementation("androidx.compose.ui:ui-tooling:1.9.5")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.9.5")
}
