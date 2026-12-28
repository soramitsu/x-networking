package jp.co.soramitsu.xnetworking.basic.txhistory

import jp.co.soramitsu.xnetworking.basic.dbengine.DatabaseDriverFactory
import jp.co.soramitsu.xnetworking.db.ExtrinsicParam
import jp.co.soramitsu.xnetworking.db.Extrinsics
import jp.co.soramitsu.xnetworking.db.SignerInfo
import jp.co.soramitsu.xnetworking.db.SoraHistoryDatabase

class HistoryDatabaseProvider(private val databaseDriverFactory: DatabaseDriverFactory) {
    internal fun provide(): HistoryDatabase {
        return HistoryDatabase(databaseDriverFactory)
    }
}

internal class HistoryDatabase(db: SoraHistoryDatabase) {
    constructor(factory: DatabaseDriverFactory) : this(SoraHistoryDatabase(factory.createDriver()))

    private val dbQuery = db.soraHistoryDatabaseQueries

    internal fun clearDatabase() {
        dbQuery.transaction {
            dbQuery.removeAllExtrinsicParams()
            dbQuery.removeAllExtrinsics()
            dbQuery.removeAllSignerInfo()
        }
    }

    internal fun clearAddressData(signAddress: String, networkName: String) {
        dbQuery.transaction {
            dbQuery.removeExtrinsicParams(signAddress, networkName)
            dbQuery.removeExtrinsics(signAddress, networkName)
            dbQuery.removeSignerInfo(signAddress, networkName)
        }
    }

    internal fun getTransfersAddress(query: String, networkName: String): List<String> {
        return dbQuery.selectTransfersPeers(networkName, query).executeAsList()
    }

    internal fun getSignerInfo(signAddress: String, networkName: String): SignerInfo =
        dbQuery.selectSignerInfo(signAddress, networkName).executeAsOneOrNull() ?: SignerInfo(
            signAddress,
            0,
            0,
            null,
            false,
            networkName,
        )

    internal fun insertSignerInfo(info: SignerInfo) = dbQuery.insertSignerInfoFull(info)

    internal fun getExtrinsics(
        signAddress: String,
        networkName: String,
        offset: Long,
        count: Int
    ): List<Extrinsics> {
        return dbQuery.selectExtrinsicsPaged(signAddress, networkName, count.toLong(), offset)
            .executeAsList()
    }

    internal fun getExtrinsic(
        signAddress: String,
        networkName: String,
        txHash: String
    ): Extrinsics? {
        return dbQuery.selectExtrinsic(txHash, signAddress, networkName).executeAsOneOrNull()
    }

    internal fun getExtrinsicParams(extrinsic: Extrinsics): List<ExtrinsicParam> {
        return dbQuery.selectExtrinsicParams(extrinsic.txHash, extrinsic.signAddress, extrinsic.networkName).executeAsList()
    }

    internal fun getExtrinsicNested(extrinsic: Extrinsics): List<Extrinsics> {
        return dbQuery.selectExtrinsicsNested(extrinsic.txHash, extrinsic.signAddress, extrinsic.networkName).executeAsList()
    }

    internal fun insertExtrinsics(
        signAddress: String,
        networkName: String,
        response: TxHistoryInfo,
    ): SignerInfo {
        dbQuery.transaction {
            response.items.forEach { historyResponseItem ->
                val time = historyResponseItem.timestamp.toLong()
                // SQLite drivers may have foreign key cascades disabled. Drop stale fields and batch members explicitly.
                dbQuery.removeTransactionParams(signAddress, networkName, historyResponseItem.id)
                dbQuery.removeNestedExtrinsics(signAddress, networkName, historyResponseItem.id)
                dbQuery.insertExtrinsic(
                    txHash = historyResponseItem.id,
                    signAddress = signAddress,
                    networkName = networkName,
                    blockHash = historyResponseItem.blockHash,
                    module = historyResponseItem.module,
                    method = historyResponseItem.method,
                    timestamp = time,
                    networkFee = historyResponseItem.networkFee,
                    success = historyResponseItem.success,
                    batch = historyResponseItem.nestedData != null,
                    parentHash = null,
                )
                if (historyResponseItem.data != null) {
                    historyResponseItem.data.forEach {
                        dbQuery.insertExtrinsicParam(
                            historyResponseItem.id,
                            it.paramName,
                            it.paramValue,
                            signAddress,
                            networkName,
                        )
                    }
                }
                if (historyResponseItem.nestedData != null) {
                    historyResponseItem.nestedData.forEach { itemNested ->
                        val hash = itemNested.hash
                        dbQuery.insertExtrinsic(
                            txHash = hash,
                            signAddress = signAddress,
                            networkName = networkName,
                            blockHash = historyResponseItem.blockHash,
                            module = itemNested.module,
                            method = itemNested.method,
                            timestamp = time,
                            networkFee = "",
                            success = historyResponseItem.success,
                            batch = false,
                            parentHash = historyResponseItem.id
                        )
                        itemNested.data.forEach { nested ->
                            dbQuery.insertExtrinsicParam(
                                hash,
                                nested.paramName,
                                nested.paramValue,
                                signAddress,
                                networkName,
                            )
                        }
                    }
                }
            }
        }
        return SignerInfo(
            signAddress = signAddress,
            networkName = networkName,
            topTime = response.items.firstOrNull()?.timestamp?.toLong() ?: 0,
            oldTime = response.items.lastOrNull()?.timestamp?.toLong() ?: 0,
            oldCursor = response.endCursor,
            endReached = response.endReached,
        )
    }
}
