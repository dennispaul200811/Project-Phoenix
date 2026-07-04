package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.*

sealed interface UiState {
    object Loading : UiState
    data class Success(val message: String) : UiState
    data class Error(val exceptionMessage: String) : UiState
}

class BiDashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // Master transactions loaded
    private val _masterTransactions = MutableStateFlow<List<SalesTransaction>>(emptyList())
    val masterTransactions: StateFlow<List<SalesTransaction>> = _masterTransactions.asStateFlow()

    // Filtered transactions
    private val _filteredTransactions = MutableStateFlow<List<SalesTransaction>>(emptyList())
    val filteredTransactions: StateFlow<List<SalesTransaction>> = _filteredTransactions.asStateFlow()

    // Filtering controls
    private val _categories = MutableStateFlow<Set<String>>(emptySet())
    val categories: StateFlow<Set<String>> = _categories.asStateFlow()

    private val _paymentMethods = MutableStateFlow<Set<String>>(emptySet())
    val paymentMethods: StateFlow<Set<String>> = _paymentMethods.asStateFlow()

    private val _subCategories = MutableStateFlow<Set<String>>(emptySet())
    val subCategories: StateFlow<Set<String>> = _subCategories.asStateFlow()

    private val _selectedCategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedCategories: StateFlow<Set<String>> = _selectedCategories.asStateFlow()

    private val _selectedPaymentMethods = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaymentMethods: StateFlow<Set<String>> = _selectedPaymentMethods.asStateFlow()

    private val _selectedSubCategories = MutableStateFlow<Set<String>>(emptySet())
    val selectedSubCategories: StateFlow<Set<String>> = _selectedSubCategories.asStateFlow()

    // Advanced slide/search filters
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _minQuantity = MutableStateFlow(0)
    val minQuantity: StateFlow<Int> = _minQuantity.asStateFlow()

    private val _minRevenue = MutableStateFlow(0.0)
    val minRevenue: StateFlow<Double> = _minRevenue.asStateFlow()

    private val _maxRevenue = MutableStateFlow(Double.MAX_VALUE)
    val maxRevenue: StateFlow<Double> = _maxRevenue.asStateFlow()

    private val _startDate = MutableStateFlow<Date?>(null)
    val startDate: StateFlow<Date?> = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Date?>(null)
    val endDate: StateFlow<Date?> = _endDate.asStateFlow()

    private val _minAvailableDate = MutableStateFlow<Date?>(null)
    val minAvailableDate: StateFlow<Date?> = _minAvailableDate.asStateFlow()

    private val _maxAvailableDate = MutableStateFlow<Date?>(null)
    val maxAvailableDate: StateFlow<Date?> = _maxAvailableDate.asStateFlow()

    // Analytics state
    private val _financials = MutableStateFlow(FinancialMetrics(0.0, 0.0, 0.0, 0.0))
    val financials: StateFlow<FinancialMetrics> = _financials.asStateFlow()

    private val _cohorts = MutableStateFlow(CohortMetrics(0.0, 0.0, 0.0, 0.0, 0))
    val cohorts: StateFlow<CohortMetrics> = _cohorts.asStateFlow()

    private val _productVelocities = MutableStateFlow<List<ProductVelocity>>(emptyList())
    val productVelocities: StateFlow<List<ProductVelocity>> = _productVelocities.asStateFlow()

    private val _deadStockAlerts = MutableStateFlow<List<DeadStockAlert>>(emptyList())
    val deadStockAlerts: StateFlow<List<DeadStockAlert>> = _deadStockAlerts.asStateFlow()

    private val _anomalies = MutableStateFlow<List<SalesAnomaly>>(emptyList())
    val anomalies: StateFlow<List<SalesAnomaly>> = _anomalies.asStateFlow()

    private val _forecastPoints = MutableStateFlow<List<ForecastPoint>>(emptyList())
    val forecastPoints: StateFlow<List<ForecastPoint>> = _forecastPoints.asStateFlow()

    private val _uiState = MutableStateFlow<UiState>(UiState.Loading)
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        loadDefaultAsset()
    }

    /**
     * Load CSV from local assets.
     */
    fun loadDefaultAsset() {
        _uiState.value = UiState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val assetManager = getApplication<Application>().assets
                val inputStream = assetManager.open("enterprise_sales_data.csv")
                val reader = BufferedReader(InputStreamReader(inputStream))
                val csvContent = reader.use { it.readText() }
                
                parseAndInitialize(csvContent, "Loaded enterprise_sales_data.csv automatically.")
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Failed to load default assets: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Load CSV directly from an input stream (e.g. from local device storage)
     */
    fun loadCsvFromInputStream(inputStream: java.io.InputStream) {
        _uiState.value = UiState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val reader = BufferedReader(InputStreamReader(inputStream))
                val csvContent = reader.use { it.readText() }
                if (!csvContent.contains("Order_ID", ignoreCase = true)) {
                    _uiState.value = UiState.Error("Invalid file format. Column headers must contain Order_ID.")
                    return@launch
                }
                parseAndInitialize(csvContent, "Dataset imported from device storage successfully!")
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Failed to load file: ${e.localizedMessage}")
            }
        }
    }

    /**
     * Parse raw CSV text and initialize states.
     */
    fun loadCustomCsv(csvContent: String) {
        _uiState.value = UiState.Loading
        viewModelScope.launch(Dispatchers.IO) {
            try {
                if (!csvContent.contains("Order_ID", ignoreCase = true)) {
                    _uiState.value = UiState.Error("Invalid CSV format. Header row must contain Order_ID.")
                    return@launch
                }
                parseAndInitialize(csvContent, "Imported custom sales dataset successfully!")
            } catch (e: Exception) {
                _uiState.value = UiState.Error("Failed to parse custom CSV: ${e.localizedMessage}")
            }
        }
    }

    private fun parseAndInitialize(csvText: String, successMessage: String) {
        val parsedList = SalesDataProcessor.parseCsv(csvText)
        if (parsedList.isEmpty()) {
            _uiState.value = UiState.Error("Parsed dataset is empty or invalid.")
            return
        }

        _masterTransactions.value = parsedList

        // Derive filters
        val uniqueCats = parsedList.map { it.category }.filter { it.isNotEmpty() }.toSet()
        val uniquePayments = parsedList.map { it.paymentMethod }.filter { it.isNotEmpty() }.toSet()
        val uniqueSubCats = parsedList.map { it.subCategory }.filter { it.isNotEmpty() }.toSet()

        _categories.value = uniqueCats
        _paymentMethods.value = uniquePayments
        _subCategories.value = uniqueSubCats

        // Default all active
        _selectedCategories.value = uniqueCats
        _selectedPaymentMethods.value = uniquePayments
        _selectedSubCategories.value = uniqueSubCats

        // Reset search & advanced sliders
        _searchQuery.value = ""
        _minQuantity.value = 0
        _minRevenue.value = 0.0
        _maxRevenue.value = Double.MAX_VALUE

        // Derive date range
        val dateObjects = parsedList.mapNotNull {
            try { dateFormat.parse(it.dateStr) } catch (e: Exception) { null }
        }

        if (dateObjects.isNotEmpty()) {
            val minDate = dateObjects.minOrNull()
            val maxDate = dateObjects.maxOrNull()
            _minAvailableDate.value = minDate
            _maxAvailableDate.value = maxDate
            _startDate.value = minDate
            _endDate.value = maxDate
        } else {
            _minAvailableDate.value = null
            _maxAvailableDate.value = null
            _startDate.value = null
            _endDate.value = null
        }

        // Apply filters
        recomputeAnalytics()
        _uiState.value = UiState.Success(successMessage)
    }

    /**
     * Update Category filters
     */
    fun toggleCategoryFilter(category: String) {
        val current = _selectedCategories.value.toMutableSet()
        if (current.contains(category)) {
            current.remove(category)
        } else {
            current.add(category)
        }
        _selectedCategories.value = current
        recomputeAnalytics()
    }

    fun selectAllCategories() {
        _selectedCategories.value = _categories.value
        recomputeAnalytics()
    }

    fun clearAllCategories() {
        _selectedCategories.value = emptySet()
        recomputeAnalytics()
    }

    /**
     * Update Payment channels filters
     */
    fun togglePaymentFilter(payment: String) {
        val current = _selectedPaymentMethods.value.toMutableSet()
        if (current.contains(payment)) {
            current.remove(payment)
        } else {
            current.add(payment)
        }
        _selectedPaymentMethods.value = current
        recomputeAnalytics()
    }

    fun selectAllPayments() {
        _selectedPaymentMethods.value = _paymentMethods.value
        recomputeAnalytics()
    }

    fun clearAllPayments() {
        _selectedPaymentMethods.value = emptySet()
        recomputeAnalytics()
    }

    /**
     * Date filters
     */
    fun setDateRange(start: Date?, end: Date?) {
        _startDate.value = start
        _endDate.value = end
        recomputeAnalytics()
    }

    fun resetDateRange() {
        _startDate.value = _minAvailableDate.value
        _endDate.value = _maxAvailableDate.value
        recomputeAnalytics()
    }

    /**
     * Sub-category and advanced filters
     */
    fun toggleSubCategoryFilter(subCategory: String) {
        val current = _selectedSubCategories.value.toMutableSet()
        if (current.contains(subCategory)) {
            current.remove(subCategory)
        } else {
            current.add(subCategory)
        }
        _selectedSubCategories.value = current
        recomputeAnalytics()
    }

    fun selectAllSubCategories() {
        _selectedSubCategories.value = _subCategories.value
        recomputeAnalytics()
    }

    fun clearAllSubCategories() {
        _selectedSubCategories.value = emptySet()
        recomputeAnalytics()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
        recomputeAnalytics()
    }

    fun setMinQuantity(minQty: Int) {
        _minQuantity.value = minQty
        recomputeAnalytics()
    }

    fun setRevenueRange(minRev: Double, maxRev: Double) {
        _minRevenue.value = minRev
        _maxRevenue.value = maxRev
        recomputeAnalytics()
    }

    /**
     * Interactive File/Transaction Editing (CRUD Operations)
     */
    fun addTransaction(transaction: SalesTransaction) {
        val current = _masterTransactions.value.toMutableList()
        current.add(0, transaction) // Add to top for instant feedback
        _masterTransactions.value = current
        updateAvailableFilterValues(current)
        recomputeAnalytics()
    }

    fun updateTransaction(updated: SalesTransaction) {
        val current = _masterTransactions.value.map {
            if (it.orderId == updated.orderId) updated else it
        }
        _masterTransactions.value = current
        updateAvailableFilterValues(current)
        recomputeAnalytics()
    }

    fun deleteTransaction(orderId: String) {
        val current = _masterTransactions.value.filter { it.orderId != orderId }
        _masterTransactions.value = current
        updateAvailableFilterValues(current)
        recomputeAnalytics()
    }

    private fun updateAvailableFilterValues(transactions: List<SalesTransaction>) {
        val uniqueCats = transactions.map { it.category }.filter { it.isNotEmpty() }.toSet()
        val uniquePayments = transactions.map { it.paymentMethod }.filter { it.isNotEmpty() }.toSet()
        val uniqueSubCats = transactions.map { it.subCategory }.filter { it.isNotEmpty() }.toSet()
        
        _categories.value = uniqueCats
        _paymentMethods.value = uniquePayments
        _subCategories.value = uniqueSubCats
    }

    /**
     * Recomputes all statistical modeling on the filtered list.
     */
    private fun recomputeAnalytics() {
        var filtered = SalesDataProcessor.filterData(
            transactions = _masterTransactions.value,
            startDate = _startDate.value,
            endDate = _endDate.value,
            categories = _selectedCategories.value,
            paymentMethods = _selectedPaymentMethods.value
        )

        // Apply Sub-Category filter
        val subCats = _selectedSubCategories.value
        if (subCats.isNotEmpty() && subCats.size < _subCategories.value.size) {
            filtered = filtered.filter { subCats.contains(it.subCategory) }
        } else if (subCats.isEmpty()) {
            filtered = emptyList()
        }

        // Apply Search Query
        val query = _searchQuery.value.trim().lowercase()
        if (query.isNotEmpty()) {
            filtered = filtered.filter {
                it.orderId.lowercase().contains(query) ||
                it.customerId.lowercase().contains(query) ||
                it.productId.lowercase().contains(query) ||
                it.productName.lowercase().contains(query) ||
                it.category.lowercase().contains(query) ||
                it.subCategory.lowercase().contains(query)
            }
        }

        // Apply Quantity Filter
        val minQty = _minQuantity.value
        if (minQty > 0) {
            filtered = filtered.filter { it.quantitySold >= minQty }
        }

        // Apply Revenue/Sales Limit filter
        val minRev = _minRevenue.value
        val maxRev = _maxRevenue.value
        if (minRev > 0.0 || maxRev < Double.MAX_VALUE) {
            filtered = filtered.filter { it.grossRevenue in minRev..maxRev }
        }

        _filteredTransactions.value = filtered

        _financials.value = SalesDataProcessor.calculateFinancials(filtered)
        _cohorts.value = SalesDataProcessor.calculateCohorts(filtered)

        val (velList, deadList) = SalesDataProcessor.calculateInventoryOptimization(filtered)
        _productVelocities.value = velList
        _deadStockAlerts.value = deadList

        _anomalies.value = SalesDataProcessor.detectAnomalies(filtered)
        _forecastPoints.value = SalesDataProcessor.forecastSales(filtered, 7)
    }

    /**
     * Generates a fully compliant CSV export payload.
     */
    fun generateExportCsvString(): String {
        val list = _filteredTransactions.value
        val sb = java.lang.StringBuilder()
        sb.append("Order_ID,Date,Customer_ID,Product_ID,Product_Name,Category,Sub_Category,Quantity_Sold,Unit_Cost,Unit_Selling_Price,Payment_Method,Gross_Revenue,COGS,Net_Profit\n")
        for (item in list) {
            sb.append("${escapeCsv(item.orderId)},")
            sb.append("${escapeCsv(item.dateStr)},")
            sb.append("${escapeCsv(item.customerId)},")
            sb.append("${escapeCsv(item.productId)},")
            sb.append("${escapeCsv(item.productName)},")
            sb.append("${escapeCsv(item.category)},")
            sb.append("${escapeCsv(item.subCategory)},")
            sb.append("${item.quantitySold},")
            sb.append("${item.unitCost},")
            sb.append("${item.unitSellingPrice},")
            sb.append("${escapeCsv(item.paymentMethod)},")
            sb.append("${item.grossRevenue},")
            sb.append("${item.cogs},")
            sb.append("${item.netProfit}\n")
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\""
        }
        return value
    }
}
