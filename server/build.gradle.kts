import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
        allWarningsAsErrors = true
    }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

application {
    mainClass = "ovejasyladrillos.server.MainKt"
}

dependencies {
    implementation(project(":core"))
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.ktor.server.body.limit)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.json)
    implementation(libs.google.cloud.firestore)
    runtimeOnly(libs.logback)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.junit.jupiter)
    testImplementation(kotlin("test-junit5"))
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Las de Firestore solo corren con el emulador prendido: firebase emulators:exec --only firestore,database "./gradlew :server:test"
    inputs.property("emulador", providers.environmentVariable("FIRESTORE_EMULATOR_HOST").orElse(""))
    inputs.property("emulador de presencia", providers.environmentVariable("FIREBASE_DATABASE_EMULATOR_HOST").orElse(""))
}
