plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.firebase.crashlytics) apply false
}

// Con -Pemuladores=true sale una app aparte, que se instala al lado de la publicada y usa el servidor y las cuentas
// de la computadora (docs/arquitectura.md).
val usesEmulators = providers.gradleProperty("emuladores").orNull == "true"
// Con -Pprueba=true sale esa misma app aparte, pero con el servidor y las cuentas de internet.
val isTrial = usesEmulators || providers.gradleProperty("prueba").orNull == "true"

// google-services.json no está en el repositorio. Sin él la app compila igual, pero no informa los cierres.
if (!usesEmulators && file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
    apply(plugin = "com.google.firebase.crashlytics")
}

android {
    namespace = "ovejasyladrillos.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.ovejasyladrillos"
        minSdk = 28
        targetSdk = 37
        versionCode = 5
        versionName = "0.3.0"
        // x86_64 es solo para el emulador.
        // Dónde está latest.json. Vacía, la app no busca versiones nuevas.
        val latestUrl = providers.gradleProperty("latestUrl").getOrElse("")
        buildConfigField("String", "LATEST_URL", "\"$latestUrl\"")
        manifestPlaceholders["nombre"] = "@string/app_name"
        buildConfigField("boolean", "EMULATORS", "false")
        buildConfigField("String", "SERVER_URL", "\"https://servidor-4ikjcxovwa-uc.a.run.app\"")
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
    }

    // La clave no está en el repositorio: la pasa el flujo de publicación. Sin ella, el APK sale sin firmar.
    val keystore = providers.environmentVariable("KEYSTORE_FILE").orNull
    if (keystore != null) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("KEY_ALIAS").get()
            keyPassword = providers.environmentVariable("KEY_PASSWORD").get()
        }
        buildTypes.getByName("release").signingConfig = signingConfigs.getByName("release")
    }

    if (isTrial) {
        buildTypes.getByName("debug") {
            applicationIdSuffix = ".prueba"
            manifestPlaceholders["nombre"] = "Ovejas prueba"
        }
    }
    if (usesEmulators) {
        buildTypes.getByName("debug") {
            buildConfigField("boolean", "EMULATORS", "true")
            buildConfigField("String", "SERVER_URL", "\"http://localhost:8080\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        // El registro de Android no existe en la computadora.
        unitTests.isReturnDefaultValues = true
        unitTests.all { it.useJUnitPlatform() }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.sceneview)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.database)
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.googleid)

    testImplementation(libs.junit.jupiter)
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly(libs.junit.platform.launcher)
}
