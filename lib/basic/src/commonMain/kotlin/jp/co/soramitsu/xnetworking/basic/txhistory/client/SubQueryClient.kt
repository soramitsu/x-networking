package jp.co.soramitsu.xnetworking.basic.txhistory.client

import io.ktor.http.*
import jp.co.soramitsu.xnetworking.db.Extrinsics
import jp.co.soramitsu.xnetworking.db.SignerInfo
import jp.co.soramitsu.xnetworking.basic.networkclient.SoramitsuNetworkClient
import jp.co.soramitsu.xnetworking.basic.networkclient.SoramitsuNetworkException
import jp.co.soramitsu.xnetworking.basic.txhistory.HistoryDatabaseProvider
import jp.co.soramitsu.xnetworking.basic.txhistory.HistoryMapper
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryInfo
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryItem
import jp.co.soramitsu.xnetworking.basic.txhistory.TxHistoryResult
import jp.co.soramitsu.xnetworking.basic.txhistory.subquery.graphqlrequest.SubQueryRequest
import jp.co.soramitsu.xnetworking.basic.txhistory.subquery.graphqlrequest.txHistoryGraphQLVariables
import kotlinx.serialization.DeserializationStrategy
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.max
import kotlin.math.min

class SubQueryClient<T, R> constructor(
    private val networkClient: SoramitsuNetworkClient,
    private val pageSize: Int,
    private val deserializationStrategy: DeserializationStrategy<T>,
    private val jsonToHistoryInfo: (T, String) -> TxHistoryInfo,
    private val historyInfoToResult: (TxHistoryItem) -> R,
    private val historyRequest: String,
    historyDatabaseProvider: HistoryDatabaseProvider
) {
    private val historyDatabase = historyDatabaseProvider.provide()

    fun clearAllData() {
        historyDatabase.clearDatabase()
    }

    fun clearData(address: String, networkName: String) {
        historyDatabase.clearAddressData(address, networkName)
    }

    fun getTransactionPeers(query: String, networkName: String): List<String> =
        historyDatabase.getTransfersAddress(query, networkName)

    fun getTransactionHistoryCached(
        address: String,
        networkName: String,
        count: Int,
        filter: ((R) -> Boolean)? = null,
    ): List<R> {
        var offset: Long = 0
        val result = mutableListOf<R>()
        do {
            val extrinsics = historyDatabase.getExtrinsics(address, networkName, offset, count)
            offset += extrinsics.size
            val info = buildResultHistoryInfo(true, extrinsics)
            val mapped = info.items.map(historyInfoToResult)
            val itemsFiltered = if (filter != null) mapped.filter {
                filter.invoke(it)
            } else mapped
            result.addAll(itemsFiltered)
        } while (result.size < count && extrinsics.isNotEmpty())
        return result
    }

    fun getTransactionCached(
        address: String,
        networkName: String,
        txHash: String,
    ): TxHistoryInfo {
        val extrinsic = historyDatabase.getExtrinsic(address, networkName, txHash)
        return buildResultHistoryInfo(
            true,
            if (extrinsic == null) emptyList() else listOf(extrinsic)
        )
    }

    @Throws(
        CancellationException::class,
        IllegalArgumentException::class
    )
    suspend fun getTransactionHistoryPaged(
        address: String,
        networkName: String,
        page: Long,
        url: String,
        filter: ((R) -> Boolean)? = null
    ): TxHistoryResult<R> {
        require(page >= 1) { "Page value must >= 1" }
        var error = if (page == 1L) {
            try {
                loadInfo(address = address, networkName = networkName, url = url)
                null
            } catch (t: SoramitsuNetworkException) {
                t.m
            }
        } else {
            null
        }
        var curPage = page
        val list = mutableListOf<R>()
        var endCursor: String? = null
        var endReached = false
        while (true) {
            val info = try {
                getHistoryInfo(curPage, address, networkName, url)
            } catch (t: SoramitsuNetworkException) {
                error = t.m
                null
            } ?: break
            endCursor = info.endCursor
            endReached = info.endReached
            val itemsMapped = info.items.map(historyInfoToResult)
            val itemsFiltered = if (filter != null) itemsMapped.filter {
                filter.invoke(it)
            } else itemsMapped
            list.addAll(itemsFiltered)
            if (list.size >= pageSize || info.endReached) {
                break
            } else {
                curPage++
            }
        }
        return TxHistoryResult(
            endCursor = endCursor,
            endReached = endReached,
            page = curPage,
            items = list,
            errorMessage = error,
        )
    }

    @Throws(SoramitsuNetworkException::class, CancellationException::class)
    private suspend fun getHistoryInfo(
        page: Long,
        address: String,
        networkName: String,
        url: String,
    ): TxHistoryInfo {
        var dbOffset = (page - 1) * pageSize
        val extrinsics = historyDatabase.getExtrinsics(address, networkName, dbOffset, pageSize)
        dbOffset += extrinsics.size
        return if (extrinsics.size.toLong() >= pageSize) {
            buildResultHistoryInfo(false, extrinsics)
        } else {
            val signer = historyDatabase.getSignerInfo(address, networkName)
            if (signer.endReached) {
                buildResultHistoryInfo(true, extrinsics)
            } else {
                val updated = loadInfo(signer.oldCursor.orEmpty(), address, networkName, url)
                val moreCount = pageSize - extrinsics.size
                val moreExtrinsics =
                    historyDatabase.getExtrinsics(address, networkName, dbOffset, moreCount)
                buildResultHistoryInfo(updated.endReached, extrinsics + moreExtrinsics)
            }
        }
    }

    @Throws(SoramitsuNetworkException::class, CancellationException::class)
    private suspend fun loadInfo(cursor: String = "", address: String, networkName: String, url: String): SignerInfo {
        val request = SubQueryRequest(
            query = historyRequest,
            variables = txHistoryGraphQLVariables(
                countRemote = pageSize,
                myAddress = address,
                cursor = cursor,
            )
        )
        val response = networkClient.createRequest<String>(
            url,
            HttpMethod.Post,
            request,
            ContentType.Application.Json
        )
        val decoded = networkClient.json.decodeFromString(deserializationStrategy, response)
        val infoDecoded = jsonToHistoryInfo.invoke(decoded, address)
        if (!infoDecoded.endReached && (infoDecoded.endCursor.isNullOrBlank() || infoDecoded.endCursor == cursor)) {
            throw SoramitsuNetworkException("History cursor did not advance", null, "Invalid page info")
        }
        val info = historyDatabase.insertExtrinsics(address, networkName, infoDecoded)
        val updated = historyDatabase.getSignerInfo(address, networkName).mergePage(info, cursor)
        historyDatabase.insertSignerInfo(updated)
        return updated
    }

    private fun buildResultHistoryInfo(
        endReached: Boolean,
        extrinsics: List<Extrinsics>
    ): TxHistoryInfo {
        val mapped = extrinsics.map { extrinsic ->
            if (extrinsic.batch.not()) {
                val params = historyDatabase.getExtrinsicParams(extrinsic)
                HistoryMapper.mapParams(extrinsic, params)
            } else {
                val nestedExtrinsics = historyDatabase.getExtrinsicNested(extrinsic)
                val nestedMapped = nestedExtrinsics.map {
                    val nestedParams = historyDatabase.getExtrinsicParams(it)
                    HistoryMapper.mapItemNested(it, nestedParams)
                }
                HistoryMapper.mapItems(extrinsic, nestedMapped)
            }
        }
        return TxHistoryInfo("", endReached, mapped)
    }
}

// Several transfers can share a block timestamp. A continuation advances by cursor,
// whereas a refresh of page one must preserve the deepest cached page.
internal fun SignerInfo.mergePage(page: SignerInfo, requestedCursor: String): SignerInfo {
    val continuation = requestedCursor.isNotEmpty() && requestedCursor == oldCursor
    val advance = continuation || oldCursor.isNullOrEmpty() || page.endReached ||
        (page.oldTime > 0 && page.oldTime < oldTime)
    return copy(
        topTime = max(page.topTime, topTime),
        oldTime = when {
            oldTime == 0L -> page.oldTime
            page.oldTime == 0L -> oldTime
            else -> min(page.oldTime, oldTime)
        },
        endReached = page.endReached || endReached,
        oldCursor = if (advance) page.oldCursor else oldCursor,
    )
}
