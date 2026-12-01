plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.android)
}

/**
 * Health Connect (спека `docs/specs/watch-sync.md`, этап И1): клиент, разрешения, чтение тренировок с часов и токен
 * изменений. Сборка тренировки из записей и правило дублей — в `:domain` (чистый Kotlin, покрыт тестами).
 */
android {
    namespace = "com.competra.healthconnect"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        minSdk = 26

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        consumerProguardFiles("consumer-rules.pro")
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
    kotlin {
        jvmToolchain(17)
    }
}

dependencies {
    implementation(project(":domain"))

    // api: контракты разрешений и маршрута (ActivityResultContract) запускает экран в :feature:diary.
    api(libs.androidx.health.connect.client)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)

    implementation(libs.koin.core)
    implementation(libs.koin.android)

    testImplementation(libs.junit)
}
