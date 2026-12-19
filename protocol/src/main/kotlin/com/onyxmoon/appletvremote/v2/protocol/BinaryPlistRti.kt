package com.onyxmoon.appletvremote.v2.protocol

import com.dd.plist.BinaryPropertyListWriter
import com.dd.plist.NSArray
import com.dd.plist.NSData
import com.dd.plist.NSDictionary
import com.dd.plist.NSNumber
import com.dd.plist.NSObject
import com.dd.plist.NSString
import com.dd.plist.PropertyListParser
import com.dd.plist.UID

data class RtiSessionState(val sessionUuid: ByteArray, val currentText: String) {
    override fun equals(other: Any?): Boolean =
        other is RtiSessionState && sessionUuid.contentEquals(other.sessionUuid) && currentText == other.currentText
    override fun hashCode(): Int = 31 * sessionUuid.contentHashCode() + currentText.hashCode()
}

data class RtiTextOperation(
    val sessionUuid: ByteArray,
    val insertionText: String?,
    val textToAssert: String?,
    val deletionCount: Int = 0,
)

/**
 * Apple RTI (Remote Text Input) NSKeyedArchiver binary plist builder & reader (`bplist00`),
 * supporting text insertion, backspace deletion (`deletionCount`), and full clear (`textToAssert`).
 */
object BinaryPlistRti {
    private fun uid(index: Int): UID = UID("uid$index", byteArrayOf(index.toByte()))

    fun buildInsertTextPayload(sessionUuid: ByteArray, text: String): ByteArray {
        val objects = NSArray(
            NSString("\$null"),
            NSDictionary().apply {
                put("keyboardOutput", uid(2))
                put("\$class", uid(7))
                put("targetSessionUUID", uid(5))
            },
            NSDictionary().apply {
                put("insertionText", uid(3))
                put("\$class", uid(4))
            },
            NSString(text),
            classDict("TIKeyboardOutput", "NSObject"),
            NSDictionary().apply {
                put("NS.uuidbytes", NSData(sessionUuid))
                put("\$class", uid(6))
            },
            classDict("NSUUID", "NSObject"),
            classDict("RTITextOperations", "NSObject"),
        )
        return encodeArchive("RTIKeyedArchiver", NSDictionary().apply { put("textOperations", uid(1)) }, objects)
    }

    fun buildDeleteBackwardPayload(sessionUuid: ByteArray, count: Int = 1): ByteArray {
        val safeCount = count.coerceAtLeast(1)
        val objects = NSArray(
            NSString("\$null"),
            NSDictionary().apply {
                put("keyboardOutput", uid(2))
                put("\$class", uid(7))
                put("targetSessionUUID", uid(5))
            },
            NSDictionary().apply {
                put("deletionCount", uid(3))
                put("\$class", uid(4))
            },
            NSNumber(safeCount),
            classDict("TIKeyboardOutput", "NSObject"),
            NSDictionary().apply {
                put("NS.uuidbytes", NSData(sessionUuid))
                put("\$class", uid(6))
            },
            classDict("NSUUID", "NSObject"),
            classDict("RTITextOperations", "NSObject"),
        )
        return encodeArchive("RTIKeyedArchiver", NSDictionary().apply { put("textOperations", uid(1)) }, objects)
    }

    fun buildClearTextPayload(sessionUuid: ByteArray): ByteArray {
        val objects = NSArray(
            NSString("\$null"),
            NSDictionary().apply {
                put("\$class", uid(7))
                put("targetSessionUUID", uid(5))
                put("keyboardOutput", uid(2))
                put("textToAssert", uid(4))
            },
            NSDictionary().apply { put("\$class", uid(3)) },
            classDict("TIKeyboardOutput", "NSObject"),
            NSString(""),
            NSDictionary().apply {
                put("NS.uuidbytes", NSData(sessionUuid))
                put("\$class", uid(6))
            },
            classDict("NSUUID", "NSObject"),
            classDict("RTITextOperations", "NSObject"),
        )
        return encodeArchive("RTIKeyedArchiver", NSDictionary().apply { put("textOperations", uid(1)) }, objects)
    }

    fun buildSessionStatePayload(sessionUuid: ByteArray, currentText: String): ByteArray {
        val objects = NSArray(
            NSString("\$null"),
            NSData(sessionUuid),
            NSDictionary().apply { put("docSt", uid(3)) },
            NSDictionary().apply { put("contextBeforeInput", uid(4)) },
            NSString(currentText),
        )
        val top = NSDictionary().apply {
            put("sessionUUID", uid(1))
            put("documentState", uid(2))
        }
        return encodeArchive("NSKeyedArchiver", top, objects)
    }

    fun parseSessionState(bplist: ByteArray): RtiSessionState {
        val root = PropertyListParser.parse(bplist) as NSDictionary
        val objects = (root["\$objects"] as NSArray).array
        val top = root["\$top"] as NSDictionary
        val uuidObj = resolvePath(top, objects, "sessionUUID")
        val uuidBytes = when (uuidObj) {
            is NSData -> uuidObj.bytes()
            is NSDictionary -> (resolve(uuidObj["NS.uuidbytes"], objects) as? NSData)?.bytes()
            else -> null
        } ?: throw IllegalArgumentException("Missing sessionUUID in RTI state")
        val text = (resolvePath(top, objects, "documentState", "docSt", "contextBeforeInput") as? NSString)?.content ?: ""
        return RtiSessionState(uuidBytes, text)
    }

    fun parseTextOperations(bplist: ByteArray): RtiTextOperation {
        val root = PropertyListParser.parse(bplist) as NSDictionary
        val objects = (root["\$objects"] as NSArray).array
        val top = root["\$top"] as NSDictionary
        val uuidObj = resolvePath(top, objects, "textOperations", "targetSessionUUID", "NS.uuidbytes") as? NSData
            ?: throw IllegalArgumentException("Missing targetSessionUUID in RTI operations")
        val insertion = (resolvePath(top, objects, "textOperations", "keyboardOutput", "insertionText") as? NSString)?.content
        val delCount = (resolvePath(top, objects, "textOperations", "keyboardOutput", "deletionCount") as? NSNumber)?.intValue() ?: 0
        val assertText = (resolvePath(top, objects, "textOperations", "textToAssert") as? NSString)?.content
        return RtiTextOperation(uuidObj.bytes(), insertion, assertText, delCount)
    }

    private fun classDict(vararg names: String): NSDictionary = NSDictionary().apply {
        put("\$classname", NSString(names.first()))
        put("\$classes", NSArray(*names.map { NSString(it) }.toTypedArray()))
    }

    private fun encodeArchive(archiver: String, top: NSDictionary, objects: NSArray): ByteArray {
        val archive = NSDictionary().apply {
            put("\$version", NSNumber(100000))
            put("\$archiver", NSString(archiver))
            put("\$top", top)
            put("\$objects", objects)
        }
        return BinaryPropertyListWriter.writeToArray(archive)
    }

    private fun resolvePath(start: NSDictionary, objects: Array<NSObject>, vararg keys: String): NSObject? {
        var cur: NSObject? = start
        for (k in keys) {
            val dict = resolve(cur, objects) as? NSDictionary ?: return null
            cur = resolve(dict[k], objects)
        }
        return cur
    }

    private fun resolve(obj: NSObject?, objects: Array<NSObject>): NSObject? {
        if (obj is UID) {
            var idx = 0
            for (b in obj.bytes) idx = (idx shl 8) or (b.toInt() and 0xFF)
            return objects.getOrNull(idx)
        }
        return obj
    }
}
