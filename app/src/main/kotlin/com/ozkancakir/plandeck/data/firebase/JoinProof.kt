package com.ozkancakir.plandeck.data.firebase

import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns a passcode into the value that is compared on the server, so the passcode itself never leaves the device.
 *
 * The database rules compare the proof of a joining user with the stored one, which no client can read. The room code
 * is the salt: the same passcode gives a different proof in every room.
 */
internal object JoinProof {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256

    suspend fun of(code: String, passcode: String): String = withContext(Dispatchers.Default) {
        val spec = PBEKeySpec("$code:$passcode".toCharArray(), code.toByteArray(), ITERATIONS, KEY_BITS)
        try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
                .joinToString("") { "%02x".format(it) }
        } finally {
            spec.clearPassword()
        }
    }
}
