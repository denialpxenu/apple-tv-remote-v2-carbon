package com.onyxmoon.appletvremote.v2.protocol

import org.bouncycastle.crypto.digests.SHA512Digest
import org.bouncycastle.crypto.generators.HKDFBytesGenerator
import org.bouncycastle.crypto.modes.ChaCha20Poly1305
import org.bouncycastle.crypto.params.AEADParameters
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.params.HKDFParameters
import org.bouncycastle.crypto.params.KeyParameter
import org.bouncycastle.crypto.params.X25519PrivateKeyParameters
import org.bouncycastle.crypto.params.X25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID

class HapAuthenticationException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class HapCredentials(
    val atvLtpk: ByteArray,
    val clientLtsk: ByteArray,
    val atvId: ByteArray,
    val clientId: ByteArray,
) {
    override fun equals(other: Any?): Boolean = other is HapCredentials &&
        atvLtpk.contentEquals(other.atvLtpk) &&
        clientLtsk.contentEquals(other.clientLtsk) &&
        atvId.contentEquals(other.atvId) &&
        clientId.contentEquals(other.clientId)

    override fun hashCode(): Int =
        31 * (31 * (31 * atvLtpk.contentHashCode() + clientLtsk.contentHashCode()) + atvId.contentHashCode()) + clientId.contentHashCode()
}

data class TransportKeys(
    val clientToServerKey: ByteArray,
    val serverToClientKey: ByteArray,
)

internal object HapCryptoPrimitives {
    private val rng = SecureRandom()

    val PRIME_3072: BigInteger = BigInteger(
        "FFFFFFFFFFFFFFFFC90FDAA22168C234C4C6628B80DC1CD129024E08" +
            "8A67CC74020BBEA63B139B22514A08798E3404DDEF9519B3CD3A431B" +
            "302B0A6DF25F14374FE1356D6D51C245E485B576625E7EC6F44C42E9" +
            "A637ED6B0BFF5CB6F406B7EDEE386BFB5A899FA5AE9F24117C4B1FE6" +
            "49286651ECE45B3DC2007CB8A163BF0598DA48361C55D39A69163FA8" +
            "FD24CF5F83655D23DCA3AD961C62F356208552BB9ED529077096966D" +
            "670C354E4ABC9804F1746C08CA18217C32905E462E36CE3BE39E772C" +
            "180E86039B2783A2EC07A28FB5C55DF06F4C52C9DE2BCBF695581718" +
            "3995497CEA956AE515D2261898FA051015728E5A8AAAC42DAD33170D" +
            "04507A33A85521ABDF1CBA64ECFB850458DBEF0A8AEA71575D060C7D" +
            "B3970F85A6E1E4C7ABF5AE8CDB0933D71E8C94E04A25619DCEE3D226" +
            "1AD2EE6BF12FFA06D98A0864D87602733EC86A64521F2B18177B200C" +
            "BBE117577A615D6C770988C0BAD946E208E24FA074E5AB3143DB5BFC" +
            "E0FD108E4B82D120A93AD2CAFFFFFFFFFFFFFFFF",
        16,
    )
    val GEN_3072: BigInteger = BigInteger.valueOf(5)
    private const val PRIME_BYTE_LEN = 384

    fun randomBytes(size: Int): ByteArray = ByteArray(size).also { rng.nextBytes(it) }

    fun sha512(vararg parts: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-512")
        for (p in parts) md.update(p)
        return md.digest()
    }

    fun minimalUnsignedBytes(v: BigInteger): ByteArray {
        if (v == BigInteger.ZERO) return byteArrayOf(0)
        val raw = v.toByteArray()
        return if (raw.size > 1 && raw[0] == 0.toByte()) raw.copyOfRange(1, raw.size) else raw
    }

    fun padToPrime(v: BigInteger): ByteArray {
        val raw = minimalUnsignedBytes(v)
        if (raw.size >= PRIME_BYTE_LEN) return raw
        val out = ByteArray(PRIME_BYTE_LEN)
        System.arraycopy(raw, 0, out, PRIME_BYTE_LEN - raw.size, raw.size)
        return out
    }

    fun srpMultiplierK(): BigInteger =
        BigInteger(1, sha512(minimalUnsignedBytes(PRIME_3072), padToPrime(GEN_3072)))

