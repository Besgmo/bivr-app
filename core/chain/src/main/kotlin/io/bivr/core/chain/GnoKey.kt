package io.bivr.core.chain

import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import org.bouncycastle.crypto.digests.RIPEMD160Digest
import org.bouncycastle.crypto.digests.SHA256Digest
import org.bouncycastle.crypto.ec.CustomNamedCurves
import org.bouncycastle.crypto.params.ECDomainParameters
import org.bouncycastle.crypto.params.ECPrivateKeyParameters
import org.bouncycastle.crypto.signers.ECDSASigner
import org.bouncycastle.crypto.signers.HMacDSAKCalculator
import org.bouncycastle.math.ec.FixedPointCombMultiplier

/**
 * A secp256k1 account key, the kind Gno accounts use.
 *
 * The address is `g1…`, the bech32 form of RIPEMD-160(SHA-256(public key)).
 * Signatures are deterministic (RFC 6979) and in low-S form, which the chain
 * requires.
 */
class GnoKey(private val secret: ByteArray) {

    private val d = BigInteger(1, secret)

    init {
        require(secret.size == 32 && d.signum() > 0 && d < domain.n) { "not a secp256k1 private key" }
    }

    /** 33 bytes, compressed. */
    val publicKey: ByteArray =
        FixedPointCombMultiplier().multiply(domain.g, d).normalize().getEncoded(true)

    val address: String = Bech32.encode("g", ripemd160(sha256(publicKey)))

    /** The bytes to keep, encrypted, if the account should survive a restart. */
    fun secretBytes(): ByteArray = secret.copyOf()

    /** 64 bytes: R then S, over SHA-256 of [message]. */
    fun sign(message: ByteArray): ByteArray {
        val signer = ECDSASigner(HMacDSAKCalculator(SHA256Digest()))
        signer.init(true, ECPrivateKeyParameters(d, domain))
        val (r, s) = signer.generateSignature(sha256(message))
        val lowS = if (s > domain.n.shiftRight(1)) domain.n - s else s
        return fixed32(r) + fixed32(lowS)
    }

    companion object {
        private val domain: ECDomainParameters =
            CustomNamedCurves.getByName("secp256k1").let { ECDomainParameters(it.curve, it.g, it.n, it.h) }

        fun generate(random: SecureRandom = SecureRandom()): GnoKey {
            while (true) {
                val bytes = ByteArray(32).also(random::nextBytes)
                val d = BigInteger(1, bytes)
                if (d.signum() > 0 && d < domain.n) return GnoKey(bytes)
            }
        }

        private fun sha256(data: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(data)

        private fun ripemd160(data: ByteArray): ByteArray {
            val digest = RIPEMD160Digest()
            digest.update(data, 0, data.size)
            return ByteArray(digest.digestSize).also { digest.doFinal(it, 0) }
        }

        private fun fixed32(value: BigInteger): ByteArray {
            val bytes = value.toByteArray().dropWhile { it == 0.toByte() }.toByteArray()
            return ByteArray(32 - bytes.size) + bytes
        }
    }
}
