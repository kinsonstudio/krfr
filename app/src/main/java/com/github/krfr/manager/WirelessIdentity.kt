package com.github.krfr.manager

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Date
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.security.auth.x500.X500Principal

/**
 * The Android 16 TLS provider can reject the old AndroidKeyStore signing key
 * before ADB sees a pairing message. Use a TLS-compatible RSA identity in
 * memory. Only its authenticated ciphertext is stored, outside Android Backup.
 */
internal object WirelessIdentity {
    private const val WRAP_ALIAS = "krfr.wireless.wrap.v2"
    private const val FILE_NAME = "wireless-identity-v2.bin"
    private const val NONCE_SIZE = 12
    private const val TRANSFORM = "AES/GCM/NoPadding"

    fun hasFile(context: Context): Boolean {
        val file = File(context.noBackupFilesDir, FILE_NAME)
        return file.exists() || File(file.path + ".bak").exists()
    }

    @Synchronized
    fun load(context: Context, create: Boolean = true): KeyStore.PrivateKeyEntry {
        val file = AtomicFile(File(context.noBackupFilesDir, FILE_NAME))
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = store.getKey(WRAP_ALIAS, null) as? SecretKey
        val aad = (context.packageName + "/" + FILE_NAME).toByteArray()
        if (existing != null && hasFile(context)) {
            val bytes = file.readFully()
            require(bytes.size in (NONCE_SIZE + 16)..16384)
            val cipher = Cipher.getInstance(TRANSFORM)
            cipher.init(Cipher.DECRYPT_MODE, existing, GCMParameterSpec(128, bytes, 0, NONCE_SIZE))
            cipher.updateAAD(aad)
            val plain = cipher.doFinal(bytes, NONCE_SIZE, bytes.size - NONCE_SIZE)
            try {
                val input = DataInputStream(ByteArrayInputStream(plain))
                val encoded = ByteArray(input.readInt().also { require(it in 1..8192) })
                input.readFully(encoded)
                val privateKey = try {
                    KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(encoded))
                } finally {
                    encoded.fill(0)
                }
                val certificate = CertificateFactory.getInstance("X.509").generateCertificate(input)
                return KeyStore.PrivateKeyEntry(privateKey, arrayOf(certificate))
            } finally {
                plain.fill(0)
            }
        }

        if (!create) throw java.security.KeyStoreException("Missing wireless identity")
        val wrappingKey = existing ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(WRAP_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build())
            generateKey()
        }
        val pair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val subject = X500Principal("CN=krfr")
        val now = System.currentTimeMillis()
        val certBytes = JcaX509v3CertificateBuilder(subject, BigInteger(128, SecureRandom()).setBit(127),
            Date(now - 86_400_000L), Date(now + 3650L * 86_400_000L), subject, pair.public)
            .build(JcaContentSignerBuilder("SHA256withRSA").build(pair.private)).encoded
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(certBytes))
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
        cipher.updateAAD(aad)
        check(cipher.iv.size == NONCE_SIZE)
        val encoded = pair.private.encoded
        val plain = java.nio.ByteBuffer.allocate(4 + encoded.size + certBytes.size)
            .putInt(encoded.size).put(encoded).put(certBytes).array()
        encoded.fill(0)
        val encrypted = try { cipher.doFinal(plain) } finally { plain.fill(0) }
        val out = file.startWrite()
        try {
            out.write(cipher.iv)
            out.write(encrypted)
            file.finishWrite(out)
        } catch (e: Throwable) {
            file.failWrite(out)
            throw e
        }
        return KeyStore.PrivateKeyEntry(pair.private, arrayOf(cert))
    }
}
