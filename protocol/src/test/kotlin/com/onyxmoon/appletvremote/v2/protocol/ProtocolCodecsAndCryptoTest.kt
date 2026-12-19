package com.onyxmoon.appletvremote.v2.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.UUID

class ProtocolCodecsAndCryptoTest {
    @Test
    fun opackPacksUnpacksPrimitivesEndlessContainersUidRefsAndToleratesTrailingNullByte() {
        assertNull(OpackCodec.unpack(byteArrayOf(0x04)).first)
        assertEquals(true, OpackCodec.unpack(OpackCodec.pack(true)).first)
        assertEquals(false, OpackCodec.unpack(OpackCodec.pack(false)).first)
        assertEquals(0L, OpackCodec.unpack(byteArrayOf(0x08)).first)
        assertEquals(39L, OpackCodec.unpack(byteArrayOf(0x2F)).first)
        assertEquals(40L, OpackCodec.unpack(OpackCodec.pack(40)).first)
        assertEquals(70000L, OpackCodec.unpack(OpackCodec.pack(70000)).first)

        val uuid = UUID.fromString("a1b2c3d4-e5f6-4789-9abc-def012345678")
        assertEquals(uuid, OpackCodec.unpack(OpackCodec.pack(uuid)).first)

        val bigList = (0 until 17).map { it.toLong() }
        val packedList = OpackCodec.pack(bigList)
        assertEquals(0xDF.toByte(), packedList.first())
        assertEquals(0x03.toByte(), packedList.last())
        assertEquals(bigList, OpackCodec.unpack(packedList).first)

        // UID deduplication on repeated "_hidC" string
        val payload = linkedMapOf<Any, Any?>(
            "_i" to "_hidC",
            "_t" to 2L,
            "_c" to linkedMapOf<Any, Any?>("_hidC" to 14L, "_hBtS" to 1L),
        )
        val packed = OpackCodec.pack(payload)
        val needle = "_hidC".encodeToByteArray()
        val count = (0..packed.size - needle.size).count { idx ->
            packed.sliceArray(idx until idx + needle.size).contentEquals(needle)
        }
        assertEquals(1, count)

        // tvOS 18 trailing null-byte tolerance in unpackFrameMap
        val withTrailingNull = packed + byteArrayOf(0x00)
        val map = OpackCodec.unpackFrameMap(withTrailingNull)
        assertEquals("_hidC", map["_i"])
    }

    @Test
    fun tlv8SplitsAndReassemblesMultiChunkValuesAndParsesErrorCodes() {
        val pubKey384 = ByteArray(384) { (it * 13 % 256).toByte() }
        val raw = Tlv8Codec.write(
            linkedMapOf(
                TlvTag.SeqNo to byteArrayOf(0x03),
                TlvTag.PublicKey to pubKey384,
                TlvTag.Error to byteArrayOf(TlvErrorCode.Authentication.code.toByte()),
            )
        )
        val parsed = Tlv8Codec.read(raw)
        assertArrayEquals(pubKey384, parsed[TlvTag.PublicKey])
        assertEquals(TlvErrorCode.Authentication, Tlv8Codec.errorCode(parsed))
    }

