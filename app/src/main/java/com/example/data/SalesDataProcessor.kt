package com.example.data

import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.sqrt

// Models for analytics output
data class FinancialMetrics(
    val grossRevenue: Double,
    val cogs: Double,
    val netProfit: Double,
    val profitMargin: Double
)

data class CohortMetrics(
    val retentionRate: Double,
    val avgOrderValue: Double,
    val purchaseFrequency: Double,
    val clvProxy: Double,
    val uniqueCustomersCount: Int
)

data class ProductVelocity(
    val productId: String,
    val productName: String,
    val category: String,
    val totalQtySold: Int,
    val txnCount: Int,
    val totalProfit: Double,
    val rank: Int = 1
)

data class DeadStockAlert(
    val productId: String,
    val productName: String,
    val category: String,
    val quantitySold: Int,
    val pctContribution: Double,
    val riskLevel: String // CRITICAL or WARNING
)

data class SalesAnomaly(
    val dateStr: String,
    val revenue: Double,
    val type: String, // SPIKE or DIP
    val deviation: Double,
    val description: String
)

data class ForecastPoint(
    val dateStr: String,
    val forecastedRevenue: Double
)

object SalesDataProcessor {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    /**
     * Highly robust CSV line parser that handles commas, quotes and trims values.
     */
    fun parseCsv(csvText: String): List<SalesTransaction> {
        val transactions = mutableListOf<SalesTransaction>()
        val lines = csvText.lineSequence().toList()
        if (lines.isEmpty()) return emptyList()

        // Check if there is a header
        val hasHeader = lines.firstOrNull()?.contains("Order_ID", ignoreCase = true) == true
        val dataLines = if (hasHeader) lines.drop(1) else lines

        for (line in dataLines) {
            if (line.trim().isEmpty()) continue
            try {
                val parts = parseCsvLine(line)
                if (parts.size < 11) continue

                val orderId = parts[0].trim()
                val dateStr = parts[1].trim()
                val customerId = parts[2].trim()
                val productId = parts[3].trim()
                val productName = parts[4].trim()
                val category = parts[5].trim()
                val subCategory = parts[6].trim()
                val quantitySold = parts[7].trim().toIntOrNull() ?: 0
                val unitCost = parts[8].trim().toDoubleOrNull() ?: 0.0
                val unitSellingPrice = parts[9].trim().toDoubleOrNull() ?: 0.0
                val paymentMethod = parts[10].trim()

                if (orderId.isNotEmpty() && dateStr.isNotEmpty()) {
                    transactions.add(
                        SalesTransaction(
                            orderId = orderId,
                            dateStr = dateStr,
                            customerId = customerId,
                            productId = productId,
                            productName = productName,
                            category = category,
                            subCategory = subCategory,
                            quantitySold = quantitySold,
                            unitCost = unitCost,
                            unitSellingPrice = unitSellingPrice,
                            paymentMethod = paymentMethod
                        )
                    )
                }
            } catch (e: Exception) {
                // Squelch single row parsing error to prevent crashing full load
            }
        }
        return transactions
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        var curVal = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '\"') {
                    if (i + 1 < line.length && line[i + 1] == '\"') {
                        curVal.append('\"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    curVal.append(ch)
                }
            } else {
                if (ch == '\"') {
                    inQuotes = true
                } else if (ch == ',') {
                    result.add(curVal.toString())
                    curVal = StringBuilder()
                } else {
                    curVal.append(ch)
                }
            }
            i++
        }
        result.add(curVal.toString())
        return result
    }

    /**
     * Filter transaction list dynamically.
     */
    fun filterData(
        transactions: List<SalesTransaction>,
        startDate: Date?,
        endDate: Date?,
        categories: Set<String>?,
        paymentMethods: Set<String>?
    ): List<SalesTransaction> {
        return transactions.filter { tx ->
            val txDate = try { dateFormat.parse(tx.dateStr) } catch (e: Exception) { null }
            val matchesStart = startDate == null || txDate == null || !txDate.before(startDate)
            val matchesEnd = endDate == null || txDate == null || !txDate.after(endDate)
            val matchesCategory = categories.isNullOrEmpty() || categories.contains(tx.category)
            val matchesPayment = paymentMethods.isNullOrEmpty() || paymentMethods.contains(tx.paymentMethod)

            matchesStart && matchesEnd && matchesCategory && matchesPayment
        }.sortedBy { it.dateStr }
    }

    /**
     * Metric Framework 1: Core Financials
     */
    fun calculateFinancials(transactions: List<SalesTransaction>): FinancialMetrics {
        if (transactions.isEmpty()) return FinancialMetrics(0.0, 0.0, 0.0, 0.0)

        val grossRevenue = transactions.sumOf { it.grossRevenue }
        val cogs = transactions.sumOf { it.cogs }
        val netProfit = transactions.sumOf { it.netProfit }
        val profitMargin = if (grossRevenue > 0) (netProfit / grossRevenue) * 100.0 else 0.0

        return FinancialMetrics(grossRevenue, cogs, netProfit, profitMargin)
    }

    /**
     * Metric Framework 2: Cohorts & Customer Behavior
     */
    fun calculateCohorts(transactions: List<SalesTransaction>): CohortMetrics {
        if (transactions.isEmpty()) return CohortMetrics(0.0, 0.0, 0.0, 0.0, 0)

        val uniqueCustomers = transactions.map { it.customerId }.distinct()
        val uniqueCustCount = uniqueCustomers.size
        if (uniqueCustCount == 0) return CohortMetrics(0.0, 0.0, 0.0, 0.0, 0)

        // Customer transaction groups
        val ordersPerCustomer = transactions.groupBy { it.customerId }
            .mapValues { entry -> entry.value.map { it.orderId }.distinct().size }
        
        val returningCustomers = ordersPerCustomer.values.count { it >= 2 }
        val retentionRate = (returningCustomers.toDouble() / uniqueCustCount) * 100.0

        // Average Order Value
        val totalOrders = transactions.map { it.orderId }.distinct().size
        val grossRevenue = transactions.sumOf { it.grossRevenue }
        val avgOrderValue = if (totalOrders > 0) grossRevenue / totalOrders else 0.0

        // Purchase Frequency
        val purchaseFrequency = if (uniqueCustCount > 0) totalOrders.toDouble() / uniqueCustCount else 0.0

        // CLV Proxy
        val clvProxy = avgOrderValue * purchaseFrequency

        return CohortMetrics(retentionRate, avgOrderValue, purchaseFrequency, clvProxy, uniqueCustCount)
    }

    /**
     * Metric Framework 3: Inventory Velocity & Dead Stock Alerts
     */
    fun calculateInventoryOptimization(transactions: List<SalesTransaction>): Pair<List<ProductVelocity>, List<DeadStockAlert>> {
        if (transactions.isEmpty()) return Pair(emptyList(), emptyList())

        val totalQtySoldAll = transactions.sumOf { it.quantitySold }

        // Group by product
        val rawVelocities = transactions.groupBy { it.productId }.map { (prodId, txList) ->
            val firstTx = txList.first()
            val totalQty = txList.sumOf { it.quantitySold }
            val txnCount = txList.map { it.orderId }.distinct().size
            val totalProfit = txList.sumOf { it.netProfit }

            ProductVelocity(
                productId = prodId,
                productName = firstTx.productName,
                category = firstTx.category,
                totalQtySold = totalQty,
                txnCount = txnCount,
                totalProfit = totalProfit
            )
        }.sortedByDescending { it.totalQtySold }

        val rankedVelocities = rawVelocities.mapIndexed { idx, velocity ->
            velocity.copy(rank = idx + 1)
        }

        val deadStockAlerts = mutableListOf<DeadStockAlert>()
        for (vel in rankedVelocities) {
            val contributionPct = if (totalQtySoldAll > 0) (vel.totalQtySold.toDouble() / totalQtySoldAll) * 100.0 else 0.0
            if (contributionPct < 2.5 || vel.totalQtySold <= 3) {
                val riskLevel = if (vel.totalQtySold <= 2) "CRITICAL" else "WARNING"
                deadStockAlerts.add(
                    DeadStockAlert(
                        productId = vel.productId,
                        productName = vel.productName,
                        category = vel.category,
                        quantitySold = vel.totalQtySold,
                        pctContribution = contributionPct,
                        riskLevel = riskLevel
                    )
                )
            }
        }

        return Pair(rankedVelocities, deadStockAlerts)
    }

    /**
     * Metric Framework 4: Anomaly Detection (Standard Deviation boundary)
     */
    fun detectAnomalies(transactions: List<SalesTransaction>): List<SalesAnomaly> {
        if (transactions.isEmpty()) return emptyList()

        val dailySales = transactions.groupBy { it.dateStr }
            .mapValues { entry -> entry.value.sumOf { it.grossRevenue } }
            .toList()
            .sortedBy { it.first }

        if (dailySales.size < 3) return emptyList()

        val revenues = dailySales.map { it.second }
        val mean = revenues.average()
        val variance = revenues.map { (it - mean) * (it - mean) }.average()
        val stdDev = if (variance > 0) sqrt(variance) else 1e-5

        val upperLimit = mean + (1.8 * stdDev)
        val lowerLimit = mean - (1.8 * stdDev)

        val anomalies = mutableListOf<SalesAnomaly>()
        for ((dateStr, rev) in dailySales) {
            if (rev > upperLimit) {
                val deviation = (rev - mean) / stdDev
                anomalies.add(
                    SalesAnomaly(
                        dateStr = dateStr,
                        revenue = rev,
                        type = "SPIKE (Unusually High Sales)",
                        deviation = deviation,
                        description = "Daily sales of \$${String.format(Locale.US, "%,.2f", rev)} is significantly above typical average of \$${String.format(Locale.US, "%,.2f", mean)}."
                    )
                )
            } else if (rev < lowerLimit && rev > 0.0) {
                val deviation = (mean - rev) / stdDev
                anomalies.add(
                    SalesAnomaly(
                        dateStr = dateStr,
                        revenue = rev,
                        type = "DIP (Suspiciously Low Sales)",
                        deviation = deviation,
                        description = "Daily sales of \$${String.format(Locale.US, "%,.2f", rev)} represents a severe dip compared to daily average."
                    )
                )
            }
        }
        return anomalies
    }

    /**
     * Metric Framework 5: OLS Linear Regression for 7-Day sales forecasting
     */
    fun forecastSales(transactions: List<SalesTransaction>, daysToForecast: Int = 7): List<ForecastPoint> {
        if (transactions.isEmpty()) return emptyList()

        val dailyMap = transactions.groupBy { it.dateStr }
            .mapValues { entry -> entry.value.sumOf { it.grossRevenue } }

        if (dailyMap.size < 2) return emptyList()

        val sortedDays = dailyMap.toList().sortedBy { it.first }
        val n = sortedDays.size

        // Let's model days as index values 0 to n-1 to prevent giant numbers from EpochMillis
        val xSum = (0 until n).sum().toDouble()
        val ySum = sortedDays.sumOf { it.second }

        var xxSum = 0.0
        var xySum = 0.0
        for (i in 0 until n) {
            xxSum += i.toDouble() * i.toDouble()
            xySum += i.toDouble() * sortedDays[i].second
        }

        // m = (n * xy - x * y) / (n * xx - x^2)
        val denominator = (n * xxSum) - (xSum * xSum)
        val m = if (denominator != 0.0) {
            ((n * xySum) - (xSum * ySum)) / denominator
        } else {
            0.0
        }

        // c = (y - m * x) / n
        val c = (ySum - (m * xSum)) / n

        // Forecast days starting from index n onwards
        val lastDateStr = sortedDays.last().first
        val lastDate = try { dateFormat.parse(lastDateStr) } catch (e: Exception) { Date() } ?: Date()

        val forecastPoints = mutableListOf<ForecastPoint>()
        val calendar = Calendar.getInstance()
        calendar.time = lastDate

        for (step in 1..daysToForecast) {
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            val projectedX = (n - 1) + step
            val projectedRev = m * projectedX + c
            val safeRev = if (projectedRev < 0.0) 0.0 else projectedRev

            forecastPoints.add(
                ForecastPoint(
                    dateStr = dateFormat.format(calendar.time),
                    forecastedRevenue = safeRev
                )
            )
        }

        return forecastPoints
    }
}
