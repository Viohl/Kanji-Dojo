package ua.syt0r.kanji.core.user_data.database.migration

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.SqlDriver
import kotlinx.coroutines.runBlocking

actual fun SqlDriver.migrationScope(block: suspend () -> Unit) {
    // Through a Transacter so the driver's transaction ends properly. A manual COMMIT leaves the
    // driver thinking one is still open, which breaks any upgrade that runs more than one hook.
    object : TransacterImpl(this) {}.transaction {
        runBlocking { block() }
    }
}
