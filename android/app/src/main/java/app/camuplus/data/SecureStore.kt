package app.camuplus.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores a Camu password encrypted with a key that lives in the Android Keystore, so the app can
 * sign back in by itself. The key never leaves the device's secure hardware, and the password is
 * never stored in plain text. Two independent slots: the student ("camu") and the parent ("parent").
 */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("secure", Context.MODE_PRIVATE)

    val student = Slot("camu")
    val parent = Slot("parent")

    inner class Slot(private val name: String) {
        private val alias = "${name}_credentials"

        private fun key(): SecretKey {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
            val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            gen.init(
                KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
            return gen.generateKey()
        }

        fun save(email: String, password: String) {
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
            val enc = c.doFinal(password.toByteArray())
            prefs.edit()
                .putString("${name}_email", email)
                .putString("${name}_iv", Base64.encodeToString(c.iv, Base64.NO_WRAP))
                .putString("${name}_pwd", Base64.encodeToString(enc, Base64.NO_WRAP))
                .apply()
        }

        fun load(): Pair<String, String>? = runCatching {
            val email = prefs.getString("${name}_email", null) ?: return null
            val iv = Base64.decode(prefs.getString("${name}_iv", null) ?: return null, Base64.NO_WRAP)
            val enc = Base64.decode(prefs.getString("${name}_pwd", null) ?: return null, Base64.NO_WRAP)
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
            email to String(c.doFinal(enc))
        }.getOrNull()

        fun email(): String? = prefs.getString("${name}_email", null)
        fun has() = prefs.contains("${name}_pwd")
        fun clear() = prefs.edit()
            .remove("${name}_email").remove("${name}_iv").remove("${name}_pwd").apply()
    }
}