    fun srpHashNGXor(): ByteArray {
        val hn = sha512(minimalUnsignedBytes(PRIME_3072))
        val hg = sha512(minimalUnsignedBytes(GEN_3072))
        val xored = ByteArray(hn.size) { i -> (hn[i].toInt() xor hg[i].toInt()).toByte() }
        return minimalUnsignedBytes(BigInteger(1, xored))
    }

    fun hkdfSha512(salt: String, info: String, ikm: ByteArray, length: Int = 32): ByteArray {
        val hkdf = HKDFBytesGenerator(SHA512Digest())
        hkdf.init(HKDFParameters(ikm, salt.encodeToByteArray(), info.encodeToByteArray()))
        return ByteArray(length).also { hkdf.generateBytes(it, 0, length) }
    }

    fun ed25519Generate(): Pair<ByteArray, ByteArray> {
        val priv = Ed25519PrivateKeyParameters(rng)
        return priv.encoded to priv.generatePublicKey().encoded
    }

    fun ed25519Sign(privateKey32: ByteArray, data: ByteArray): ByteArray {
        val signer = Ed25519Signer()
        signer.init(true, Ed25519PrivateKeyParameters(privateKey32, 0))
        signer.update(data, 0, data.size)
        return signer.generateSignature()
    }

    fun ed25519Verify(publicKey32: ByteArray, data: ByteArray, signature: ByteArray): Boolean {
        val verifier = Ed25519Signer()
        verifier.init(false, Ed25519PublicKeyParameters(publicKey32, 0))
        verifier.update(data, 0, data.size)
        return verifier.verifySignature(signature)
    }

    fun x25519Generate(): Pair<X25519PrivateKeyParameters, ByteArray> {
        val priv = X25519PrivateKeyParameters(rng)
        return priv to priv.generatePublicKey().encoded
    }

    fun x25519Agree(priv: X25519PrivateKeyParameters, peerPub32: ByteArray): ByteArray {
        val out = ByteArray(32)
        priv.generateSecret(X25519PublicKeyParameters(peerPub32, 0), out, 0)
        return out
    }

    fun padHapNonce8(nonce8: ByteArray): ByteArray {
        val out = ByteArray(12)
        System.arraycopy(nonce8, 0, out, 12 - nonce8.size, nonce8.size)
        return out
    }

    fun chachaEncrypt(key32: ByteArray, nonce12: ByteArray, plaintext: ByteArray, aad: ByteArray? = null): ByteArray {
        val cipher = ChaCha20Poly1305()
        cipher.init(true, AEADParameters(KeyParameter(key32), 128, nonce12, aad))
        val out = ByteArray(cipher.getOutputSize(plaintext.size))
        var len = cipher.processBytes(plaintext, 0, plaintext.size, out, 0)
        len += cipher.doFinal(out, len)
        return if (len == out.size) out else out.copyOf(len)
    }

    fun chachaDecrypt(key32: ByteArray, nonce12: ByteArray, ciphertext: ByteArray, aad: ByteArray? = null): ByteArray {
        val cipher = ChaCha20Poly1305()
        cipher.init(false, AEADParameters(KeyParameter(key32), 128, nonce12, aad))
        val out = ByteArray(cipher.getOutputSize(ciphertext.size))
        var len = cipher.processBytes(ciphertext, 0, ciphertext.size, out, 0)
        len += cipher.doFinal(out, len)
        return if (len == out.size) out else out.copyOf(len)
    }

    fun counterNonce12(counter: Long): ByteArray = ByteArray(12).also { out ->
        for (i in 0 until 8) out[i] = ((counter ushr (8 * i)) and 0xFFL).toByte()
    }
}

