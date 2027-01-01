package com.xzyht.notifyrelay.base.util

import android.content.Context
import androidx.core.content.edit
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import com.xzyht.notifyrelay.base.log.Logger
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

/**
 * 加密键值存储。
 *
 * 新写入经 Tink 的 AndroidKeysetManager 生成 AES-GCM AEAD（主密钥存 AndroidKeyStore），
 * 密文以 Base64 写入独立 SharedPreferences 文件；读取时兼容旧版手写 AES/GCM 格式，
 * 解密成功后以 Tink 密文覆盖写回，实现一次性迁移。
 */
object SecureKeyStorage {
    private const val ANDROID_KEY_STORE = "AndroidKeyStore"
    private const val MASTER_KEY_ALIAS = "notifyrelay_secure_storage_master"
    private const val LEGACY_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val PREF_NAME = "secure_key_storage"
    private const val TINK_KEYSET_NAME = "notifyrelay_tink_keyset"
    private const val TINK_PREF_NAME = "notifyrelay_tink_keyset_prefs"
    private const val TINK_MASTER_KEY_URI = "android-keystore://notifyrelay_tink_master"
    private const val TINK_KEY_TEMPLATE = "AES256_GCM"
    private const val TAG = "SecureKeyStorage"

    private fun aead(context: Context): Aead {
        AeadConfig.register()
        val handle =
            AndroidKeysetManager
                .Builder()
                .withSharedPref(context.applicationContext, TINK_KEYSET_NAME, TINK_PREF_NAME)
                .withKeyTemplate(KeyTemplates.get(TINK_KEY_TEMPLATE))
                .withMasterKeyUri(TINK_MASTER_KEY_URI)
                .build()
                .keysetHandle
        return handle.getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    fun encryptAndStore(
        context: Context,
        keyAlias: String,
        plainData: String,
    ) {
        val ciphertext = aead(context).encrypt(plainData.toByteArray(Charsets.UTF_8), keyAlias.toByteArray(Charsets.UTF_8))
        val encoded = ciphertext.toByteString().base64()
        prefs(context).edit { putString(keyAlias, encoded) }
    }

    fun retrieveAndDecrypt(
        context: Context,
        keyAlias: String,
    ): String? {
        val encoded = prefs(context).getString(keyAlias, null) ?: return null
        return try {
            val associatedData = keyAlias.toByteArray(Charsets.UTF_8)
            val tinkPlaintext =
                runCatching { aead(context).decrypt(encoded.decodeBase64()?.toByteArray() ?: return null, associatedData) }
                    .getOrNull()
            if (tinkPlaintext != null) return String(tinkPlaintext, Charsets.UTF_8)
            val legacyPlaintext = decryptLegacy(context, encoded) ?: return null
            val decoded = String(legacyPlaintext, Charsets.UTF_8)
            // 旧密文解密成功后以 Tink 密文覆盖，下次直接走新格式
            runCatching { encryptAndStore(context, keyAlias, decoded) }
                .onFailure { Logger.w(TAG, "旧密文重加密失败 alias=" + keyAlias, it) }
            decoded
        } catch (e: Exception) {
            Logger.w(TAG, "解密失败 alias=" + keyAlias, e)
            null
        }
    }

    fun removeKey(
        context: Context,
        keyAlias: String,
    ) {
        prefs(context).edit { remove(keyAlias) }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    /** 旧版格式：首字节 IV 长度 + IV + AES/GCM 密文，Base64 无换行。 */
    private fun decryptLegacy(
        context: Context,
        encoded: String,
    ): ByteArray? {
        val data = encoded.decodeBase64()?.toByteArray() ?: return null
        if (data.size < 2) return null
        val ivLength = data[0].toInt() and 0xFF
        if (ivLength <= 0 || data.size <= 1 + ivLength) return null
        val keyStore = java.security.KeyStore.getInstance(ANDROID_KEY_STORE)
        keyStore.load(null)
        val masterKey = keyStore.getKey(MASTER_KEY_ALIAS, null) as? javax.crypto.SecretKey ?: return null
        val iv = data.copyOfRange(1, 1 + ivLength)
        val ciphertext = data.copyOfRange(1 + ivLength, data.size)
        val cipher = javax.crypto.Cipher.getInstance(LEGACY_TRANSFORMATION)
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, masterKey, javax.crypto.spec.GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }
}
