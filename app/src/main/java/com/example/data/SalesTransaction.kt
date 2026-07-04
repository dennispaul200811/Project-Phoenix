package com.example.data

data class SalesTransaction(
    val orderId: String,
    val dateStr: String, // YYYY-MM-DD
    val customerId: String,
    val productId: String,
    val productName: String,
    val category: String,
    val subCategory: String,
    val quantitySold: Int,
    val unitCost: Double,
    val unitSellingPrice: Double,
    val paymentMethod: String
) {
    // Derived properties
    val grossRevenue: Double = quantitySold * unitSellingPrice
    val cogs: Double = quantitySold * unitCost
    val netProfit: Double = grossRevenue - cogs
}
