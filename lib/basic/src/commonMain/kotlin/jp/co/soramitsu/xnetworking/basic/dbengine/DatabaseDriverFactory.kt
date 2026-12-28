package jp.co.soramitsu.xnetworking.basic.dbengine

import app.cash.sqldelight.db.SqlDriver

expect class DatabaseDriverFactory {
    fun createDriver(): SqlDriver
}
