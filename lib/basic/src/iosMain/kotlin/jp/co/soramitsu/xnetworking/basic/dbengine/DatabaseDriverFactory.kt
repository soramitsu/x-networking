package jp.co.soramitsu.xnetworking.basic.dbengine

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver
import jp.co.soramitsu.xnetworking.db.SoraHistoryDatabase

actual class DatabaseDriverFactory {
    actual fun createDriver(): SqlDriver {
        return NativeSqliteDriver(SoraHistoryDatabase.Schema, "historyDatabase.db")
    }
}
