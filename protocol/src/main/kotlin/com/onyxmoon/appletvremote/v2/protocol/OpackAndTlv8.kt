package com.onyxmoon.appletvremote.v2.protocol

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID

/**
 * Apple CoreUtils OPACK binary serializer/deserializer with UID object-table deduplication,
 * endless list/dict support (`0xDF`/`0xEF` ... `0x03`), and tvOS 18 trailing null-byte tolerance.
 */
object OpackCodec {
    private class ByteKey(val bytes: ByteArray) {
        override fun equals(other: Any?): Boolean = other is ByteKey && bytes.contentEquals(other.bytes)
        override fun hashCode(): Int = bytes.contentHashCode()
    }

    fun pack(data: Any?): ByteArray = packNode(data, mutableListOf())

    fun unpack(data: ByteArray): Pair<Any?, ByteArray> {
        val cursor = UnpackCursor(data, 0, mutableListOf())
        val value = unpackNode(cursor)
        return value to data.copyOfRange(cursor.pos, data.size)
    }

    @Suppress("UNCHECKED_CAST")
    fun unpackFrameMap(data: ByteArray): Map<Any, Any?> {
        // Tolerate tvOS 18+ trailing 0x00 byte padding on OPACK payloads
        val (value, rem) = unpack(data)
        if (rem.any { it != 0.toByte() }) {
            throw IllegalArgumentException("Unexpected non-zero trailing bytes (${rem.size}) after OPACK root")
        }
        return value as? Map<Any, Any?> ?: throw IllegalArgumentException("Expected OPACK dict root")
    }

    private fun packNode(data: Any?, objectList: MutableList<ByteKey>): ByteArray {
        var packed: ByteArray = when (data) {
            null -> byteArrayOf(0x04)
            is Boolean -> byteArrayOf(if (data) 0x01 else 0x02)
            is UUID -> ByteArrayOutputStream(17).apply {
                write(0x05)
                val bb = ByteBuffer.allocate(16).order(ByteOrder.BIG_ENDIAN)
                bb.putLong(data.mostSignificantBits)
                bb.putLong(data.leastSignificantBits)
                write(bb.array())
            }.toByteArray()
            is Byte -> packInt(data.toLong())
            is Short -> packInt(data.toLong())
            is Int -> packInt(data.toLong())
            is Long -> packInt(data)
            is Float -> ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN)
                .put(0x36.toByte()).putDouble(data.toDouble()).array()
            is Double -> ByteBuffer.allocate(9).order(ByteOrder.LITTLE_ENDIAN)
                .put(0x36.toByte()).putDouble(data).array()
            is String -> packString(data)
            is ByteArray -> packBytes(data)
            is List<*> -> {
                val out = ByteArrayOutputStream()
                out.write(0xD0 + minOf(data.size, 0x0F))
                for (item in data) out.write(packNode(item, objectList))
                if (data.size >= 0x0F) out.write(0x03)
                out.toByteArray()
            }
            is Map<*, *> -> {
                val out = ByteArrayOutputStream()
                out.write(0xE0 + minOf(data.size, 0x0F))
                for ((k, v) in data.entries) {
                    out.write(packNode(k, objectList))
                    out.write(packNode(v, objectList))
                }
                if (data.size >= 0x0F) out.write(0x03)
                out.toByteArray()
            }
            else -> throw IllegalArgumentException("Unsupported OPACK type: ${data::class.java.name}")
        }

