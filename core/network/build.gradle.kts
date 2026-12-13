plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.hilt)
}

private fun readLocalProperty(key: String): String =
    providers.gradleProperty(key)
        .orElse(
            providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
                .asText
                .map { content ->
                    content.lineSequence()
                        .firstOrNull { it.startsWith("$key=") }
                        ?.substringAfter('=')
                        ?.trim()
                        .orEmpty()
                },
        )
        .getOrElse("")

val supabaseUrl: String = readLocalProperty("BIVR_SUPABASE_URL")
val supabaseAnonKey: String = readLocalProperty("BIVR_SUPABASE_ANON_KEY")

android {
    namespace = "io.bivr.core.network"
    compileSdk = 36

    defaultConfig {
        minSdk = 28

        buildConfigField("String", "SUPABASE_URL", "\"$supabaseUrl\"")
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"$supabaseAnonKey\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    api(project(":core:model"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.core)

    // Supabase — Postgrest for the card catalogue, Ktor OkHttp engine for HTTP.
    api(libs.supabase.postgrest)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
}
