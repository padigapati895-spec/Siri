package com.example.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class VerificationStrictness(val label: String, val threshold: Int, val description: String) {
    STANDARD("Standard", 70, "Easier matching in noisy rooms"),
    BALANCED("Balanced", 78, "Recommended everyday balance"),
    STRICT("Strict", 86, "Tighter match against other voices")
}

data class OwnerVoiceProfile(
    val ownerName: String,
    val passphrase: String,
    val embedding: FloatArray,
    val sampleCount: Int,
    val strictness: VerificationStrictness = VerificationStrictness.BALANCED,
    val lockAppOnLaunch: Boolean = false,
    val enrolledAtMs: Long = System.currentTimeMillis()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is OwnerVoiceProfile) return false
        return ownerName == other.ownerName &&
            passphrase == other.passphrase &&
            embedding.contentEquals(other.embedding) &&
            sampleCount == other.sampleCount &&
            strictness == other.strictness &&
            lockAppOnLaunch == other.lockAppOnLaunch &&
            enrolledAtMs == other.enrolledAtMs
    }

    override fun hashCode(): Int {
        var result = ownerName.hashCode()
        result = 31 * result + passphrase.hashCode()
        result = 31 * result + embedding.contentHashCode()
        result = 31 * result + sampleCount
        result = 31 * result + strictness.hashCode()
        result = 31 * result + lockAppOnLaunch.hashCode()
        result = 31 * result + enrolledAtMs.hashCode()
        return result
    }
}

class VoiceprintStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): OwnerVoiceProfile? {
        val blob = prefs.getString(KEY_ENCRYPTED_PROFILE, null) ?: return null
        return try {
            val json = decrypt(blob)
            val obj = JSONObject(json)
            val arr = obj.getJSONArray("embedding")
            val vec = FloatArray(arr.length()) { i -> arr.getDouble(i).toFloat() }
            val strictName = obj.optString("strictness", VerificationStrictness.BALANCED.name)
            val strictness = VerificationStrictness.entries
                .firstOrNull { it.name == strictName }
                ?: VerificationStrictness.BALANCED
            OwnerVoiceProfile(
                ownerName = obj.getString("ownerName"),
                passphrase = obj.getString("passphrase"),
                embedding = vec,
                sampleCount = obj.optInt("sampleCount", 3),
                strictness = strictness,
                lockAppOnLaunch = obj.optBoolean("lockAppOnLaunch", false),
                enrolledAtMs = obj.optLong("enrolledAtMs", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    fun save(profile: OwnerVoiceProfile): Boolean {
        return try {
            val arr = JSONArray()
            profile.embedding.forEach { arr.put(it.toDouble()) }
            val obj = JSONObject().apply {
                put("ownerName", profile.ownerName)
                put("passphrase", profile.passphrase)
                put("embedding", arr)
                put("sampleCount", profile.sampleCount)
                put("strictness", profile.strictness.name)
                put("lockAppOnLaunch", profile.lockAppOnLaunch)
                put("enrolledAtMs", profile.enrolledAtMs)
            }
            val encrypted = encrypt(obj.toString())
            prefs.edit().putString(KEY_ENCRYPTED_PROFILE, encrypted).commit()
        } catch (_: Exception) {
            false
        }
    }

    fun clear() {
        prefs.edit().remove(KEY_ENCRYPTED_PROFILE).commit()
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherText, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decrypt(payload: String): String {
        val parts = payload.split(":")
        require(parts.size == 2)
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(cipherText)
        return String(plain, Charsets.UTF_8)
    }

    companion object {
        private const val PREFS_NAME = "aura_voice_lock_store"
        private const val KEY_ENCRYPTED_PROFILE = "owner_profile_enc"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "aura_owner_voiceprint_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
