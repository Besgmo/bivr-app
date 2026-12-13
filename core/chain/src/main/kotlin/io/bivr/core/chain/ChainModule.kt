package io.bivr.core.chain

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Where the app reads and sends, and the links it shows. */
object ChainConfig {
    val realmPath: String = BuildConfig.GNO_REALM

    /** True when the coins are free test coins and have no value. */
    const val isTestnet: Boolean = BuildConfig.GNO_TESTNET

    private val web = BuildConfig.GNO_WEB_URL.trimEnd('/')

    /** The realm's page on gnoweb, or one learner's page on it. */
    fun realmUrl(address: String? = null): String {
        val page = web + "/" + realmPath.removePrefix("gno.land/")
        return if (address == null) page else "$page:u/$address"
    }

    const val FaucetUrl = "https://faucet.gno.land"

    const val UgnotPerGnot = 1_000_000L
}

@Module
@InstallIn(SingletonComponent::class)
internal abstract class WalletModule {
    @Binds
    abstract fun wallet(impl: DeviceWallet): Wallet
}

@Module
@InstallIn(SingletonComponent::class)
internal object ChainModule {
    @Provides
    @Singleton
    fun client(): GnoClient = GnoClient(BuildConfig.GNO_RPC_URL, BuildConfig.GNO_CHAIN_ID)

    @Provides
    @Singleton
    fun realm(client: GnoClient): BivrRealm = BivrRealm(client, ChainConfig.realmPath)
}
