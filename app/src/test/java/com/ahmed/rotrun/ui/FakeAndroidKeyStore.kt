package com.ahmed.rotrun.ui

import java.io.InputStream
import java.io.OutputStream
import java.security.Key
import java.security.KeyStore
import java.security.KeyStoreSpi
import java.security.Provider
import java.security.SecureRandom
import java.security.Security
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.util.Date
import java.util.Enumeration
import javax.crypto.KeyGenerator
import javax.crypto.KeyGeneratorSpi
import javax.crypto.SecretKey

/** In-memory stand-in for AndroidKeyStore so EncryptedSharedPreferences can open under Robolectric. */
object FakeAndroidKeyStore {
    internal val store: KeyStore = KeyStore.getInstance("PKCS12").apply { load(null, null) }

    fun install() {
        if (Security.getProvider("AndroidKeyStore") == null) Security.addProvider(FakeProvider())
    }

    class FakeProvider : Provider("AndroidKeyStore", 1.0, "Robolectric fake") {
        init {
            put("KeyStore.AndroidKeyStore", FakeStore::class.java.name)
            put("KeyGenerator.AES", FakeAes::class.java.name)
        }
    }

    class FakeStore : KeyStoreSpi() {
        override fun engineGetKey(alias: String, password: CharArray?): Key? = store.getKey(alias, PASSWORD)
        override fun engineGetCertificateChain(alias: String): Array<Certificate>? = null
        override fun engineGetCertificate(alias: String): Certificate? = null
        override fun engineGetCreationDate(alias: String): Date = Date()
        override fun engineSetKeyEntry(alias: String, key: Key, password: CharArray?, chain: Array<out Certificate>?) =
            store.setKeyEntry(alias, key, PASSWORD, chain)
        override fun engineSetKeyEntry(alias: String, key: ByteArray, chain: Array<out Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String, cert: Certificate) = Unit
        override fun engineDeleteEntry(alias: String) = store.deleteEntry(alias)
        override fun engineAliases(): Enumeration<String> = store.aliases()
        override fun engineContainsAlias(alias: String): Boolean = store.containsAlias(alias)
        override fun engineSize(): Int = store.size()
        override fun engineIsKeyEntry(alias: String): Boolean = store.isKeyEntry(alias)
        override fun engineIsCertificateEntry(alias: String): Boolean = false
        override fun engineGetCertificateAlias(cert: Certificate): String? = null
        override fun engineStore(stream: OutputStream?, password: CharArray?) = Unit
        override fun engineLoad(stream: InputStream?, password: CharArray?) = Unit
    }

    class FakeAes : KeyGeneratorSpi() {
        private var alias = "fake"
        private var bits = 256

        override fun engineInit(random: SecureRandom?) = Unit
        override fun engineInit(params: AlgorithmParameterSpec?, random: SecureRandom?) {
            params ?: return
            alias = runCatching { params.javaClass.getMethod("getKeystoreAlias").invoke(params) as String }.getOrDefault(alias)
            bits = runCatching { params.javaClass.getMethod("getKeySize").invoke(params) as Int }.getOrDefault(bits).takeIf { it > 0 } ?: 256
        }
        override fun engineInit(keysize: Int, random: SecureRandom?) { bits = keysize }
        override fun engineGenerateKey(): SecretKey {
            val key = KeyGenerator.getInstance("AES", "SunJCE").apply { init(bits) }.generateKey()
            store.setKeyEntry(alias, key, PASSWORD, null)
            return key
        }
    }

    private val PASSWORD = "fake".toCharArray()
}
