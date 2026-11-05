package ua.syt0r.kanji.core.pitch

/** Decompresses gzip data; used for the bundled pitch accent dictionary. */
expect fun gunzip(bytes: ByteArray): ByteArray