class HapClientAuth(
    val clientId: ByteArray = UUID.randomUUID().toString().encodeToByteArray(),
) {
    private val clientLtsk: ByteArray
    private val clientLtpk: ByteArray
    private var srpAPub: BigInteger = BigInteger.ZERO
    private var srpK: ByteArray = ByteArray(0)
    private var srpM1: ByteArray = ByteArray(0)
    private var pairSetupEncryptKey: ByteArray = ByteArray(0)

    init {
        val (priv, pub) = HapCryptoPrimitives.ed25519Generate()
        clientLtsk = priv
        clientLtpk = pub
    }

    fun createPairSetupM1(): ByteArray = Tlv8Codec.write(
        linkedMapOf(TlvTag.Method to byteArrayOf(0x00), TlvTag.SeqNo to byteArrayOf(0x01))
    )

    fun handlePairSetupM2AndCreateM3(m2Tlv: ByteArray, pin: String): ByteArray {
        val tlv = Tlv8Codec.read(m2Tlv)
        Tlv8Codec.errorCode(tlv)?.let { throw HapAuthenticationException("Pair-Setup M2 error: $it") }
        val salt = tlv[TlvTag.Salt] ?: throw HapAuthenticationException("Missing salt in M2")
        val serverPubBytes = tlv[TlvTag.PublicKey] ?: throw HapAuthenticationException("Missing server public key in M2")

        val n = HapCryptoPrimitives.PRIME_3072
        val g = HapCryptoPrimitives.GEN_3072
        val bPub = BigInteger(1, serverPubBytes)
        if (bPub.mod(n) == BigInteger.ZERO) throw HapAuthenticationException("Invalid server public key B=0 mod N")

        val srpA = BigInteger(1, HapCryptoPrimitives.randomBytes(32))
        srpAPub = g.modPow(srpA, n)
        val k = HapCryptoPrimitives.srpMultiplierK()
        val u = BigInteger(1, HapCryptoPrimitives.sha512(HapCryptoPrimitives.padToPrime(srpAPub), HapCryptoPrimitives.padToPrime(bPub)))
        if (u == BigInteger.ZERO) throw HapAuthenticationException("Invalid SRP scrambling u=0")

        val inner = HapCryptoPrimitives.sha512("Pair-Setup:$pin".encodeToByteArray())
        val x = BigInteger(1, HapCryptoPrimitives.sha512(salt, inner))
        val base = bPub.subtract(k.multiply(g.modPow(x, n)).mod(n)).mod(n)
        val premasterS = base.modPow(srpA.add(u.multiply(x)), n)
        srpK = HapCryptoPrimitives.sha512(HapCryptoPrimitives.minimalUnsignedBytes(premasterS))

        val aBytes = HapCryptoPrimitives.minimalUnsignedBytes(srpAPub)
        val bBytes = HapCryptoPrimitives.minimalUnsignedBytes(bPub)
        srpM1 = HapCryptoPrimitives.sha512(
            HapCryptoPrimitives.srpHashNGXor(),
            HapCryptoPrimitives.sha512("Pair-Setup".encodeToByteArray()),
            salt,
            aBytes,
            bBytes,
            srpK,
        )

        return Tlv8Codec.write(
            linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x03), TlvTag.PublicKey to aBytes, TlvTag.Proof to srpM1)
        )
    }

    fun handlePairSetupM4AndCreateM5(m4Tlv: ByteArray, displayName: String? = null): ByteArray {
        val tlv = Tlv8Codec.read(m4Tlv)
        Tlv8Codec.errorCode(tlv)?.let { throw HapAuthenticationException("Pair-Setup M4 error: $it") }
        val serverProof = tlv[TlvTag.Proof] ?: throw HapAuthenticationException("Missing server proof in M4")
        val expectedM2 = HapCryptoPrimitives.sha512(HapCryptoPrimitives.minimalUnsignedBytes(srpAPub), srpM1, srpK)
        if (!expectedM2.contentEquals(serverProof)) {
            throw HapAuthenticationException("Server proof mismatch (incorrect PIN)")
        }

        val iosDeviceX = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Controller-Sign-Salt", "Pair-Setup-Controller-Sign-Info", srpK)
        pairSetupEncryptKey = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Encrypt-Salt", "Pair-Setup-Encrypt-Info", srpK)
        val sig = HapCryptoPrimitives.ed25519Sign(clientLtsk, iosDeviceX + clientId + clientLtpk)

        val subTlv = linkedMapOf(
            TlvTag.Identifier to clientId,
            TlvTag.PublicKey to clientLtpk,
            TlvTag.Signature to sig,
        )
        if (!displayName.isNullOrBlank()) {
            subTlv[TlvTag.Name] = OpackCodec.pack(mapOf("name" to displayName))
        }
        val enc = HapCryptoPrimitives.chachaEncrypt(
            pairSetupEncryptKey,
            HapCryptoPrimitives.padHapNonce8("PS-Msg05".encodeToByteArray()),
            Tlv8Codec.write(subTlv),
        )
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x05), TlvTag.EncryptedData to enc))
    }

    fun handlePairSetupM6(m6Tlv: ByteArray): HapCredentials {
        val tlv = Tlv8Codec.read(m6Tlv)
        Tlv8Codec.errorCode(tlv)?.let { throw HapAuthenticationException("Pair-Setup M6 error: $it") }
        val encrypted = tlv[TlvTag.EncryptedData] ?: throw HapAuthenticationException("Missing EncryptedData in M6")
        val decrypted = try {
            HapCryptoPrimitives.chachaDecrypt(
                pairSetupEncryptKey,
                HapCryptoPrimitives.padHapNonce8("PS-Msg06".encodeToByteArray()),
                encrypted,
            )
        } catch (ex: Exception) {
            throw HapAuthenticationException("Failed to decrypt Pair-Setup M6", ex)
        }
        val inner = Tlv8Codec.read(decrypted)
        val atvId = inner[TlvTag.Identifier] ?: throw HapAuthenticationException("Missing device ID in M6")
        val atvLtpk = inner[TlvTag.PublicKey] ?: throw HapAuthenticationException("Missing device public key in M6")
        val atvSig = inner[TlvTag.Signature] ?: throw HapAuthenticationException("Missing device signature in M6")

        val accessoryX = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Accessory-Sign-Salt", "Pair-Setup-Accessory-Sign-Info", srpK)
        if (!HapCryptoPrimitives.ed25519Verify(atvLtpk, accessoryX + atvId + atvLtpk, atvSig)) {
            throw HapAuthenticationException("Invalid device signature in M6")
        }
        return HapCredentials(atvLtpk, clientLtsk, atvId, clientId)
    }
}

