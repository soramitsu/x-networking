package jp.co.soramitsu.xnetworking

import jp.co.soramitsu.xnetworking.basic.txhistory.client.mergePage
import jp.co.soramitsu.xnetworking.db.SignerInfo
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryCursorTest {
    @Test
    fun equalBlockTimesAdvanceOnlyTheRequestedContinuation() {
        val current = SignerInfo("alice", 30L, 10L, "page-2", false, "test")
        val next = current.copy(oldCursor = "page-3")
        assertEquals(next, current.mergePage(next, "page-2"))
        assertEquals(next, next.mergePage(current, ""))
        assertEquals(next, next.mergePage(current, "page-2"))
        val empty = current.copy(topTime = 0L, oldTime = 0L, oldCursor = null, endReached = true)
        assertEquals(next.copy(endReached = true, oldCursor = null), next.mergePage(empty, "page-3"))
    }
}
