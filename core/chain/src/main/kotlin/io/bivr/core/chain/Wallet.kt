package io.bivr.core.chain

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The learner's own account on the chain. */
interface Wallet {
    /** Null until [create] has run once. */
    val address: StateFlow<String?>

    /** The signing key, or null when there is no usable wallet. */
    fun key(): GnoKey?

    /** Returns the existing key, or makes and stores a new one. */
    fun create(): GnoKey
}

/**
 * Keeps the account key on this phone only, encrypted with an AES key that
 * never leaves the Android Keystore. It is a small wallet for stakes: there is
 * no recovery phrase, and clearing the app's data loses the account and what
 * it holds. Coins leave it by sending them to another account.
 */
@Singleton
class DeviceWallet @Inject constructor(
    @ApplicationContext context: Context,
) : Wallet {
    private val prefs = context.getSharedPreferences("bivr_wallet", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(prefs.getString(AddressKey, null))
    override val address: StateFlow<String?> = current.asStateFlow()

    private var cached: GnoKey? = null

    @Synchronized
    override fun key(): GnoKey? {
        cached?.let { return it }
        val iv = prefs.getString(IvKey, null) ?: return null
        val data = prefs.getString(DataKey, null) ?: return null
        return runCatching {
            val cipher = Cipher.getInstance(Transformation)
            cipher.init(Cipher.DECRYPT_MODE, sealingKey(), GCMParameterSpec(128, decode(iv)))
            GnoKey(cipher.doFinal(decode(data)))
        }.getOrNull()?.also { cached = it }
    }

    @Synchronized
    override fun create(): GnoKey {
        key()?.let { return it }
        val key = GnoKey.generate()
        val cipher = Cipher.getInstance(Transformation)
        cipher.init(Cipher.ENCRYPT_MODE, sealingKey())
        val sealed = cipher.doFinal(key.secretBytes())
        prefs.edit()
            .putString(IvKey, encode(cipher.iv))
            .putString(DataKey, encode(sealed))
            .putString(AddressKey, key.address)
            .commit()
        cached = key
        current.value = key.address
        return key
    }

    private fun sealingKey(): SecretKey {
        val store = KeyStore.getInstance(Provider).apply { load(null) }
        (store.getKey(Alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, Provider)
        generator.init(
            KeyGenParameterSpec.Builder(Alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)

    private fun decode(text: String) = Base64.decode(text, Base64.NO_WRAP)

    private companion object {
        const val Provider = "AndroidKeyStore"
        const val Alias = "bivr_wallet_v1"
        const val Transformation = "AES/GCM/NoPadding"
        const val IvKey = "iv"
        const val DataKey = "key"
        const val AddressKey = "address"
    }
}
