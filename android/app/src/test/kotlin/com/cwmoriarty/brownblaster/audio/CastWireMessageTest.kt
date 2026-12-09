package com.cwmoriarty.brownblaster.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class CastWireMessageTest {

    @Test
    fun castV2WireMessageEncodesAndDecodesCleanly() {
        val original = CastWireMessage(
            sourceId = "sender-0",
            destinationId = "transport-42",
            namespace = GoogleCastProvider.CUSTOM_NAMESPACE,
            payloadUtf8 = """{"type":"STATE","isPlaying":true,"volume":0.72,"bandGains":[4,3,2],"remainingSeconds":900}""",
        )

        val framed = original.encodeFramed()
        val lengthPrefix =
            ((framed[0].toInt() and 0xFF) shl 24) or
                ((framed[1].toInt() and 0xFF) shl 16) or
                ((framed[2].toInt() and 0xFF) shl 8) or
                (framed[3].toInt() and 0xFF)
        assertEquals(framed.size - 4, lengthPrefix)

        val body = framed.copyOfRange(4, framed.size)
        val decoded = CastWireMessage.decode(body)
        assertNotNull(decoded)
        assertEquals(original, decoded)
    }
}
