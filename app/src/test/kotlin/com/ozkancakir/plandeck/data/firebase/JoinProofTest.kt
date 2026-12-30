package com.ozkancakir.plandeck.data.firebase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JoinProofTest {
    @Test
    fun `proof is stable and does not contain the passcode`() = runTest {
        val proof = JoinProof.of("ABC234", "falcon")

        assertEquals(proof, JoinProof.of("ABC234", "falcon"))
        assertTrue(proof.matches(Regex("[0-9a-f]{64}")))
        assertFalse("falcon" in proof)
    }

    @Test
    fun `proof depends on the room and the passcode`() = runTest {
        val proof = JoinProof.of("ABC234", "falcon")

        assertNotEquals(proof, JoinProof.of("ABC235", "falcon"))
        assertNotEquals(proof, JoinProof.of("ABC234", "Falcon"))
        assertNotEquals(proof, JoinProof.of("ABC234", ""))
    }
}