        val key = ByteKey(packed)
        val existingIdx = objectList.indexOf(key)
        if (existingIdx >= 0) {
            packed = when {
                existingIdx < 0x21 -> byteArrayOf((0xA0 + existingIdx).toByte())
                existingIdx <= 0xFF -> byteArrayOf(0xC1.toByte(), existingIdx.toByte())
                existingIdx <= 0xFFFF -> lePrefixed(0xC2, existingIdx.toLong(), 2)
                else -> lePrefixed(0xC3, existingIdx.toLong(), 4)
            }
        } else if (packed.size > 1) {
            objectList.add(key)
        }
        return packed
    }

    private fun packInt(v: Long): ByteArray = when {
        v in 0L until 0x28L -> byteArrayOf((v + 8L).toByte())
        v in 0L..0xFFL -> lePrefixed(0x30, v, 1)
        v in 0L..0xFFFFL -> lePrefixed(0x31, v, 2)
        v in 0L..0xFFFFFFFFL -> lePrefixed(0x32, v, 4)
        else -> lePrefixed(0x33, v, 8)
    }

    private fun packString(s: String): ByteArray {
        val raw = s.encodeToByteArray()
        val len = raw.size
        val out = ByteArrayOutputStream(len + 5)
        when {
            len <= 0x20 -> out.write(0x40 + len)
            len <= 0xFF -> out.write(lePrefixed(0x61, len.toLong(), 1))
            len <= 0xFFFF -> out.write(lePrefixed(0x62, len.toLong(), 2))
            len <= 0xFFFFFF -> out.write(lePrefixed(0x63, len.toLong(), 3))
            else -> out.write(lePrefixed(0x64, len.toLong(), 4))
        }
        out.write(raw)
        return out.toByteArray()
    }

    private fun packBytes(raw: ByteArray): ByteArray {
        val len = raw.size
        val out = ByteArrayOutputStream(len + 9)
        when {
            len <= 0x20 -> out.write(0x70 + len)
            len <= 0xFF -> out.write(lePrefixed(0x91, len.toLong(), 1))
            len <= 0xFFFF -> out.write(lePrefixed(0x92, len.toLong(), 2))
            else -> out.write(lePrefixed(0x93, len.toLong(), 4))
        }
        out.write(raw)
        return out.toByteArray()
    }

    private fun lePrefixed(tag: Int, value: Long, byteCount: Int): ByteArray {
        val out = ByteArray(1 + byteCount)
        out[0] = tag.toByte()
        for (i in 0 until byteCount) {
            out[1 + i] = ((value ushr (8 * i)) and 0xFFL).toByte()
        }
        return out
    }

    private class UnpackCursor(
        val data: ByteArray,
        var pos: Int,
        val objectList: MutableList<Any?>,
    ) {
        fun readUByte(): Int {
            if (pos >= data.size) throw IllegalArgumentException("Unexpected EOF in OPACK stream")
            return data[pos++].toInt() and 0xFF
        }

        fun readBytes(n: Int): ByteArray {
            if (n < 0 || pos + n > data.size) throw IllegalArgumentException("Unexpected EOF reading $n OPACK bytes")
            val slice = data.copyOfRange(pos, pos + n)
            pos += n
            return slice
        }

        fun readLeLong(n: Int): Long {
            val raw = readBytes(n)
            var result = 0L
            for (i in 0 until n) result = result or ((raw[i].toLong() and 0xFFL) shl (8 * i))
            return result
        }
    }

    private fun unpackNode(c: UnpackCursor): Any? {
        val tag = c.readUByte()
        var addToTable = true
        val value: Any? = when {
            tag == 0x01 -> { addToTable = false; true }
            tag == 0x02 -> { addToTable = false; false }
            tag == 0x04 -> { addToTable = false; null }
            tag == 0x05 -> {
                val bb = ByteBuffer.wrap(c.readBytes(16)).order(ByteOrder.BIG_ENDIAN)
                UUID(bb.long, bb.long)
            }
            tag == 0x06 -> c.readLeLong(8)
            tag in 0x08..0x2F -> { addToTable = false; (tag - 8).toLong() }
            tag == 0x35 -> ByteBuffer.wrap(c.readBytes(4)).order(ByteOrder.LITTLE_ENDIAN).float.toDouble()
            tag == 0x36 -> ByteBuffer.wrap(c.readBytes(8)).order(ByteOrder.LITTLE_ENDIAN).double
            (tag and 0xF0) == 0x30 -> c.readLeLong(1 shl (tag and 0x0F))
            tag in 0x40..0x60 -> c.readBytes(tag - 0x40).decodeToString()
            tag in 0x61..0x64 -> c.readBytes(c.readLeLong(tag and 0x0F).toInt()).decodeToString()
            tag in 0x70..0x90 -> c.readBytes(tag - 0x70)
            tag in 0x91..0x94 -> c.readBytes(c.readLeLong(1 shl ((tag and 0x0F) - 1)).toInt())
            (tag and 0xF0) == 0xD0 -> {
                addToTable = false
                val count = tag and 0x0F
                val list = mutableListOf<Any?>()
                if (count == 0x0F) {
                    while (c.pos < c.data.size && (c.data[c.pos].toInt() and 0xFF) != 0x03) {
                        list.add(unpackNode(c))
                    }
                    c.readUByte()
                } else {
                    repeat(count) { list.add(unpackNode(c)) }
                }
                list
            }
            (tag and 0xF0) == 0xE0 -> {
                addToTable = false
                val count = tag and 0x0F
                val map = linkedMapOf<Any, Any?>()
                if (count == 0x0F) {
                    while (c.pos < c.data.size && (c.data[c.pos].toInt() and 0xFF) != 0x03) {
                        val k = unpackNode(c) ?: throw IllegalArgumentException("Null OPACK map key")
                        map[k] = unpackNode(c)
                    }
                    c.readUByte()
                } else {
                    repeat(count) {
                        val k = unpackNode(c) ?: throw IllegalArgumentException("Null OPACK map key")
                        map[k] = unpackNode(c)
                    }
                }
                map
            }
            tag in 0xA0..0xC0 -> { addToTable = false; c.objectList[tag - 0xA0] }
            tag in 0xC1..0xC4 -> { addToTable = false; c.objectList[c.readLeLong(tag - 0xC0).toInt()] }
            else -> throw IllegalArgumentException("Unsupported OPACK tag: 0x${tag.toString(16)}")
        }
        if (addToTable && !c.objectList.any { e ->
                if (e is ByteArray && value is ByteArray) e.contentEquals(value) else e == value
            }
        ) {
            c.objectList.add(value)
        }
        return value
    }
}

