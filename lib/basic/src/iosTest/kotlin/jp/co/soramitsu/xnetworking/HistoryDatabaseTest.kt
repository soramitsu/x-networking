package jp.co.soramitsu.xnetworking

import co.touchlab.sqliter.DatabaseConfiguration
import com.squareup.sqldelight.drivers.native.NativeSqliteDriver
import com.squareup.sqldelight.drivers.native.wrapConnection
import jp.co.soramitsu.xnetworking.db.SoraHistoryDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryDatabaseTest {
    @Test
    fun historyCursorIsScopedToAccountAndNetwork() {
        val schema = SoraHistoryDatabase.Schema
        val driver = NativeSqliteDriver(
            DatabaseConfiguration(
                name = null,
                version = schema.version,
                inMemory = true,
                create = { connection -> wrapConnection(connection) { schema.create(it) } }
            )
        )
        try {
            val database = SoraHistoryDatabase(driver)
            // Anonymous in-memory SQLite databases are private to each connection.
            // Use one transaction so the reader sees the schema and row on the writer.
            database.transaction {
                val queries = database.soraHistoryDatabaseQueries
                queries.insertSignerInfo("alice", "test", 30L, 10L, "page-2", false)
                val row = queries.selectSignerInfo("alice", "test").executeAsOne()
                assertEquals("page-2", row.oldCursor)
                assertNull(queries.selectSignerInfo("alice", "other").executeAsOneOrNull())
                assertNull(queries.selectSignerInfo("bob", "test").executeAsOneOrNull())
            }
        } finally {
            driver.close()
        }
    }
}
