package jp.co.soramitsu.xnetworking

import app.cash.sqldelight.driver.native.inMemoryDriver
import jp.co.soramitsu.xnetworking.basic.txhistory.HistoryDatabase
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryInfo
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryItem
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryItemNested
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryItemParam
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
            queries.insertSignerInfoFull(row.copy(networkName = "other", oldCursor = "other-page"))
            assertEquals(row, queries.selectSignerInfo("alice", "test").executeAsOne())
            assertEquals("other-page", queries.selectSignerInfo("alice", "other").executeAsOne().oldCursor)
            assertNull(queries.selectSignerInfo("bob", "test").executeAsOneOrNull())
        } finally {
            driver.close()
        }
    }

    @Test
    fun sharedTransferHasIndependentBatchMembersAndParameters() {
        val driver = inMemoryDriver(SoraHistoryDatabase.Schema)
        try {
            val history = HistoryDatabase(SoraHistoryDatabase(driver))
            fun save(account: String, network: String, peer: String, batch: Boolean = true) {
                val params = listOf(TxHistoryItemParam("to", peer))
                val child = TxHistoryItemNested("assets", "transfer", "child", params)
                val tx = TxHistoryItem(
                    id = "same", blockHash = "block", module = "assets", method = "transfer",
                    timestamp = "42", networkFee = "1", success = true,
                    data = if (batch) null else params,
                    nestedData = if (batch) listOf(child) else null,
                )
                history.insertExtrinsics(account, network, TxHistoryInfo(null, true, listOf(tx)))
            }
            fun read(account: String, network: String): String {
                val parent = history.getExtrinsics(account, network, 0L, 10).single()
                val children = history.getExtrinsicNested(parent)
                val row = if (parent.batch) children.single() else {
                    assertEquals(0, children.size)
                    parent
                }
                return history.getExtrinsicParams(row).single().paramValue
            }

            save("alice", "test", "bob")
            save("bob", "test", "alice")
            save("alice", "other", "carol")
            assertEquals("bob", read("alice", "test"))
            assertEquals("alice", read("bob", "test"))
            assertEquals("carol", read("alice", "other"))
            save("alice", "test", "dan", batch = false)
            assertEquals("dan", read("alice", "test"))
            assertEquals(setOf("alice", "dan"), history.getTransfersAddress("", "test").toSet())
            history.clearAddressData("alice", "test")
            assertNull(history.getExtrinsic("alice", "test", "same"))
            assertEquals("alice", read("bob", "test"))
            assertEquals("carol", read("alice", "other"))
            history.clearDatabase()
            assertEquals(emptyList(), history.getTransfersAddress("", "test"))
            assertEquals(emptyList(), history.getTransfersAddress("", "other"))
        } finally {
            driver.close()
        }
    }
}
