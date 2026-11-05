package ua.syt0r.kanji.core.pitch

/** Not implemented on iOS (not built here); the dictionary then stays empty and no accents show. */
actual fun gunzip(bytes: ByteArray): ByteArray = throw UnsupportedOperationException("gunzip on iOS")
