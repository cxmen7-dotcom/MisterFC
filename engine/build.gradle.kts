import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Motor del juego: Kotlin puro (sin dependencias de Android), por eso se puede probar en cualquier JVM.
plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}