class HapPairVerifyClient(private val credentials: HapCredentials) {
    private val ephPriv: X25519PrivateKeyParameters
    private val ephPub: ByteArray
    private var sharedSecret: ByteArray = ByteArray(0)

    init {
        val (priv, pub) = HapCryptoPrimitives.x25519Generate()
        ephPriv = priv
        ephPub = pub
    }

    fun createM1(): ByteArray = Tlv8Codec.write(
        linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x01), TlvTag.PublicKey to ephPub)
    )

    fun handleM2AndCreateM3(m2Tlv: ByteArray): ByteArray {
        val tlv = Tlv8Codec.read(m2Tlv)
        Tlv8Codec.errorCode(tlv)?.let { throw HapAuthenticationException("Pair-Verify M2 error: $it") }
        val serverPub = tlv[TlvTag.PublicKey] ?: throw HapAuthenticationException("Missing server key in PV M2")
        val encrypted = tlv[TlvTag.EncryptedData] ?: throw HapAuthenticationException("Missing EncryptedData in PV M2")

        sharedSecret = HapCryptoPrimitives.x25519Agree(ephPriv, serverPub)
        val sessionKey = HapCryptoPrimitives.hkdfSha512("Pair-Verify-Encrypt-Salt", "Pair-Verify-Encrypt-Info", sharedSecret)
        val decrypted = try {
            HapCryptoPrimitives.chachaDecrypt(sessionKey, HapCryptoPrimitives.padHapNonce8("PV-Msg02".encodeToByteArray()), encrypted)
        } catch (ex: Exception) {
            throw HapAuthenticationException("Failed to decrypt PV M2", ex)
        }
        val inner = Tlv8Codec.read(decrypted)
        val identifier = inner[TlvTag.Identifier] ?: throw HapAuthenticationException("Missing Identifier in PV M2")
        val signature = inner[TlvTag.Signature] ?: throw HapAuthenticationException("Missing Signature in PV M2")
        if (!identifier.contentEquals(credentials.atvId)) throw HapAuthenticationException("Mismatched device ID in PV M2")
        if (!HapCryptoPrimitives.ed25519Verify(credentials.atvLtpk, serverPub + identifier + ephPub, signature)) {
            throw HapAuthenticationException("Invalid device signature in PV M2")
        }

        val clientSig = HapCryptoPrimitives.ed25519Sign(credentials.clientLtsk, ephPub + credentials.clientId + serverPub)
        val m3Plain = Tlv8Codec.write(linkedMapOf(TlvTag.Identifier to credentials.clientId, TlvTag.Signature to clientSig))
        val m3Enc = HapCryptoPrimitives.chachaEncrypt(sessionKey, HapCryptoPrimitives.padHapNonce8("PV-Msg03".encodeToByteArray()), m3Plain)
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x03), TlvTag.EncryptedData to m3Enc))
    }

    fun finishM4(m4Tlv: ByteArray): TransportKeys {
        val tlv = Tlv8Codec.read(m4Tlv)
        Tlv8Codec.errorCode(tlv)?.let { throw HapAuthenticationException("Pair-Verify M4 error: $it") }
        return TransportKeys(
            clientToServerKey = HapCryptoPrimitives.hkdfSha512("", "ClientEncrypt-main", sharedSecret),
            serverToClientKey = HapCryptoPrimitives.hkdfSha512("", "ServerEncrypt-main", sharedSecret),
        )
    }
}

