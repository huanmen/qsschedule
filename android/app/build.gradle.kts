import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localSettings = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val amapLocationKey = providers.environmentVariable("AMAP_LOCATION_KEY")
    .orElse(providers.gradleProperty("amapLocationKey"))
    .orElse(localSettings.getProperty("amapLocationKey", "")).get().trim()
require(amapLocationKey.isEmpty() || amapLocationKey.matches(Regex("[a-fA-F0-9]{32}"))) {
    "amapLocationKey must be a 32-character Android SDK key"
}

android {
    namespace = "io.github.huanmen.timetable"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
        targetSdk = 34
        versionCode = 22
        versionName = "1.5.6"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["amapLocationKey"] = amapLocationKey
    }

    // 每所学校一个版本：src/main 是通用部分，学校、插件、服务器和图标在 src/<版本名>。
    flavorDimensions += "school"
    productFlavors {
        create("demo") {
            applicationId = "io.github.huanmen.timetable"
            manifestPlaceholders["appLabel"] = "课程表示例"
        }
    }

    buildTypes {
        // 真机验收用 -PqaSuffix=.qa 换一个包名，和手机上正在用的版本并存，不碰它的数据。
        providers.gradleProperty("qaSuffix").orNull?.let { suffix ->
            configureEach {
                applicationIdSuffix = suffix
                manifestPlaceholders["appLabel"] = "课表测试版"
            }
        }
        release {
            // Local QA release must be installable; production signing stays outside the repository.
            signingConfig = signingConfigs.getByName("debug")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    sourceSets.getByName("demo").assets.srcDir(layout.buildDirectory.dir("generated/calendarAssets"))

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    testOptions {
        unitTests {
            // Robolectric screen renders; plain JVM tests are unaffected.
            isIncludeAndroidResources = true
            all { test ->
                test.systemProperty("robolectric.dependency.repo.url", "https://maven.aliyun.com/repository/public")
                test.systemProperty("robolectric.dependency.repo.id", "aliyun")
            }
        }
    }

    androidResources {
        // Applied during asset merging, including assets from library modules.
        // Keep source files for desktop authoring; the app loads mobile.html.
        ignoreAssetsPatterns += listOf("map-runtime.js", "map-editor.js", "index.html", "app.html", "app.js", "app.css", "map.css", "*.md", "*.markdown")
    }

}

val prepareCalendarAssets by tasks.registering(Sync::class) {
    from(rootProject.file("../web/calendar")) {
        include("*.js", "*.css", "index.html")
        rename("index.html", "mobile.html")
    }
    into(layout.buildDirectory.dir("generated/calendarAssets/academic-hub"))
}
tasks.named("preBuild").configure { dependsOn(prepareCalendarAssets) }

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    implementation(project(":feature:timetable"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:study"))
    implementation(project(":core:campus"))
    implementation(project(":core:campus-ui"))
    implementation(project(":core:school"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.androidx.compose.ui.tooling.preview)

    testImplementation(testFixtures(project(":core:domain")))
    testImplementation(libs.junit)
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation("com.amap.api:location:11.2.000")
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