    @Test
    fun hapSrpPairSetupPairVerifyAndChaChaAadFramingEnforceIntegrity() {
        val server = HapServerAuth(expectedPin = "0731", atvId = "atv-v2-carbon".encodeToByteArray())
        val client = HapClientAuth()

        val m2 = server.handlePairSetupM1(client.createPairSetupM1())
        val m3 = client.handlePairSetupM2AndCreateM3(m2, pin = "0731")
        val m4 = server.handlePairSetupM3(m3)
        val m5 = client.handlePairSetupM4AndCreateM5(m4, displayName = "Onyx Remote v2")
        val m6 = server.handlePairSetupM5(m5)
        val creds = client.handlePairSetupM6(m6)
        assertEquals("atv-v2-carbon", creds.atvId.decodeToString())

        // Wrong PIN must throw HapAuthenticationException
        val badServer = HapServerAuth(expectedPin = "0731", atvId = "atv-v2-carbon".encodeToByteArray())
        val badClient = HapClientAuth()
        val bm2 = badServer.handlePairSetupM1(badClient.createPairSetupM1())
        val bm3 = badClient.handlePairSetupM2AndCreateM3(bm2, pin = "7310")
        assertThrows(HapAuthenticationException::class.java) {
            badClient.handlePairSetupM4AndCreateM5(badServer.handlePairSetupM3(bm3), "Onyx Remote v2")
        }

        // Pair-Verify derives matching session keys
        val pv = HapPairVerifyClient(creds)
        val pvM2 = server.handlePairVerifyM1(pv.createM1())
        val pvM3 = pv.handleM2AndCreateM3(pvM2)
        val pvM4 = server.handlePairVerifyM3(pvM3)
        val cKeys = pv.finishM4(pvM4)
        val sKeys = server.deriveTransportKeys()
        assertArrayEquals(cKeys.clientToServerKey, sKeys.clientToServerKey)
        assertArrayEquals(cKeys.serverToClientKey, sKeys.serverToClientKey)

        // Encrypted framing rejects header AAD tampering
        val out = ByteArrayOutputStream()
        val tx = CompanionFrameCodec().apply { enableEncryption(cKeys.clientToServerKey, cKeys.serverToClientKey) }
        val rx = CompanionFrameCodec().apply { enableEncryption(sKeys.serverToClientKey, sKeys.clientToServerKey) }
        // Wait: rx input key is clientToServerKey!
        val rxPeer = CompanionFrameCodec().apply { enableEncryption(sKeys.serverToClientKey, sKeys.clientToServerKey) }
        val plain = OpackCodec.pack(mapOf("_i" to "_hidC"))
        tx.writeFrame(out, CompanionFrameType.E_OPACK, plain)
        val wire = out.toByteArray()
        assertArrayEquals(plain, rxPeer.readFrame(ByteArrayInputStream(wire)).payload)

        val tampered = wire.copyOf().also { it[0] = CompanionFrameType.U_OPACK.code.toByte() }
        val rxTampered = CompanionFrameCodec().apply { enableEncryption(sKeys.serverToClientKey, sKeys.clientToServerKey) }
        assertThrows(Exception::class.java) {
            rxTampered.readFrame(ByteArrayInputStream(tampered))
        }
    }

    @Test
    fun binaryPlistRtiSupportsInsertClearAndBackspaceDelete() {
        val uuid = ByteArray(16) { (it + 0x10).toByte() }
        val ins = BinaryPlistRti.buildInsertTextPayload(uuid, "Severance")
        assertTrue(ins.sliceArray(0 until 8).decodeToString() == "bplist00")
        val parsedIns = BinaryPlistRti.parseTextOperations(ins)
        assertEquals("Severance", parsedIns.insertionText)
        assertEquals(0, parsedIns.deletionCount)

        val del = BinaryPlistRti.buildDeleteBackwardPayload(uuid, count = 2)
        val parsedDel = BinaryPlistRti.parseTextOperations(del)
        assertEquals(2, parsedDel.deletionCount)

        val clr = BinaryPlistRti.buildClearTextPayload(uuid)
        assertEquals("", BinaryPlistRti.parseTextOperations(clr).textToAssert)
    }

    @Test
    fun siriAudioPacketAndWakeOnLanMagicPacketEncodeExactWireFormat() {
        val f1 = byteArrayOf(0x48, 0x01, 0x02, 0x03)
        val f2 = byteArrayOf(0x48, 0x0A, 0x0B)
        val content = SiriAudioPacket.buildContent(listOf(f1, f2), rmsLevel = 0.75f)
        assertArrayEquals(f1 + f2, content[3L] as ByteArray)
        assertEquals(0.75, content[4L] as Double, 0.001)
        @Suppress("UNCHECKED_CAST")
        val table = content[5L] as List<Map<Any, Any?>>
        assertEquals(4L, table[0][1L])
        assertEquals(0L, table[0][2L])
        assertEquals(3L, table[1][1L])
        assertEquals(4L, table[1][2L])

        val wol = WakeOnLan.buildMagicPacket("AA:BB:CC:11:22:33")
        assertEquals(102, wol.size)
        for (i in 0 until 6) assertEquals(0xFF.toByte(), wol[i])
        assertEquals(0xAA.toByte(), wol[6])
        assertEquals(0x33.toByte(), wol[11])
        assertEquals(0xAA.toByte(), wol[96])
        assertEquals(0x33.toByte(), wol[101])
    }
}