enum class TlvTag(val code: Int) {
    Method(0x00),
    Identifier(0x01),
    Salt(0x02),
    PublicKey(0x03),
    Proof(0x04),
    EncryptedData(0x05),
    SeqNo(0x06),
    Error(0x07),
    BackOff(0x08),
    Certificate(0x09),
    Signature(0x0A),
    Permissions(0x0B),
    FragmentData(0x0C),
    FragmentLast(0x0D),
    Name(0x11),
    Flags(0x13);

    companion object {
        fun fromCode(code: Int): TlvTag? = entries.firstOrNull { it.code == code }
    }
}

enum class TlvErrorCode(val code: Int) {
    Unknown(0x01),
    Authentication(0x02),
    BackOff(0x03),
    MaxPeers(0x04),
    MaxTries(0x05),
    Unavailable(0x06),
    Busy(0x07);

    companion object {
        fun fromCode(code: Int): TlvErrorCode = entries.firstOrNull { it.code == code } ?: Unknown
    }
}

object Tlv8Codec {
    fun read(data: ByteArray): Map<TlvTag, ByteArray> {
        val result = linkedMapOf<TlvTag, ByteArrayOutputStream>()
        var pos = 0
        while (pos < data.size) {
            if (pos + 2 > data.size) throw IllegalArgumentException("Truncated TLV8 header at $pos")
            val tagCode = data[pos].toInt() and 0xFF
            val len = data[pos + 1].toInt() and 0xFF
            pos += 2
            if (pos + len > data.size) throw IllegalArgumentException("Truncated TLV8 value at $pos")
            TlvTag.fromCode(tagCode)?.let { tag ->
                result.getOrPut(tag) { ByteArrayOutputStream() }.write(data, pos, len)
            }
            pos += len
        }
        return result.mapValues { it.value.toByteArray() }
    }

    fun write(items: Map<TlvTag, ByteArray>): ByteArray {
        val out = ByteArrayOutputStream()
        for ((tag, value) in items) {
            if (value.isEmpty()) {
                out.write(tag.code)
                out.write(0)
                continue
            }
            var offset = 0
            while (offset < value.size) {
                val chunk = minOf(255, value.size - offset)
                out.write(tag.code)
                out.write(chunk)
                out.write(value, offset, chunk)
                offset += chunk
            }
        }
        return out.toByteArray()
    }

    fun errorCode(tlv: Map<TlvTag, ByteArray>): TlvErrorCode? {
        val raw = tlv[TlvTag.Error] ?: return null
        return if (raw.isEmpty()) TlvErrorCode.Unknown else TlvErrorCode.fromCode(raw[0].toInt() and 0xFF)
    }
}
