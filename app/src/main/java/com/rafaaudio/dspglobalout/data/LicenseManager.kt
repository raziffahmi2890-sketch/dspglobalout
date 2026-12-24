package com.rafaaudio.dspglobalout.data

import java.security.MessageDigest

/**
 * Helper validasi Serial Number RAFA AUDIO (opsional untuk integrasi GitHub serial list).
 * Format serial lokal: RAFA-XXXX-XXXX-CCCC (CCCC = checksum 4 hex dari SHA-256).
 */
object LicenseManager {
    private const val SALT = "RAFA_AUDIO_DSP_GLOBAL_OUT_2026"

    fun verifyOfflineSerial(serialInput: String): Boolean {
        val cleaned = serialInput.trim().uppercase()
        val parts = cleaned.split("-")
        if (parts.size != 4 || parts[0] != "RAFA") return false
        val body = "${parts[1]}-${parts[2]}"
        val expectedChecksum = sha256Hex("$body|$SALT").take(4).uppercase()
        return parts[3] == expectedChecksum
    }

    fun generateExampleSerial(segmentA: String = "DSP1", segmentB: String = "PRO2"): String {
        val body = "${segmentA.uppercase()}-${segmentB.uppercase()}"
        val checksum = sha256Hex("$body|$SALT").take(4).uppercase()
        return "RAFA-$body-$checksum"
    }

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
