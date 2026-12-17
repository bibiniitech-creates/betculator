package com.bibiniitech.betcalculator.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) helper for encrypting optional
 * user-supplied personal API credentials stored in SharedPreferences.
 */
object SecureCredentialCipher {

  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEY_ALIAS = "betculator_api_creds_aes_v1"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val PREFIX = "enc:v1:"
  private const val GCM_TAG_BITS = 128

  fun encrypt(plainText: String): String {
    val clean = plainText.trim()
    if (clean.isEmpty()) return ""
    return runCatching {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
      val iv = cipher.iv
      val cipherBytes = cipher.doFinal(clean.toByteArray(StandardCharsets.UTF_8))
      val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
      val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
      "$PREFIX$ivB64:$ctB64"
    }.getOrElse { "" }
  }

  fun decrypt(storedValue: String): String {
    if (storedValue.isBlank()) return ""
    // Backward-compatible read for any pre-upgrade plaintext key stored before v1 encryption
    if (!storedValue.startsWith(PREFIX)) return storedValue.trim()
    val body = storedValue.removePrefix(PREFIX)
    val parts = body.split(":")
    if (parts.size != 2) return ""
    return runCatching {
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
    }.getOrElse { "" }
  }

  private fun getOrCreateSecretKey(): SecretKey {
    val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
    if (existing != null) return existing

    val spec = KeyGenParameterSpec.Builder(
      KEY_ALIAS,
      KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
    )
      .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
      .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
      .setKeySize(256)
      .setRandomizedEncryptionRequired(true)
      .build()

    val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    keyGen.init(spec)
    return keyGen.generateKey()
  }
}
