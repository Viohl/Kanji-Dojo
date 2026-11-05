package ua.syt0r.kanji.core.pitch

import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

actual fun gunzip(bytes: ByteArray): ByteArray {
    return GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
}
