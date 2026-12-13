import com.android.build.api.dsl.LibraryBuildType

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.ksp)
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

// Debug builds talk to the Onyx testnet, where coins are free; release builds to
// mainnet. -PBIVR_NETWORK=testnet or mainnet picks one for either, and the
// BIVR_GNO_* values point the app anywhere else, such as a local chain.
val network: String = readLocalProperty("BIVR_NETWORK")
val rpcOverride: String = readLocalProperty("BIVR_GNO_RPC_URL")
val chainIdOverride: String = readLocalProperty("BIVR_GNO_CHAIN_ID")
val realmPath: String = readLocalProperty("BIVR_GNO_REALM")
    .ifEmpty { "gno.land/r/g1kkhdtmwq825czwwhw34f5ws3h69qhv42rfj2cx/bivr/v2" }
val webOverride: String = readLocalProperty("BIVR_GNO_WEB_URL")

fun LibraryBuildType.chain(byDefault: String) {
    val testnet = network.ifEmpty { byDefault } != "mainnet"
    val rpc = rpcOverride.ifEmpty {
        if (testnet) "https://rpc.onyx.testnets.gno.land:443" else "https://rpc.gno.land:443"
    }
    val id = chainIdOverride.ifEmpty { if (testnet) "onyx-1" else "gnoland-1" }
    val web = webOverride.ifEmpty { if (testnet) "https://onyx.testnets.gno.land" else "https://gno.land" }

    buildConfigField("boolean", "GNO_TESTNET", "$testnet")
    buildConfigField("String", "GNO_RPC_URL", "\"$rpc\"")
    buildConfigField("String", "GNO_CHAIN_ID", "\"$id\"")
    buildConfigField("String", "GNO_REALM", "\"$realmPath\"")
    buildConfigField("String", "GNO_WEB_URL", "\"$web\"")
}

android {
    namespace = "io.bivr.core.chain"
    compileSdk = 36

    defaultConfig {
        minSdk = 28
    }

    buildTypes {
        getByName("debug") { chain("testnet") }
        getByName("release") { chain("mainnet") }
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
    implementation(libs.coroutines.core)
    implementation(libs.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // secp256k1 signatures and RIPEMD-160 addresses.
    implementation(libs.bouncycastle)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.coroutines.test)
}