class HapServerAuth(
    private val expectedPin: String,
    private val atvId: ByteArray,
) {
    private val serverLtsk: ByteArray
    private val serverLtpk: ByteArray
    private val pairedClients = mutableMapOf<String, ByteArray>()

    private var salt: ByteArray = ByteArray(0)
    private var srpB: BigInteger = BigInteger.ZERO
    private var srpBPub: BigInteger = BigInteger.ZERO
    private var srpV: BigInteger = BigInteger.ZERO
    private var srpK: ByteArray = ByteArray(0)

    private var pvServerEphPub: ByteArray = ByteArray(0)
    private var pvClientEphPub: ByteArray = ByteArray(0)
    private var pvShared: ByteArray = ByteArray(0)
    private var pvSessionKey: ByteArray = ByteArray(0)

    init {
        val (priv, pub) = HapCryptoPrimitives.ed25519Generate()
        serverLtsk = priv
        serverLtpk = pub
    }

    fun handlePairSetupM1(m1Tlv: ByteArray): ByteArray {
        Tlv8Codec.read(m1Tlv)
        val n = HapCryptoPrimitives.PRIME_3072
        val g = HapCryptoPrimitives.GEN_3072
        salt = HapCryptoPrimitives.randomBytes(16)
        val x = BigInteger(1, HapCryptoPrimitives.sha512(salt, HapCryptoPrimitives.sha512("Pair-Setup:$expectedPin".encodeToByteArray())))
        srpV = g.modPow(x, n)
        srpB = BigInteger(1, HapCryptoPrimitives.randomBytes(32))
        srpBPub = HapCryptoPrimitives.srpMultiplierK().multiply(srpV).add(g.modPow(srpB, n)).mod(n)
        return Tlv8Codec.write(
            linkedMapOf(
                TlvTag.SeqNo to byteArrayOf(0x02),
                TlvTag.Salt to salt,
                TlvTag.PublicKey to HapCryptoPrimitives.minimalUnsignedBytes(srpBPub),
            )
        )
    }

    fun handlePairSetupM3(m3Tlv: ByteArray): ByteArray {
        val tlv = Tlv8Codec.read(m3Tlv)
        val aBytes = tlv[TlvTag.PublicKey] ?: return authErrorTlv(0x04)
        val clientProof = tlv[TlvTag.Proof] ?: return authErrorTlv(0x04)
        val n = HapCryptoPrimitives.PRIME_3072
        val aPub = BigInteger(1, aBytes)
        if (aPub.mod(n) == BigInteger.ZERO) return authErrorTlv(0x04)

        val u = BigInteger(1, HapCryptoPrimitives.sha512(HapCryptoPrimitives.padToPrime(aPub), HapCryptoPrimitives.padToPrime(srpBPub)))
        val s = aPub.multiply(srpV.modPow(u, n)).mod(n).modPow(srpB, n)
        srpK = HapCryptoPrimitives.sha512(HapCryptoPrimitives.minimalUnsignedBytes(s))

        val expectedM1 = HapCryptoPrimitives.sha512(
            HapCryptoPrimitives.srpHashNGXor(),
            HapCryptoPrimitives.sha512("Pair-Setup".encodeToByteArray()),
            salt,
            HapCryptoPrimitives.minimalUnsignedBytes(aPub),
            HapCryptoPrimitives.minimalUnsignedBytes(srpBPub),
            srpK,
        )
        if (!expectedM1.contentEquals(clientProof)) return authErrorTlv(0x04)

        val m2 = HapCryptoPrimitives.sha512(HapCryptoPrimitives.minimalUnsignedBytes(aPub), clientProof, srpK)
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x04), TlvTag.Proof to m2))
    }

    fun handlePairSetupM5(m5Tlv: ByteArray): ByteArray {
        val tlv = Tlv8Codec.read(m5Tlv)
        val enc = tlv[TlvTag.EncryptedData] ?: return authErrorTlv(0x06)
        val psKey = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Encrypt-Salt", "Pair-Setup-Encrypt-Info", srpK)
        val plain = try {
            HapCryptoPrimitives.chachaDecrypt(psKey, HapCryptoPrimitives.padHapNonce8("PS-Msg05".encodeToByteArray()), enc)
        } catch (_: Exception) {
            return authErrorTlv(0x06)
        }
        val inner = Tlv8Codec.read(plain)
        val clientId = inner[TlvTag.Identifier] ?: return authErrorTlv(0x06)
        val clientPub = inner[TlvTag.PublicKey] ?: return authErrorTlv(0x06)
        val clientSig = inner[TlvTag.Signature] ?: return authErrorTlv(0x06)

        val iosDeviceX = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Controller-Sign-Salt", "Pair-Setup-Controller-Sign-Info", srpK)
        if (!HapCryptoPrimitives.ed25519Verify(clientPub, iosDeviceX + clientId + clientPub, clientSig)) return authErrorTlv(0x06)
        pairedClients[clientId.decodeToString()] = clientPub

        val accessoryX = HapCryptoPrimitives.hkdfSha512("Pair-Setup-Accessory-Sign-Salt", "Pair-Setup-Accessory-Sign-Info", srpK)
        val atvSig = HapCryptoPrimitives.ed25519Sign(serverLtsk, accessoryX + atvId + serverLtpk)
        val m6Inner = Tlv8Codec.write(linkedMapOf(TlvTag.Identifier to atvId, TlvTag.PublicKey to serverLtpk, TlvTag.Signature to atvSig))
        val m6Enc = HapCryptoPrimitives.chachaEncrypt(psKey, HapCryptoPrimitives.padHapNonce8("PS-Msg06".encodeToByteArray()), m6Inner)
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x06), TlvTag.EncryptedData to m6Enc))
    }

    fun handlePairVerifyM1(m1Tlv: ByteArray): ByteArray {
        val tlv = Tlv8Codec.read(m1Tlv)
        pvClientEphPub = tlv[TlvTag.PublicKey] ?: return authErrorTlv(0x02)
        val (serverPriv, serverPub) = HapCryptoPrimitives.x25519Generate()
        pvServerEphPub = serverPub
        pvShared = HapCryptoPrimitives.x25519Agree(serverPriv, pvClientEphPub)
        pvSessionKey = HapCryptoPrimitives.hkdfSha512("Pair-Verify-Encrypt-Salt", "Pair-Verify-Encrypt-Info", pvShared)

        val sig = HapCryptoPrimitives.ed25519Sign(serverLtsk, pvServerEphPub + atvId + pvClientEphPub)
        val inner = Tlv8Codec.write(linkedMapOf(TlvTag.Identifier to atvId, TlvTag.Signature to sig))
        val enc = HapCryptoPrimitives.chachaEncrypt(pvSessionKey, HapCryptoPrimitives.padHapNonce8("PV-Msg02".encodeToByteArray()), inner)
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x02), TlvTag.PublicKey to pvServerEphPub, TlvTag.EncryptedData to enc))
    }

    fun handlePairVerifyM3(m3Tlv: ByteArray): ByteArray {
        val tlv = Tlv8Codec.read(m3Tlv)
        val enc = tlv[TlvTag.EncryptedData] ?: return authErrorTlv(0x04)
        val plain = try {
            HapCryptoPrimitives.chachaDecrypt(pvSessionKey, HapCryptoPrimitives.padHapNonce8("PV-Msg03".encodeToByteArray()), enc)
        } catch (_: Exception) {
            return authErrorTlv(0x04)
        }
        val inner = Tlv8Codec.read(plain)
        val clientId = inner[TlvTag.Identifier] ?: return authErrorTlv(0x04)
        val clientSig = inner[TlvTag.Signature] ?: return authErrorTlv(0x04)
        val clientPub = pairedClients[clientId.decodeToString()] ?: return authErrorTlv(0x04)
        if (!HapCryptoPrimitives.ed25519Verify(clientPub, pvClientEphPub + clientId + pvServerEphPub, clientSig)) return authErrorTlv(0x04)
        return Tlv8Codec.write(linkedMapOf(TlvTag.SeqNo to byteArrayOf(0x04)))
    }

    fun deriveTransportKeys(): TransportKeys = TransportKeys(
        clientToServerKey = HapCryptoPrimitives.hkdfSha512("", "ClientEncrypt-main", pvShared),
        serverToClientKey = HapCryptoPrimitives.hkdfSha512("", "ServerEncrypt-main", pvShared),
    )

    private fun authErrorTlv(seqNo: Int): ByteArray = Tlv8Codec.write(
        linkedMapOf(TlvTag.SeqNo to byteArrayOf(seqNo.toByte()), TlvTag.Error to byteArrayOf(TlvErrorCode.Authentication.code.toByte()))
    )
}

