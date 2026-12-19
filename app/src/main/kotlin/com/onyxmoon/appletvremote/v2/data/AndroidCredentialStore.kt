package com.onyxmoon.appletvremote.v2.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.onyxmoon.appletvremote.v2.protocol.HapCredentials
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AndroidCredentialStore(context: Context) : CredentialStore {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override var lastSelectedDeviceId: String?
        get() = prefs.getString(LAST_DEVICE_KEY, null)
        set(value) {
            if (value == null) prefs.edit().remove(LAST_DEVICE_KEY).apply()
            else prefs.edit().putString(LAST_DEVICE_KEY, value).apply()
        }

    override fun save(deviceId: String, credentials: HapCredentials) {
        val json = JSONObject().apply {
            put("atvLtpk", encode(credentials.atvLtpk))
            put("clientLtsk", encode(credentials.clientLtsk))
            put("atvId", encode(credentials.atvId))
            put("clientId", encode(credentials.clientId))
        }.toString()
        prefs.edit().putString(keyFor(deviceId), encrypt(json.encodeToByteArray())).apply()
    }

    override fun load(deviceId: String): HapCredentials? {
        val blob = prefs.getString(keyFor(deviceId), null) ?: return null
        return runCatching {
            val json = JSONObject(decrypt(blob).decodeToString())
            HapCredentials(
                atvLtpk = decode(json.getString("atvLtpk")),
                clientLtsk = decode(json.getString("clientLtsk")),
                atvId = decode(json.getString("atvId")),
                clientId = decode(json.getString("clientId")),
            )
        }.getOrNull()
    }

    override fun remove(deviceId: String) {
        val editor = prefs.edit().remove(keyFor(deviceId))
        if (lastSelectedDeviceId == deviceId) editor.remove(LAST_DEVICE_KEY)
        editor.apply()
    }

    override fun pairedDeviceIds(): Set<String> = prefs.all.keys
        .filter { it.startsWith(KEY_PREFIX) }
        .map { it.removePrefix(KEY_PREFIX) }
        .toSet()

    private fun keyFor(deviceId: String): String = "$KEY_PREFIX$deviceId"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    private fun encrypt(plain: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return "${encode(cipher.iv)}:${encode(cipher.doFinal(plain))}"
    }

    private fun decrypt(blob: String): ByteArray {
        val parts = blob.split(":", limit = 2)
        require(parts.size == 2) { "Corrupt credential blob" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, decode(parts[0])))
        return cipher.doFinal(decode(parts[1]))
    }

    private fun encode(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun decode(b64: String): ByteArray = Base64.decode(b64, Base64.NO_WRAP)

    companion object {
        private const val PREFS_NAME = "onyxmoon_atv_v2_creds"
        private const val KEY_PREFIX = "cred_"
        private const val LAST_DEVICE_KEY = "last_selected_device_id"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "onyxmoon_atv_remote_v2_aes_gcm"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
