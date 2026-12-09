// Top-level build file — plugin versions declared here, applied per-module.
plugins {
    id("com.android.application") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // kapt — Room's annotation processor. Matched to the Kotlin version above.
    id("org.jetbrains.kotlin.kapt") version "1.9.24" apply false
}
