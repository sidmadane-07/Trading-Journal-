package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AssetCategory
import com.example.model.CalculationMode
import com.example.model.Trade
import com.example.model.TradeDirection
import com.example.model.TradeOutcome
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class TradeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun tradesCollection(uid: String) =
        db.collection("users").document(uid).collection("trades")

    fun observeTrades(userId: String): Flow<List<Trade>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user does not match requested journal user." }
        val path = "users/$uid/trades"
        emitAll(
            tradesCollection(uid)
                .orderBy("tradeDateEpochMs", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Trade::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Creates a new trade with a deterministic client-supplied ID so retries or double-taps
     * never create duplicate trade entries.
     */
    suspend fun createTrade(trade: Trade, clientTradeId: String = generateTradeId()): Result<String> {
        val safeId = sanitizeTradeId(clientTradeId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trades/$safeId"
        return try {
            val uid = requireUserId()
            validateTradeBounds(trade)
            val docRef = tradesCollection(uid).document(safeId)
            docPath = docRef.path

            val payload = buildCreatePayload(uid, trade)
            docRef.set(payload).await()
            Result.success(safeId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Partial update preserving immutable userId and createdAt fields.
     */
    suspend fun updateTrade(tradeId: String, trade: Trade): Result<Unit> {
        val safeId = sanitizeTradeId(tradeId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trades/$safeId"
        return try {
            val uid = requireUserId()
            require(safeId.isNotBlank()) { "Trade ID must not be blank for update." }
            validateTradeBounds(trade)
            val docRef = tradesCollection(uid).document(safeId)
            docPath = docRef.path

            val payload = buildUpdatePayload(trade)
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTrade(tradeId: String): Result<Unit> {
        val safeId = sanitizeTradeId(tradeId)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trades/$safeId"
        return try {
            val uid = requireUserId()
            require(safeId.isNotBlank()) { "Trade ID must not be blank for delete." }
            val docRef = tradesCollection(uid).document(safeId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Imports trades from a JSON backup, deduplicating against existing IDs so no duplicates are created.
     */
    suspend fun importTradesFromJson(jsonString: String, existingIds: Set<String>): Result<Int> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/trades"
        return try {
            val uid = requireUserId()
            val parsedTrades = BackupSerializer.fromJson(jsonString)
            var importedCount = 0
            for ((backupId, trade) in parsedTrades) {
                val safeId = sanitizeTradeId(backupId.ifBlank { generateTradeId() })
                if (safeId in existingIds) continue
                validateTradeBounds(trade)
                val docRef = tradesCollection(uid).document(safeId)
                docPath = docRef.path
                docRef.set(buildCreatePayload(uid, trade)).await()
                importedCount++
            }
            Result.success(importedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun buildCreatePayload(uid: String, trade: Trade): Map<String, Any> {
        val rawMap = mutableMapOf<String, Any?>(
            "userId" to uid,
            "tradeDateEpochMs" to trade.tradeDateEpochMs,
            "assetSymbol" to trade.assetSymbol.trim().uppercase().take(24),
            "assetCategory" to AssetCategory.safeValueOf(trade.assetCategory).name,
            "direction" to TradeDirection.safeValueOf(trade.direction).name,
            "entryPrice" to trade.entryPrice,
            "exitPrice" to trade.exitPrice,
            "stopLoss" to trade.stopLoss,
            "takeProfit" to trade.takeProfit,
            "positionSize" to trade.positionSize,
            "contractMultiplier" to trade.contractMultiplier,
            "instrumentSpec" to trade.instrumentSpec.ifBlank { "Standard" }.take(80),
            "calculationMode" to CalculationMode.safeValueOf(trade.calculationMode).name,
            "quoteCurrency" to trade.quoteCurrency.ifBlank { "USD" }.take(12),
            "outcome" to TradeOutcome.safeValueOf(trade.outcome).name,
            "durationMinutes" to trade.durationMinutes.coerceIn(0L, 5_256_000L),
            "priceDifference" to trade.priceDifference,
            "riskDistance" to trade.riskDistance,
            "riskRewardRatio" to trade.riskRewardRatio.coerceAtLeast(0.0),
            "grossProfitLoss" to trade.grossProfitLoss,
            "monetaryPnlAvailable" to trade.monetaryPnlAvailable,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return rawMap.filterValues { it != null } as Map<String, Any>
    }

    private fun buildUpdatePayload(trade: Trade): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "tradeDateEpochMs" to trade.tradeDateEpochMs,
            "assetSymbol" to trade.assetSymbol.trim().uppercase().take(24),
            "assetCategory" to AssetCategory.safeValueOf(trade.assetCategory).name,
            "direction" to TradeDirection.safeValueOf(trade.direction).name,
            "entryPrice" to trade.entryPrice,
            "exitPrice" to trade.exitPrice,
            "stopLoss" to trade.stopLoss,
            "takeProfit" to (trade.takeProfit ?: FieldValue.delete()),
            "positionSize" to trade.positionSize,
            "contractMultiplier" to trade.contractMultiplier,
            "instrumentSpec" to trade.instrumentSpec.ifBlank { "Standard" }.take(80),
            "calculationMode" to CalculationMode.safeValueOf(trade.calculationMode).name,
            "quoteCurrency" to trade.quoteCurrency.ifBlank { "USD" }.take(12),
            "outcome" to TradeOutcome.safeValueOf(trade.outcome).name,
            "durationMinutes" to trade.durationMinutes.coerceIn(0L, 5_256_000L),
            "priceDifference" to trade.priceDifference,
            "riskDistance" to trade.riskDistance,
            "riskRewardRatio" to trade.riskRewardRatio.coerceAtLeast(0.0),
            "grossProfitLoss" to trade.grossProfitLoss,
            "monetaryPnlAvailable" to trade.monetaryPnlAvailable,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return payload
    }

    private fun validateTradeBounds(trade: Trade) {
        require(trade.assetSymbol.trim().length in 1..24) { "Invalid asset symbol." }
        require(trade.entryPrice > 0.0 && trade.exitPrice > 0.0 && trade.stopLoss > 0.0) {
            "Entry, Exit, and Stop-Loss prices must be positive."
        }
        require(trade.positionSize > 0.0) { "Position size must be positive." }
        require(trade.riskDistance > 0.0) { "Risk distance must be greater than zero." }
        require(trade.takeProfit == null || trade.takeProfit > 0.0) {
            "Take-Profit must be positive if set."
        }
        require(trade.tradeDateEpochMs in 946684800000L..4102444800000L) {
            "Trade date out of valid range."
        }
    }

    companion object {
        fun generateTradeId(): String =
            "trd_${UUID.randomUUID().toString().replace("-", "").take(20)}"

        fun sanitizeTradeId(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(120)
    }
}

object BackupSerializer {
    fun toJson(trades: List<Trade>): String {
        val root = JSONObject()
        root.put("app", "GOLD EDGE")
        root.put("schemaVersion", 1)
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        val arr = JSONArray()
        for (trade in trades) {
            val obj = JSONObject().apply {
                put("id", trade.id)
                put("tradeDateEpochMs", trade.tradeDateEpochMs)
                put("assetSymbol", trade.assetSymbol)
                put("assetCategory", trade.assetCategory)
                put("direction", trade.direction)
                put("entryPrice", trade.entryPrice)
                put("exitPrice", trade.exitPrice)
                put("stopLoss", trade.stopLoss)
                if (trade.takeProfit != null) put("takeProfit", trade.takeProfit)
                put("positionSize", trade.positionSize)
                put("contractMultiplier", trade.contractMultiplier)
                put("instrumentSpec", trade.instrumentSpec)
                put("calculationMode", trade.calculationMode)
                put("quoteCurrency", trade.quoteCurrency)
                put("outcome", trade.outcome)
                put("durationMinutes", trade.durationMinutes)
                put("priceDifference", trade.priceDifference)
                put("riskDistance", trade.riskDistance)
                put("riskRewardRatio", trade.riskRewardRatio)
                put("grossProfitLoss", trade.grossProfitLoss)
                put("monetaryPnlAvailable", trade.monetaryPnlAvailable)
            }
            arr.put(obj)
        }
        root.put("trades", arr)
        return root.toString(2)
    }

    fun fromJson(jsonString: String): List<Pair<String, Trade>> {
        val root = JSONObject(jsonString)
        val arr = root.getJSONArray("trades")
        val results = mutableListOf<Pair<String, Trade>>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optString("id", TradeRepository.generateTradeId())
            val takeProfit = if (obj.has("takeProfit") && !obj.isNull("takeProfit")) {
                obj.getDouble("takeProfit")
            } else null
            val trade = Trade(
                tradeDateEpochMs = obj.getLong("tradeDateEpochMs"),
                assetSymbol = obj.getString("assetSymbol"),
                assetCategory = obj.optString("assetCategory", AssetCategory.CUSTOM.name),
                direction = obj.getString("direction"),
                entryPrice = obj.getDouble("entryPrice"),
                exitPrice = obj.getDouble("exitPrice"),
                stopLoss = obj.getDouble("stopLoss"),
                takeProfit = takeProfit,
                positionSize = obj.getDouble("positionSize"),
                contractMultiplier = obj.optDouble("contractMultiplier", 0.0),
                instrumentSpec = obj.optString("instrumentSpec", "Standard"),
                calculationMode = obj.optString("calculationMode", CalculationMode.PRICE_MOVEMENT_ONLY.name),
                quoteCurrency = obj.optString("quoteCurrency", "USD"),
                outcome = obj.optString("outcome", TradeOutcome.BREAKEVEN.name),
                durationMinutes = obj.optLong("durationMinutes", 0L),
                priceDifference = obj.optDouble("priceDifference", 0.0),
                riskDistance = obj.getDouble("riskDistance"),
                riskRewardRatio = obj.optDouble("riskRewardRatio", 0.0),
                grossProfitLoss = obj.optDouble("grossProfitLoss", 0.0),
                monetaryPnlAvailable = obj.optBoolean("monetaryPnlAvailable", false)
            )
            results.add(id to trade)
        }
        return results
    }
}