enum class CompanionFrameType(val code: Int) {
    Unknown(0x00),
    NoOp(0x01),
    PS_Start(0x03),
    PS_Next(0x04),
    PV_Start(0x05),
    PV_Next(0x06),
    U_OPACK(0x07),
    E_OPACK(0x08),
    P_OPACK(0x09),
    PA_Req(0x0A),
    PA_Rsp(0x0B),
    SessionStartRequest(0x10),
    SessionStartResponse(0x11),
    SessionData(0x12);

    companion object {
        fun fromCode(code: Int): CompanionFrameType = entries.firstOrNull { it.code == code } ?: Unknown
    }
}

data class CompanionFrame(val type: CompanionFrameType, val payload: ByteArray)

class CompanionFrameCodec {
    private var outKey: ByteArray? = null
    private var inKey: ByteArray? = null
    private var outCounter = 0L
    private var inCounter = 0L

    fun enableEncryption(outputKey: ByteArray, inputKey: ByteArray) {
        outKey = outputKey.copyOf()
        inKey = inputKey.copyOf()
        outCounter = 0L
        inCounter = 0L
    }

    @Synchronized
    fun writeFrame(out: OutputStream, type: CompanionFrameType, payload: ByteArray) {
        val encrypted = outKey != null && payload.isNotEmpty()
        val wireLen = payload.size + if (encrypted) 16 else 0
        val header = byteArrayOf(
            type.code.toByte(),
            ((wireLen ushr 16) and 0xFF).toByte(),
            ((wireLen ushr 8) and 0xFF).toByte(),
            (wireLen and 0xFF).toByte(),
        )
        val wirePayload = if (encrypted) {
            HapCryptoPrimitives.chachaEncrypt(outKey!!, HapCryptoPrimitives.counterNonce12(outCounter++), payload, aad = header)
        } else {
            payload
        }
        out.write(header)
        out.write(wirePayload)
        out.flush()
    }

    fun readFrame(input: InputStream): CompanionFrame {
        val header = readExact(input, 4)
        val type = CompanionFrameType.fromCode(header[0].toInt() and 0xFF)
        val wireLen = ((header[1].toInt() and 0xFF) shl 16) or
            ((header[2].toInt() and 0xFF) shl 8) or
            (header[3].toInt() and 0xFF)
        val wirePayload = readExact(input, wireLen)
        val plain = if (inKey != null && wirePayload.isNotEmpty()) {
            HapCryptoPrimitives.chachaDecrypt(inKey!!, HapCryptoPrimitives.counterNonce12(inCounter++), wirePayload, aad = header)
        } else {
            wirePayload
        }
        return CompanionFrame(type, plain)
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var off = 0
        while (off < count) {
            val n = input.read(buf, off, count - off)
            if (n < 0) throw EOFException("Stream closed after $off/$count bytes")
            off += n
        }
        return buf
    }
}
