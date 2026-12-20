package nl.majikan.nidaconnect.tv.data

import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import nl.majikan.nidaconnect.tv.domain.HaCredential
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Keeps the Home Assistant sign-in. */
interface CredentialStore {
    fun load(): HaCredential?
    fun save(credential: HaCredential)
    fun delete()
}

/**
 * Encrypts the credential with an AES-GCM key that lives in the Android Keystore and never leaves it;
 * only the ciphertext is in SharedPreferences. Backups are off for the app, so it stays on this TV.
 */
class KeystoreCredentialStore(private val prefs: SharedPreferences) : CredentialStore {

    override fun load(): HaCredential? = runCatching {
        val raw = prefs.getString(KEY, null) ?: return null
        val bytes = Base64.decode(raw, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV_BYTES))
        val json = JSONObject(String(cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES)))
        HaCredential(json.getString("server"), json.getString("refreshToken"), json.getString("clientId"))
    }.getOrNull()

    override fun save(credential: HaCredential) {
        val json = JSONObject()
            .put("server", credential.server)
            .put("refreshToken", credential.refreshToken)
            .put("clientId", credential.clientId)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val sealed = cipher.iv + cipher.doFinal(json.toString().toByteArray())
        prefs.edit().putString(KEY, Base64.encodeToString(sealed, Base64.NO_WRAP)).apply()
    }

    override fun delete() {
        prefs.edit().remove(KEY).apply()
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "ha-credential"
        const val KEY = "ha.credential"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
