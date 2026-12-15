package com.xzyht.notifyrelay.feature.clipboard

import android.content.Context
import android.security.keystore.KeyProperties
import android.security.keystore.KeyProtection
import android.util.Base64
import com.xzyht.notifyrelay.base.log.Logger
import com.xzyht.notifyrelay.base.util.SecureKeyStorage
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Fcitx5 剪贴板密钥的存取与广播报文解密。
 *
 * 配对得到的共享密钥以别名 `fcitx5_clipboard_key` 经 [SecureKeyStorage] 加密保存；
 * 解密广播内容时把该密钥导入 AndroidKeyStore（别名 `fcitx5_clipboard_imported`）作 AES-GCM 解密。
 */
internal object FcitxClipboardCrypto {
    private const val TAG = "Fcitx5广播剪切板"
    private const val CLIPBOARD_KEY_ALIAS = "fcitx5_clipboard_key"
    private const val IMPORTED_KEY_ALIAS = "fcitx5_clipboard_imported"

    /** 是否已保存可解密的配对共享密钥。 */
    fun hasStoredKey(context: Context): Boolean = SecureKeyStorage.retrieveAndDecrypt(context, CLIPBOARD_KEY_ALIAS) != null

    /** 加密保存配对得到的共享密钥；存储异常向上抛出。 */
    fun storeSharedKey(
        context: Context,
        sharedKey: String,
    ) {
        SecureKeyStorage.encryptAndStore(context, CLIPBOARD_KEY_ALIAS, sharedKey)
    }

    /** 清除已保存的共享密钥与导入 AndroidKeyStore 的解密密钥。 */
    fun clearKeys(context: Context) {
        SecureKeyStorage.removeKey(context, CLIPBOARD_KEY_ALIAS)
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            if (ks.containsAlias(IMPORTED_KEY_ALIAS)) {
                ks.deleteEntry(IMPORTED_KEY_ALIAS)
            }
        } catch (_: Exception) {
        }
    }

    /**
     * 解密 Fcitx5 广播的剪贴板数据。
     *
     * 载荷首字节为 IV 长度，随后是 IV 与 AES-GCM 密文；密钥缺失、格式不合法或解密失败时返回 null。
     */
    fun decryptClipboardData(
        context: Context,
        encryptedData: ByteArray,
    ): String? {
        return try {
            val secretKey =
                SecureKeyStorage
                    .retrieveAndDecrypt(context, CLIPBOARD_KEY_ALIAS)
                    ?: return null

            if (encryptedData.size < 2) return null
            val ivLength = encryptedData[0].toInt() and 0xFF
            if (ivLength <= 0 || encryptedData.size <= 1 + ivLength) return null
            val iv = encryptedData.copyOfRange(1, 1 + ivLength)
            val ciphertext = encryptedData.copyOfRange(1 + ivLength, encryptedData.size)

            val keystoreKey = ensureClipboardKeyInKeystore(secretKey)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val spec = GCMParameterSpec(128, iv)
            cipher.init(Cipher.DECRYPT_MODE, keystoreKey, spec)
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Logger.e(TAG, "解密 Fcitx5 剪贴板数据失败", e)
            null
        }
    }

    private fun ensureClipboardKeyInKeystore(secretKeyBase64: String): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore")
        keyStore.load(null)
        val newKeyBytes = Base64.decode(secretKeyBase64, Base64.NO_WRAP)
        // 检查现有 key 是否匹配，不匹配则替换
        if (keyStore.containsAlias(IMPORTED_KEY_ALIAS)) {
            val existingKey = keyStore.getKey(IMPORTED_KEY_ALIAS, null) as? SecretKey
            if (existingKey != null && existingKey.encoded.contentEquals(newKeyBytes)) {
                return existingKey
            }
            keyStore.deleteEntry(IMPORTED_KEY_ALIAS)
        }
        val originalKey = SecretKeySpec(newKeyBytes, "AES")
        val protectionParams =
            KeyProtection
                .Builder(
                    KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        keyStore.setEntry(IMPORTED_KEY_ALIAS, KeyStore.SecretKeyEntry(originalKey), protectionParams)
        return keyStore.getKey(IMPORTED_KEY_ALIAS, null) as SecretKey
    }
}
