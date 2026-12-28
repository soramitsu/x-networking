package jp.co.soramitsu.xnetworking.basic.dbengine

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import app.cash.sqldelight.db.SqlDriver
import jp.co.soramitsu.xnetworking.db.SoraHistoryDatabase

actual class DatabaseDriverFactory(private val context: Context) {
    actual fun createDriver(): SqlDriver {
        return AndroidSqliteDriver(SoraHistoryDatabase.Schema, context, "historyDatabase.db")
    }
}
