package com.asxar.password.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.lambdapioneer.argon2kt.Argon2Kt
import com.lambdapioneer.argon2kt.Argon2Mode
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Compatible with ASXAR PASSWORD shared-core v1 schema:
 * - Argon2id key derivation (KEK)
 * - AES-256-GCM authenticated encryption with 96-bit unique IV
 * - Android Keystore hardware-backed biometric-gated wrapping key for quick unlock
 */
class VaultCryptoManager {

    private val argon2 = Argon2Kt()
    private val secureRandom = SecureRandom()

    companion object {
        private const val KEYSTORE_ALIAS = "asxar_biometric_dek_wrapper"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val AES_GCM = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
    }

    fun generateSalt(bytes: Int = 16): ByteArray {
        val salt = ByteArray(bytes)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun deriveKekArgon2id(
        masterPassword: CharArray,
        salt: ByteArray,
        memoryKiB: Int = 32768,
        iterations: Int = 3,
        parallelism: Int = 1
    ): SecretKey {
        val pwdBytes = String(masterPassword).toByteArray(Charsets.UTF_8)
        return try {
            val result = argon2.hash(
                mode = Argon2Mode.ARGON2_ID,
                password = pwdBytes,
                salt = salt,
                tCostInIterations = iterations,
                mCostInKibibyte = memoryKiB,
                parallelism = parallelism,
                hashLengthInBytes = 32
            )
            val raw = result.rawHashAsByteArray()
            SecretKeySpec(raw, "AES")
        } finally {
            Arrays.fill(pwdBytes, 0.toByte())
        }
    }

    fun encryptAesGcm(key: SecretKey, plaintext: ByteArray, aad: ByteArray? = null): Pair<ByteArray, ByteArray> {
        val iv = ByteArray(GCM_IV_BYTES)
        secureRandom.nextBytes(iv)
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        val ciphertext = cipher.doFinal(plaintext)
        return iv to ciphertext
    }

    fun decryptAesGcm(key: SecretKey, iv: ByteArray, ciphertext: ByteArray, aad: ByteArray? = null): ByteArray {
        val cipher = Cipher.getInstance(AES_GCM)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (aad != null) cipher.updateAAD(aad)
        return cipher.doFinal(ciphertext)
    }

    fun ensureBiometricKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setUserAuthenticationRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }
}
