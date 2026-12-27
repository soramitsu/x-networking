package jp.co.soramitsu.xnetworking

import app.cash.sqldelight.driver.native.inMemoryDriver
import jp.co.soramitsu.xnetworking.db.SoraHistoryDatabase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HistoryDatabaseTest {
    @Test
    fun historyCursorIsScopedToAccountAndNetwork() {
        val driver = inMemoryDriver(SoraHistoryDatabase.Schema)
        try {
            val queries = SoraHistoryDatabase(driver).soraHistoryDatabaseQueries
            queries.insertSignerInfo("alice", "test", 30L, 10L, "page-2", false)
            val row = queries.selectSignerInfo("alice", "test").executeAsOne()
            assertEquals("page-2", row.oldCursor)
            assertNull(queries.selectSignerInfo("alice", "other").executeAsOneOrNull())
            assertNull(queries.selectSignerInfo("bob", "test").executeAsOneOrNull())
        } finally {
            driver.close()
        }
    }
}
