@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BiDashboardScreen(
    viewModel: BiDashboardViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    // View State flows
    val uiState by viewModel.uiState.collectAsState()
    val filteredTransactions by viewModel.filteredTransactions.collectAsState()
    val financials by viewModel.financials.collectAsState()
    val cohorts by viewModel.cohorts.collectAsState()
    val productVelocities by viewModel.productVelocities.collectAsState()
    val deadStockAlerts by viewModel.deadStockAlerts.collectAsState()
    val anomalies by viewModel.anomalies.collectAsState()
    val forecastPoints by viewModel.forecastPoints.collectAsState()

    // Filters flows
    val categories by viewModel.categories.collectAsState()
    val paymentMethods by viewModel.paymentMethods.collectAsState()
    val subCategories by viewModel.subCategories.collectAsState()
    val selectedCategories by viewModel.selectedCategories.collectAsState()
    val selectedPaymentMethods by viewModel.selectedPaymentMethods.collectAsState()
    val selectedSubCategories by viewModel.selectedSubCategories.collectAsState()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val minQuantity by viewModel.minQuantity.collectAsState()
    val minRevenue by viewModel.minRevenue.collectAsState()
    val maxRevenue by viewModel.maxRevenue.collectAsState()

    val startDate by viewModel.startDate.collectAsState()
    val endDate by viewModel.endDate.collectAsState()
    val minAvailableDate by viewModel.minAvailableDate.collectAsState()
    val maxAvailableDate by viewModel.maxAvailableDate.collectAsState()

    // Dialog and picker states
    var showImportDialog by varRemember { mutableStateOf(false) }
    var showFiltersDrawer by varRemember { mutableStateOf(false) }
    var viewLedgerExpanded by varRemember { mutableStateOf(false) }

    var showEditDialog by varRemember { mutableStateOf(false) }
    var selectedEditTransaction by varRemember { mutableStateOf<SalesTransaction?>(null) }
    var showAddDialog by varRemember { mutableStateOf(false) }

    // Chart toggle (0: Trends, 1: Category Stacked, 2: Payment Share, 3: Cumulative Area, 4: Scatter Elasticity)
    var activeChartTab by varRemember { mutableStateOf(0) }

    // Direct Device File Picker Launcher
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            try {
                val inputStream = context.contentResolver.openInputStream(it)
                if (inputStream != null) {
                    viewModel.loadCsvFromInputStream(inputStream)
                    Toast.makeText(context, "Dataset loaded successfully!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not open selected file.", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Error importing file: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    // Visual theme styling colors (Cosmic / Luxury Dark)
    val backgroundBg = Color(0xFF0F111A)
    val cardBg = Color(0xFF171923)
    val dividerColor = Color(0xFF2D3748)
    val neonTeal = Color(0xFF00FFD0)
    val coralRed = Color(0xFFFF6B6B)
    val textMuted = Color(0xFFA0AEC0)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Assessment,
                                contentDescription = "BI Icon",
                                tint = neonTeal,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Enterprise BI Engine",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 20.sp
                            )
                        }
                        Text(
                            "Real-Time Advanced Sales Analytics",
                            color = textMuted,
                            fontSize = 12.sp,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showFiltersDrawer = true },
                        modifier = Modifier.testTag("filter_button")
                    ) {
                        BadgedBox(badge = {
                            val activeFiltersCount = (if (selectedCategories.size < categories.size) 1 else 0) +
                                    (if (selectedPaymentMethods.size < paymentMethods.size) 1 else 0)
                            if (activeFiltersCount > 0) {
                                Badge { Text(activeFiltersCount.toString()) }
                            }
                        }) {
                            Icon(Icons.Default.FilterList, contentDescription = "Filters", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.testTag("import_button")
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Import CSV Data", tint = neonTeal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = cardBg,
                    titleContentColor = Color.White
                )
            )
        },
        containerColor = backgroundBg,
        modifier = modifier.testTag("bi_dashboard_scaffold")
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (val state = uiState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = neonTeal)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Loading analytics ledger...", color = Color.White)
                        }
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = cardBg),
                            border = BorderStroke(1.dp, coralRed),
                            modifier = Modifier.fillMaxWidth().wrapContentHeight()
                        ) {
                            Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Error, contentDescription = "Error", tint = coralRed, modifier = Modifier.size(48.dp))
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Analytics Error", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(state.exceptionMessage, color = textMuted, textAlign = TextAlign.Center)
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { viewModel.loadDefaultAsset() },
                                    colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black)
                                ) {
                                    Text("Restore Default Dataset")
                                }
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    // Success View
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Success Toast Message display bar
                        item {
                            Surface(
                                color = cardBg,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Active Data", tint = neonTeal, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = state.message,
                                        color = Color.White,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Spacer(modifier = Modifier.weight(1f))
                                    Text(
                                        text = "${filteredTransactions.size} rows active",
                                        color = textMuted,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                        }

                        // Date Range Banner info
                        item {
                            val startLabel = startDate?.let { sdf.format(it) } ?: "Beginning"
                            val endLabel = endDate?.let { sdf.format(it) } ?: "End"
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Filtered Period: $startLabel to $endLabel",
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                TextButton(
                                    onClick = { viewModel.resetDateRange() },
                                    colors = ButtonDefaults.textButtonColors(contentColor = neonTeal)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = "Reset Date", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Reset Filters")
                                }
                            }
                        }

                        // ROW 1: Executive KPI Metrics
                        item {
                            Column {
                                Text(
                                    "💼 EXECUTIVE PERFORMANCE INDICATORS",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = neonTeal,
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        KpiCard(
                                            title = "Gross Revenue",
                                            value = "\$${String.format(Locale.US, "%,.2f", financials.grossRevenue)}",
                                            delta = "+18.2% vs baseline",
                                            isPositive = true,
                                            icon = Icons.Default.MonetizationOn,
                                            accentColor = neonTeal
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        KpiCard(
                                            title = "Net Profit",
                                            value = "\$${String.format(Locale.US, "%,.2f", financials.netProfit)}",
                                            delta = "+22.4% vs baseline",
                                            isPositive = true,
                                            icon = Icons.Default.TrendingUp,
                                            accentColor = Color(0xFF4CAF50)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        KpiCard(
                                            title = "Profit Margin %",
                                            value = "${String.format(Locale.US, "%.1f", financials.profitMargin)}%",
                                            delta = "+3.5% delta margin",
                                            isPositive = true,
                                            icon = Icons.Default.Percent,
                                            accentColor = Color(0xFFFFB300)
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        KpiCard(
                                            title = "Active Customers",
                                            value = "${cohorts.uniqueCustomersCount} Buyers",
                                            delta = "Standard baseline met",
                                            isPositive = true,
                                            icon = Icons.Default.PeopleOutline,
                                            accentColor = Color(0xFF03A9F4)
                                        )
                                    }
                                }
                            }
                        }

                        // ROW 2: Interactive Visual Analytics Charts
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "📊 MICROSOFT POWER BI VISUALIZATION PANELS",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = neonTeal,
                                    letterSpacing = 1.sp
                                )
                                
                                // Power BI Style Horizontal Tab selector with scroll
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(8.dp))
                                        .padding(6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        "Sales Trends" to Icons.Default.ShowChart,
                                        "Stacked Columns" to Icons.Default.BarChart,
                                        "Donut Share" to Icons.Default.DonutLarge,
                                        "Cumulative Area" to Icons.Default.Layers,
                                        "Scatter Elasticity" to Icons.Default.BlurOn,
                                        "Top Products" to Icons.Default.StarBorder
                                    ).forEachIndexed { index, (label, icon) ->
                                        val isSelected = activeChartTab == index
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { activeChartTab = index },
                                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = neonTeal,
                                                selectedLabelColor = Color.Black,
                                                selectedLeadingIconColor = Color.Black,
                                                containerColor = Color.Transparent,
                                                labelColor = Color.White,
                                                iconColor = Color.White
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = isSelected,
                                                borderColor = dividerColor,
                                                selectedBorderColor = neonTeal,
                                                borderWidth = 1.dp,
                                                selectedBorderWidth = 1.dp
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Selected Visual Card container
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(1.dp, dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    when (activeChartTab) {
                                        0 -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column {
                                                    Text(
                                                        "Daily Revenue/Profit Trends",
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        fontSize = 15.sp
                                                    )
                                                    Text(
                                                        "Aggregate revenue & net profits with 7-day OLS forecasting projections",
                                                        color = textMuted,
                                                        fontSize = 11.sp
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Box(modifier = Modifier.size(8.dp).background(neonTeal, CircleShape))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Sales", color = Color.White, fontSize = 10.sp)
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Box(modifier = Modifier.size(8.dp).background(coralRed, CircleShape))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("7D Forecast", color = Color.White, fontSize = 10.sp)
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(16.dp))
                                            TrendLineChart(
                                                filteredTransactions = filteredTransactions,
                                                forecastPoints = forecastPoints,
                                                lineColor = neonTeal,
                                                profitLineColor = textMuted,
                                                forecastColor = coralRed
                                            )
                                        }
                                        1 -> {
                                            Column {
                                                Text(
                                                    "Category Revenue Stacked Columns",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    "Vertical columns split dynamically by Net Profit (Teal) vs COGS Cost (Coral Red)",
                                                    color = textMuted,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                CategoryRevenueColumnChart(
                                                    transactions = filteredTransactions,
                                                    accentColor = neonTeal
                                                )
                                            }
                                        }
                                        2 -> {
                                            Column {
                                                Text(
                                                    "Payment Method Shares",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    "Breakdown of aggregate customer purchase channels",
                                                    color = textMuted,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                PaymentDonutChart(filteredTransactions = filteredTransactions)
                                            }
                                        }
                                        3 -> {
                                            Column {
                                                Text(
                                                    "Cumulative Revenue Over Time",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    "Area chart highlighting cumulative business turnover velocity",
                                                    color = textMuted,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                CumulativeAreaChart(
                                                    filteredTransactions = filteredTransactions,
                                                    areaColor = Color(0xFF03A9F4)
                                                )
                                            }
                                        }
                                        4 -> {
                                            Column {
                                                Text(
                                                    "Product Elasticity Matrix",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    "Scatter plot correlating Unit Selling Price (X) vs Volume Sold (Y) across products",
                                                    color = textMuted,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                ProductScatterPlotChart(
                                                    velocities = productVelocities,
                                                    transactions = filteredTransactions,
                                                    accentColor = neonTeal
                                                )
                                            }
                                        }
                                        5 -> {
                                            Column {
                                                Text(
                                                    "Top 10 Products by Net Profit",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 15.sp
                                                )
                                                Text(
                                                    "Individual product items ranked dynamically by net profit output",
                                                    color = textMuted,
                                                    fontSize = 11.sp
                                                )
                                                Spacer(modifier = Modifier.height(16.dp))
                                                ProductProfitBarChart(velocities = productVelocities.take(10), accentColor = neonTeal)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ROW 3: Advanced Data Scientist Insights & Warnings
                        item {
                            Text(
                                "🧠 ADVANCED DATA SCIENCE AUDITING & INSIGHTS",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = neonTeal,
                                letterSpacing = 1.sp
                            )
                        }

                        // Insights: Alerts & Advisories
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                // Cohort Analysis strategic advice
                                CohortAdvisoryCard(cohorts = cohorts, adviceColor = neonTeal, cardBg = cardBg)

                                // Operational anomalies
                                if (anomalies.isNotEmpty()) {
                                    anomalies.forEach { anomaly ->
                                        AnomalyAlertCard(anomaly = anomaly, alertColor = coralRed, cardBg = cardBg)
                                    }
                                } else {
                                    Surface(
                                        color = cardBg,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, dividerColor),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.VerifiedUser, contentDescription = "Normal", tint = Color(0xFF4CAF50), modifier = Modifier.size(32.dp))
                                            Spacer(modifier = Modifier.width(16.dp))
                                            Column {
                                                Text("Sales Stability Certified", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                                Text("All daily ledger nodes reside strictly within ±1.8x standard deviation baselines. Operational stability is green.", color = textMuted, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }

                                // Dead stock risk warnings
                                val criticalDeadStock = deadStockAlerts.filter { it.riskLevel == "CRITICAL" }
                                if (criticalDeadStock.isNotEmpty()) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = cardBg),
                                        border = BorderStroke(1.dp, coralRed.copy(alpha = 0.7f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(16.dp)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Warning, contentDescription = "Critical Risk", tint = coralRed)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    "Critical Dead Stock Risks!",
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    fontSize = 14.sp
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                "The following products are showing extremely low sales velocity (<2.5% contribution), locking up cash flow:",
                                                color = textMuted,
                                                fontSize = 12.sp
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            criticalDeadStock.take(3).forEach { d ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text("• ${d.productName}", color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                                    Text("${d.quantitySold} sold (${String.format(Locale.US, "%.1f", d.pctContribution)}%)", color = coralRed, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // ROW 4: Raw Data & Reporting Exports
                        item {
                            Text(
                                "📥 REPORTING OPERATIONS & LEDGER EXPORT",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = neonTeal,
                                letterSpacing = 1.sp
                            )
                        }

                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(1.dp, dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "Interactive Ledger Sheet",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        fontSize = 15.sp
                                    )
                                    Text(
                                        "View active records or export reports directly as standard CSV files",
                                        color = textMuted,
                                        fontSize = 11.sp
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val csvText = viewModel.generateExportCsvString()
                                                clipboardManager.setText(AnnotatedString(csvText))
                                                Toast.makeText(context, "Clean CSV report copied to clipboard!", Toast.LENGTH_LONG).show()
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                            modifier = Modifier.weight(1f).testTag("copy_csv_button")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy CSV")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy Clean CSV")
                                        }

                                        Button(
                                            onClick = {
                                                val csvText = viewModel.generateExportCsvString()
                                                val sendIntent: Intent = Intent().apply {
                                                    action = Intent.ACTION_SEND
                                                    putExtra(Intent.EXTRA_TEXT, csvText)
                                                    type = "text/csv"
                                                }
                                                val shareIntent = Intent.createChooser(sendIntent, "Export Business BI Report")
                                                context.startActivity(shareIntent)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B6CB0), contentColor = Color.White),
                                            modifier = Modifier.weight(1f).testTag("share_csv_button")
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = "Share Report")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Share CSV Report")
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // Ledger Header Actions
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { viewLedgerExpanded = !viewLedgerExpanded },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            border = BorderStroke(1.dp, dividerColor),
                                            modifier = Modifier.weight(1.5f)
                                        ) {
                                            Text(if (viewLedgerExpanded) "Collapse Ledger" else "Expand Ledger (${filteredTransactions.size} rows)")
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = if (viewLedgerExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = "Expand"
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = { showAddDialog = true },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2D3748), contentColor = Color.White),
                                            border = BorderStroke(1.dp, dividerColor),
                                            modifier = Modifier.weight(1.1f)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Add Item", modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Add Row")
                                        }
                                    }

                                    AnimatedVisibility(
                                        visible = viewLedgerExpanded,
                                        enter = fadeIn() + expandVertically(),
                                        exit = fadeOut() + shrinkVertically()
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()).padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            filteredTransactions.forEach { tx ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(Color.Black.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                                                        .clickable {
                                                            selectedEditTransaction = tx
                                                            showEditDialog = true
                                                        }
                                                        .padding(8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text("${tx.orderId} • ${tx.dateStr}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                        Text("${tx.productName} (${tx.category} / ${tx.subCategory})", color = textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                    Column(horizontalAlignment = Alignment.End) {
                                                        Text("\$${String.format(Locale.US, "%.2f", tx.grossRevenue)}", color = neonTeal, fontWeight = FontWeight.Medium, fontSize = 12.sp)
                                                        Text("Profit: \$${String.format(Locale.US, "%.2f", tx.netProfit)}", color = Color(0xFF4CAF50), fontSize = 10.sp)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ----------------- SIDEBAR FILTERS DRAWER / DIALOG -----------------
            if (showFiltersDrawer) {
                Dialog(onDismissRequest = { showFiltersDrawer = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Advanced BI Filters", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                                IconButton(onClick = { showFiltersDrawer = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            Divider(color = dividerColor)

                            // 1. Text Search Query Filter
                            Text("Real-time Text Search", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = { Text("Search Order ID, Product, or IDs...", color = textMuted, fontSize = 12.sp) },
                                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                                modifier = Modifier.fillMaxWidth().testTag("search_filter_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = neonTeal,
                                    unfocusedBorderColor = dividerColor
                                ),
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear", tint = Color.White)
                                        }
                                    }
                                }
                            )

                            Divider(color = dividerColor)

                            // 2. Categories
                            Text("Categories Filter", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { viewModel.selectAllCategories() }) { Text("Select All", color = neonTeal, fontSize = 12.sp) }
                                TextButton(onClick = { viewModel.clearAllCategories() }) { Text("Clear All", color = coralRed, fontSize = 12.sp) }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                categories.forEach { cat ->
                                    val isSelected = selectedCategories.contains(cat)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.toggleCategoryFilter(cat) },
                                        label = { Text(cat, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = neonTeal,
                                            selectedLabelColor = Color.Black,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = dividerColor,
                                            selectedBorderColor = neonTeal,
                                            borderWidth = 1.dp,
                                            selectedBorderWidth = 1.dp
                                        )
                                    )
                                }
                            }

                            Divider(color = dividerColor)

                            // 3. Sub-Categories (Power BI level filter depth!)
                            if (subCategories.isNotEmpty()) {
                                Text("Sub-Categories Filter", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(onClick = { viewModel.selectAllSubCategories() }) { Text("Select All", color = neonTeal, fontSize = 12.sp) }
                                    TextButton(onClick = { viewModel.clearAllSubCategories() }) { Text("Clear All", color = coralRed, fontSize = 12.sp) }
                                }
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    subCategories.forEach { sub ->
                                        val isSelected = selectedSubCategories.contains(sub)
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = { viewModel.toggleSubCategoryFilter(sub) },
                                            label = { Text(sub, fontSize = 11.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = neonTeal,
                                                selectedLabelColor = Color.Black,
                                                containerColor = Color.Transparent,
                                                labelColor = Color.White
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = isSelected,
                                                borderColor = dividerColor,
                                                selectedBorderColor = neonTeal,
                                                borderWidth = 1.dp,
                                                selectedBorderWidth = 1.dp
                                            )
                                        )
                                    }
                                }
                                Divider(color = dividerColor)
                            }

                            // 4. Quantity Sold Slider Threshold
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Min Quantity Sold", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                    Text(
                                        text = "$minQuantity+ units",
                                        color = neonTeal,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                                Slider(
                                    value = minQuantity.toFloat(),
                                    onValueChange = { viewModel.setMinQuantity(it.toInt()) },
                                    valueRange = 0f..25f,
                                    steps = 25,
                                    colors = SliderDefaults.colors(
                                        thumbColor = neonTeal,
                                        activeTrackColor = neonTeal,
                                        inactiveTrackColor = dividerColor
                                    )
                                )
                            }

                            Divider(color = dividerColor)

                            // 5. Sales Revenue Limits Filter
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Gross Revenue Limits ($)", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = if (minRevenue == 0.0) "" else minRevenue.toString(),
                                        onValueChange = { viewModel.setRevenueRange(it.toDoubleOrNull() ?: 0.0, maxRevenue) },
                                        label = { Text("Min Sales", color = textMuted, fontSize = 11.sp) },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                        modifier = Modifier.weight(1f).testTag("min_revenue_filter"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                    OutlinedTextField(
                                        value = if (maxRevenue == Double.MAX_VALUE) "" else maxRevenue.toString(),
                                        onValueChange = { viewModel.setRevenueRange(minRevenue, it.toDoubleOrNull() ?: Double.MAX_VALUE) },
                                        label = { Text("Max Sales", color = textMuted, fontSize = 11.sp) },
                                        textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 12.sp),
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                        modifier = Modifier.weight(1f).testTag("max_revenue_filter"),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                            }

                            Divider(color = dividerColor)

                            // 6. Payment methods
                            Text("Payment Methods Filter", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(onClick = { viewModel.selectAllPayments() }) { Text("Select All", color = neonTeal, fontSize = 12.sp) }
                                TextButton(onClick = { viewModel.clearAllPayments() }) { Text("Clear All", color = coralRed, fontSize = 12.sp) }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                paymentMethods.forEach { p ->
                                    val isSelected = selectedPaymentMethods.contains(p)
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.togglePaymentFilter(p) },
                                        label = { Text(p, fontSize = 11.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = neonTeal,
                                            selectedLabelColor = Color.Black,
                                            containerColor = Color.Transparent,
                                            labelColor = Color.White
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = isSelected,
                                            borderColor = dividerColor,
                                            selectedBorderColor = neonTeal,
                                            borderWidth = 1.dp,
                                            selectedBorderWidth = 1.dp
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = { showFiltersDrawer = false },
                                colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Apply Active Filters")
                            }
                        }
                    }
                }
            }

            // ----------------- DATA IMPORT MODAL -----------------
            if (showImportDialog) {
                var rawInputText by varRemember { mutableStateOf("") }

                Dialog(onDismissRequest = { showImportDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Import CSV Sales Data", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 18.sp)
                                IconButton(onClick = { showImportDialog = false }) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
                                }
                            }

                            Divider(color = dividerColor)

                            Text(
                                "Option 1: Import Excel or CSV File directly from device",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )

                            Button(
                                onClick = {
                                    filePickerLauncher.launch("*/*")
                                    showImportDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth().testTag("device_file_picker_btn")
                            ) {
                                Icon(Icons.Default.FolderOpen, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Select CSV File from Storage")
                            }

                            Divider(color = dividerColor)

                            Text(
                                "Option 2: Paste raw CSV text from clipboard",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )

                            Text(
                                "Paste comma-separated records. First row must contain column headers, including 'Order_ID', 'Date', 'Customer_ID', 'Category', 'Quantity_Sold', 'Unit_Cost', and 'Unit_Selling_Price'.",
                                color = textMuted,
                                fontSize = 11.sp
                            )

                            OutlinedTextField(
                                value = rawInputText,
                                onValueChange = { rawInputText = it },
                                placeholder = { Text("Order_ID,Date,Customer_ID,Product_ID,Product_Name,Category,Sub_Category,Quantity_Sold,Unit_Cost,Unit_Selling_Price,Payment_Method\nORD2001,2026-07-04,CUST-77,PRD-99,Awesome Gadget,Electronics,Accessories,2,10.0,25.0,UPI", color = textMuted, fontSize = 10.sp) },
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = neonTeal,
                                    unfocusedBorderColor = dividerColor,
                                    focusedContainerColor = Color.Black.copy(alpha = 0.5f),
                                    unfocusedContainerColor = Color.Black.copy(alpha = 0.2f)
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.loadDefaultAsset()
                                        showImportDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = dividerColor, contentColor = Color.White),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reset Default")
                                }

                                Button(
                                    onClick = {
                                        if (rawInputText.trim().isNotEmpty()) {
                                            viewModel.loadCustomCsv(rawInputText)
                                            showImportDialog = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                    enabled = rawInputText.trim().isNotEmpty(),
                                    modifier = Modifier.weight(1f).testTag("dialog_import_button")
                                ) {
                                    Text("Analyze Text")
                                }
                            }
                        }
                    }
                }
            }

            // ----------------- ADD TRANSACTION DIALOG -----------------
            if (showAddDialog) {
                var orderId by varRemember { mutableStateOf("ORD-${(1000..9999).random()}") }
                var dateStr by varRemember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
                var custId by varRemember { mutableStateOf("CUST-${(10..99).random()}") }
                var prodId by varRemember { mutableStateOf("PRD-${(100..999).random()}") }
                var prodName by varRemember { mutableStateOf("") }
                var category by varRemember { mutableStateOf("Electronics") }
                var subCategory by varRemember { mutableStateOf("Accessories") }
                var qtySold by varRemember { mutableStateOf("1") }
                var unitCost by varRemember { mutableStateOf("10.0") }
                var unitPrice by varRemember { mutableStateOf("20.0") }
                var payMethod by varRemember { mutableStateOf("UPI") }

                Dialog(onDismissRequest = { showAddDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Create New Transaction Record", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                            Divider(color = dividerColor)

                            OutlinedTextField(
                                value = orderId,
                                onValueChange = { orderId = it },
                                label = { Text("Order ID") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dateStr,
                                    onValueChange = { dateStr = it },
                                    label = { Text("Date (YYYY-MM-DD)", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = custId,
                                    onValueChange = { custId = it },
                                    label = { Text("Customer ID", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = prodId,
                                    onValueChange = { prodId = it },
                                    label = { Text("Product ID", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = prodName,
                                    onValueChange = { prodName = it },
                                    label = { Text("Product Name", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1.5f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = category,
                                    onValueChange = { category = it },
                                    label = { Text("Category", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = subCategory,
                                    onValueChange = { subCategory = it },
                                    label = { Text("Sub-Category", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = qtySold,
                                    onValueChange = { qtySold = it },
                                    label = { Text("Quantity", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = unitCost,
                                    onValueChange = { unitCost = it },
                                    label = { Text("Unit Cost", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = unitPrice,
                                    onValueChange = { unitPrice = it },
                                    label = { Text("Unit Price", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = payMethod,
                                onValueChange = { payMethod = it },
                                label = { Text("Payment Method") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { showAddDialog = false },
                                    colors = ButtonDefaults.buttonColors(containerColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        if (prodName.isNotBlank() && orderId.isNotBlank()) {
                                            viewModel.addTransaction(
                                                SalesTransaction(
                                                    orderId = orderId,
                                                    dateStr = dateStr,
                                                    customerId = custId,
                                                    productId = prodId,
                                                    productName = prodName,
                                                    category = category,
                                                    subCategory = subCategory,
                                                    quantitySold = qtySold.toIntOrNull() ?: 1,
                                                    unitCost = unitCost.toDoubleOrNull() ?: 10.0,
                                                    unitSellingPrice = unitPrice.toDoubleOrNull() ?: 20.0,
                                                    paymentMethod = payMethod
                                                )
                                            )
                                            Toast.makeText(context, "Transaction row created successfully!", Toast.LENGTH_SHORT).show()
                                            showAddDialog = false
                                        } else {
                                            Toast.makeText(context, "Please complete all transaction fields.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                    modifier = Modifier.weight(1.5f).testTag("save_add_row_btn")
                                ) {
                                    Text("Add Row")
                                }
                            }
                        }
                    }
                }
            }

            // ----------------- EDIT TRANSACTION DIALOG -----------------
            if (showEditDialog && selectedEditTransaction != null) {
                val tx = selectedEditTransaction!!
                var orderId by varRemember { mutableStateOf(tx.orderId) }
                var dateStr by varRemember { mutableStateOf(tx.dateStr) }
                var custId by varRemember { mutableStateOf(tx.customerId) }
                var prodId by varRemember { mutableStateOf(tx.productId) }
                var prodName by varRemember { mutableStateOf(tx.productName) }
                var category by varRemember { mutableStateOf(tx.category) }
                var subCategory by varRemember { mutableStateOf(tx.subCategory) }
                var qtySold by varRemember { mutableStateOf(tx.quantitySold.toString()) }
                var unitCost by varRemember { mutableStateOf(tx.unitCost.toString()) }
                var unitPrice by varRemember { mutableStateOf(tx.unitSellingPrice.toString()) }
                var payMethod by varRemember { mutableStateOf(tx.paymentMethod) }

                Dialog(onDismissRequest = { showEditDialog = false }) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = cardBg),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, dividerColor),
                        modifier = Modifier.fillMaxWidth().wrapContentHeight().padding(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Modify Transaction Ledger Record", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                            Divider(color = dividerColor)

                            OutlinedTextField(
                                value = orderId,
                                onValueChange = { orderId = it },
                                label = { Text("Order ID") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                modifier = Modifier.fillMaxWidth(),
                                enabled = false // Order ID behaves as a primary key here
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = dateStr,
                                    onValueChange = { dateStr = it },
                                    label = { Text("Date (YYYY-MM-DD)", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = custId,
                                    onValueChange = { custId = it },
                                    label = { Text("Customer ID", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = prodId,
                                    onValueChange = { prodId = it },
                                    label = { Text("Product ID", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = prodName,
                                    onValueChange = { prodName = it },
                                    label = { Text("Product Name", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1.5f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = category,
                                    onValueChange = { category = it },
                                    label = { Text("Category", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = subCategory,
                                    onValueChange = { subCategory = it },
                                    label = { Text("Sub-Category", fontSize = 10.sp) },
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = qtySold,
                                    onValueChange = { qtySold = it },
                                    label = { Text("Quantity", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = unitCost,
                                    onValueChange = { unitCost = it },
                                    label = { Text("Unit Cost", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = unitPrice,
                                    onValueChange = { unitPrice = it },
                                    label = { Text("Unit Price", fontSize = 10.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            OutlinedTextField(
                                value = payMethod,
                                onValueChange = { payMethod = it },
                                label = { Text("Payment Method") },
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = neonTeal, unfocusedBorderColor = dividerColor),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.deleteTransaction(tx.orderId)
                                        Toast.makeText(context, "Ledger row deleted.", Toast.LENGTH_SHORT).show()
                                        showEditDialog = false
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = coralRed),
                                    modifier = Modifier.weight(1f).testTag("delete_row_btn")
                                ) {
                                    Text("Delete", color = Color.White)
                                }
                                Button(
                                    onClick = { showEditDialog = false },
                                    colors = ButtonDefaults.buttonColors(containerColor = dividerColor),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Cancel", color = Color.White)
                                }
                                Button(
                                    onClick = {
                                        if (prodName.isNotBlank()) {
                                            viewModel.updateTransaction(
                                                SalesTransaction(
                                                    orderId = orderId,
                                                    dateStr = dateStr,
                                                    customerId = custId,
                                                    productId = prodId,
                                                    productName = prodName,
                                                    category = category,
                                                    subCategory = subCategory,
                                                    quantitySold = qtySold.toIntOrNull() ?: 1,
                                                    unitCost = unitCost.toDoubleOrNull() ?: 10.0,
                                                    unitSellingPrice = unitPrice.toDoubleOrNull() ?: 20.0,
                                                    paymentMethod = payMethod
                                                )
                                            )
                                            Toast.makeText(context, "Transaction successfully updated!", Toast.LENGTH_SHORT).show()
                                            showEditDialog = false
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = neonTeal, contentColor = Color.Black),
                                    modifier = Modifier.weight(1.5f).testTag("update_row_btn")
                                ) {
                                    Text("Update")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun KpiCard(
    title: String,
    value: String,
    delta: String,
    isPositive: Boolean,
    icon: ImageVector,
    accentColor: Color
) {
    Surface(
        color = Color(0xFF171923),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFF2D3748)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.uppercase(),
                    color = Color(0xFFA0AEC0),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                )
                Box(
                    modifier = Modifier.size(24.dp).background(accentColor.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isPositive) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = if (isPositive) Color(0xFF4CAF50) else Color(0xFFFF5252),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = delta,
                    color = if (isPositive) Color(0xFF4CAF50) else Color(0xFFFF5252),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun TrendLineChart(
    filteredTransactions: List<SalesTransaction>,
    forecastPoints: List<ForecastPoint>,
    lineColor: Color,
    profitLineColor: Color,
    forecastColor: Color
) {
    // Canvas line chart implementation
    Canvas(
        modifier = Modifier.fillMaxWidth().height(180.dp).padding(vertical = 12.dp)
    ) {
        // Aggregate daily transactions
        val dailyMap = filteredTransactions.groupBy { it.dateStr }
            .mapValues { entry -> Pair(entry.value.sumOf { it.grossRevenue }, entry.value.sumOf { it.netProfit }) }
            .toList()
            .sortedBy { it.first }

        if (dailyMap.isEmpty()) return@Canvas

        val maxValActual = dailyMap.maxOfOrNull { it.second.first } ?: 1.0
        val maxValForecast = forecastPoints.maxOfOrNull { it.forecastedRevenue } ?: 0.0
        val maxVal = maxOf(maxValActual, maxValForecast, 1.0) * 1.15 // 15% padding top

        val totalPointsActual = dailyMap.size
        val totalPointsForecast = forecastPoints.size
        val totalPoints = totalPointsActual + totalPointsForecast

        val chartWidth = size.width
        val chartHeight = size.height

        val stepX = if (totalPoints > 1) chartWidth / (totalPoints - 1) else chartWidth

        // Draw background grid lines
        val gridLinesCount = 4
        for (g in 0..gridLinesCount) {
            val yPos = chartHeight - (g.toFloat() / gridLinesCount) * chartHeight
            drawLine(
                color = Color(0xFF2D3748),
                start = Offset(0f, yPos),
                end = Offset(chartWidth, yPos),
                strokeWidth = 1f
            )
        }

        // Draw actual revenues line path
        val revenuePath = Path()
        val profitPath = Path()

        dailyMap.forEachIndexed { idx, (_, financials) ->
            val rev = financials.first
            val profit = financials.second

            val x = idx * stepX
            val yRev = chartHeight - (rev.toFloat() / maxVal.toFloat()) * chartHeight
            val yProfit = chartHeight - (profit.toFloat() / maxVal.toFloat()) * chartHeight

            if (idx == 0) {
                revenuePath.moveTo(x, yRev)
                profitPath.moveTo(x, yProfit)
            } else {
                revenuePath.lineTo(x, yRev)
                profitPath.lineTo(x, yProfit)
            }
        }

        // Draw Revenue (teal solid line)
        drawPath(
            path = revenuePath,
            color = lineColor,
            style = Stroke(width = 6f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )

        // Draw Net Profit (dotted gray line)
        drawPath(
            path = profitPath,
            color = Color(0xFFA0AEC0).copy(alpha = 0.5f),
            style = Stroke(width = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f))
        )

        // Draw forecasted projections line (dashed coral red line)
        if (forecastPoints.isNotEmpty() && dailyMap.isNotEmpty()) {
            val lastActualIdx = dailyMap.size - 1
            val lastActualFin = dailyMap.last().second
            val startX = lastActualIdx * stepX
            val startY = chartHeight - (lastActualFin.first.toFloat() / maxVal.toFloat()) * chartHeight

            val forecastPath = Path()
            forecastPath.moveTo(startX, startY)

            forecastPoints.forEachIndexed { fIdx, fPt ->
                val idx = dailyMap.size + fIdx
                val x = idx * stepX
                val y = chartHeight - (fPt.forecastedRevenue.toFloat() / maxVal.toFloat()) * chartHeight
                forecastPath.lineTo(x, y)
            }

            drawPath(
                path = forecastPath,
                color = forecastColor,
                style = Stroke(width = 5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(15f, 10f), 0f))
            )
        }
    }
}

@Composable
fun ProductProfitBarChart(
    velocities: List<ProductVelocity>,
    accentColor: Color
) {
    if (velocities.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No product transaction history found.", color = Color.Gray, fontSize = 12.sp)
        }
        return
    }

    val maxProfit = velocities.maxOfOrNull { it.totalProfit } ?: 1.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        velocities.forEach { prod ->
            val ratio = if (maxProfit > 0) (prod.totalProfit / maxProfit).coerceIn(0.0, 1.0) else 0.0

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = prod.productName,
                        color = Color.White,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Profit: \$${String.format(Locale.US, "%,.2f", prod.totalProfit)} (${prod.totalQtySold} units)",
                        color = accentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier.fillMaxWidth().height(10.dp).background(Color(0xFF2D3748), RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier.fillMaxHeight().fillMaxWidth(ratio.toFloat()).background(
                            Brush.horizontalGradient(
                                colors = listOf(accentColor.copy(alpha = 0.5f), accentColor)
                            ),
                            RoundedCornerShape(4.dp)
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun PaymentDonutChart(filteredTransactions: List<SalesTransaction>) {
    val methodMap = filteredTransactions.groupBy { it.paymentMethod }
        .mapValues { entry -> entry.value.sumOf { it.grossRevenue } }

    val totalRev = methodMap.values.sum()
    if (totalRev == 0.0) return

    val colors = listOf(Color(0xFF4DB6AC), Color(0xFF00796B), Color(0xFF004D40))

    Canvas(
        modifier = Modifier.fillMaxWidth().height(140.dp).padding(16.dp)
    ) {
        val chartSize = size.height
        val center = Offset(size.width / 2.5f, size.height / 2f)
        val radius = chartSize / 2f

        var currentStartAngle = -90f

        methodMap.toList().forEachIndexed { idx, (method, rev) ->
            val sweep = (rev / totalRev * 360f).toFloat()
            val color = colors[idx % colors.size]

            // Draw Arc segment
            drawArc(
                color = color,
                startAngle = currentStartAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(width = 30f)
            )

            currentStartAngle += sweep
        }
    }

    // Legend
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center
    ) {
        methodMap.toList().forEachIndexed { idx, (method, rev) ->
            val pct = (rev / totalRev) * 100.0
            val color = colors[idx % colors.size]
            Row(
                modifier = Modifier.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(10.dp).background(color, CircleShape))
                Spacer(modifier = Modifier.width(4.dp))
                Text("$method (${String.format(Locale.US, "%.1f", pct)}%)", color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun AnomalyAlertCard(
    anomaly: SalesAnomaly,
    alertColor: Color,
    cardBg: Color
) {
    Surface(
        color = cardBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, alertColor.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Anomaly Alert",
                tint = alertColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = "Operational Anomaly: ${anomaly.type}",
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Date: ${anomaly.dateStr} | Revenue: \$${String.format(Locale.US, "%,.2f", anomaly.revenue)}",
                    color = alertColor,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${anomaly.description} Deviation score: ${String.format(Locale.US, "%.2f", anomaly.deviation)}x.",
                    color = Color(0xFFA0AEC0),
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun CohortAdvisoryCard(
    cohorts: CohortMetrics,
    adviceColor: Color,
    cardBg: Color
) {
    val rate = cohorts.retentionRate
    val clv = cohorts.clvProxy

    val title: String
    val desc: String
    val bannerIcon: ImageVector
    val borderClr: Color

    if (rate < 20.0) {
        title = "Urgent Retention Action Required (Current: ${String.format(Locale.US, "%.1f", rate)}%)"
        desc = "Your customer retention rate is extremely low. Over 80% of transactions consist of one-time buyers. " +
                "Acquiring new buyers costs up to 5x more than retaining existing ones. Launch loyalty rewards programs to spark recurring customer behavior."
        bannerIcon = Icons.Default.NewReleases
        borderClr = Color(0xFFFF5252)
    } else if (rate >= 20.0 && rate < 40.0) {
        title = "Healthy Retention Analytics (Current: ${String.format(Locale.US, "%.1f", rate)}%)"
        desc = "Your customer retention velocity is solid. Your Customer Lifetime Value (CLV) proxy is standard at \$${String.format(Locale.US, "%,.2f", clv)}. " +
                "Increase order sizes by bundling high-turnover products with stationary office kits to raise Average Order Value above \$${String.format(Locale.US, "%.2f", cohorts.avgOrderValue)}."
        bannerIcon = Icons.Default.Lightbulb
        borderClr = Color(0xFFFFB300)
    } else {
        title = "Elite Customer Cohort Performance (Current: ${String.format(Locale.US, "%.1f", rate)}%)"
        desc = "Phenomenal! Returning buyer matrices reside in top-quartile limits. Customer Lifetime Value stands at an elite \$${String.format(Locale.US, "%,.2f", clv)} " +
                "with an average order rate of ${String.format(Locale.US, "%.2f", cohorts.purchaseFrequency)}x. Lock in your competitive advantages by introducing early access to new lines."
        bannerIcon = Icons.Default.Verified
        borderClr = Color(0xFF4CAF50)
    }

    Surface(
        color = cardBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, borderClr.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = bannerIcon,
                contentDescription = "Cohort Advice",
                tint = borderClr,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = desc,
                    color = Color(0xFFA0AEC0),
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun CategoryRevenueColumnChart(
    transactions: List<SalesTransaction>,
    accentColor: Color
) {
    val categoryData = transactions.groupBy { it.category }
        .mapValues { entry -> Pair(entry.value.sumOf { it.grossRevenue }, entry.value.sumOf { it.cogs }) }
        .toList()
        .sortedByDescending { it.second.first }

    if (categoryData.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxWidth().height(150.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("No transactions found in active filters.", color = Color.Gray, fontSize = 12.sp)
        }
        return
    }

    val maxRevenue = categoryData.maxOfOrNull { it.second.first } ?: 1.0
    val chartHeight = 160.dp

    Row(
        modifier = Modifier.fillMaxWidth().height(chartHeight).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        categoryData.take(5).forEach { (cat, vals) ->
            val gross = vals.first
            val cogs = vals.second
            val profit = gross - cogs
            val ratioGross = (gross / maxRevenue).coerceIn(0.0, 1.0)
            val ratioCogs = if (gross > 0) (cogs / gross).coerceIn(0.0, 1.0) else 0.0

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = "$${String.format(Locale.US, "%.0f", gross)}",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                // Columns stack
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(ratioGross.toFloat())
                        .background(Color(0xFF2D3748), RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                ) {
                    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Bottom) {
                        // Profit part (green / teal)
                        val profitWeight = (1.0 - ratioCogs).toFloat().coerceIn(0.01f, 1.0f)
                        val cogsWeight = ratioCogs.toFloat().coerceIn(0.01f, 1.0f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(profitWeight)
                                .background(accentColor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        )
                        // COGS part (orange / gray-red)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(cogsWeight)
                                .background(Color(0xFFFF6B6B))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = cat,
                    color = Color.White,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CumulativeAreaChart(
    filteredTransactions: List<SalesTransaction>,
    areaColor: Color
) {
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp).padding(vertical = 12.dp)) {
        val dailyMap = filteredTransactions.groupBy { it.dateStr }
            .mapValues { entry -> entry.value.sumOf { it.grossRevenue } }
            .toList()
            .sortedBy { it.first }

        if (dailyMap.isEmpty()) return@Canvas

        // Compute running cumulative sum
        var runningSum = 0.0
        val cumulativeData = dailyMap.map { (date, rev) ->
            runningSum += rev
            Pair(date, runningSum)
        }

        val maxVal = cumulativeData.maxOfOrNull { it.second } ?: 1.0
        val totalPoints = cumulativeData.size
        val chartWidth = size.width
        val chartHeight = size.height

        val stepX = if (totalPoints > 1) chartWidth / (totalPoints - 1) else chartWidth

        // Grid lines
        for (g in 0..3) {
            val yPos = chartHeight - (g.toFloat() / 3) * chartHeight
            drawLine(
                color = Color(0xFF2D3748),
                start = Offset(0f, yPos),
                end = Offset(chartWidth, yPos),
                strokeWidth = 1f
            )
        }

        val areaPath = Path()
        val linePath = Path()

        cumulativeData.forEachIndexed { idx, (_, cumRev) ->
            val x = idx * stepX
            val y = chartHeight - (cumRev.toFloat() / maxVal.toFloat()) * chartHeight

            if (idx == 0) {
                areaPath.moveTo(0f, chartHeight)
                areaPath.lineTo(x, y)
                linePath.moveTo(x, y)
            } else {
                areaPath.lineTo(x, y)
                linePath.lineTo(x, y)
            }

            if (idx == cumulativeData.size - 1) {
                areaPath.lineTo(x, chartHeight)
                areaPath.close()
            }
        }

        // Draw area under line
        drawPath(
            path = areaPath,
            brush = Brush.verticalGradient(
                colors = listOf(areaColor.copy(alpha = 0.4f), Color.Transparent)
            )
        )

        // Draw the main line
        drawPath(
            path = linePath,
            color = areaColor,
            style = Stroke(width = 4f, join = StrokeJoin.Round)
        )
    }
}

@Composable
fun ProductScatterPlotChart(
    velocities: List<ProductVelocity>,
    transactions: List<SalesTransaction>,
    accentColor: Color
) {
    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp).padding(vertical = 12.dp)) {
        if (velocities.isEmpty()) return@Canvas

        val productsData = velocities.take(15).map { vel ->
            val txs = transactions.filter { it.productId == vel.productId }
            val avgPrice = if (txs.isNotEmpty()) txs.map { it.unitSellingPrice }.average() else 0.0
            val qty = vel.totalQtySold
            Pair(avgPrice, qty)
        }

        val minPrice = productsData.minOfOrNull { it.first } ?: 0.0
        val maxPrice = (productsData.maxOfOrNull { it.first } ?: 100.0) * 1.15
        val maxQty = (productsData.maxOfOrNull { it.second } ?: 10) * 1.15

        val chartWidth = size.width
        val chartHeight = size.height

        // Grid
        for (g in 0..3) {
            val yPos = chartHeight - (g.toFloat() / 3) * chartHeight
            drawLine(color = Color(0xFF2D3748), start = Offset(0f, yPos), end = Offset(chartWidth, yPos))
            
            val xPos = (g.toFloat() / 3) * chartWidth
            drawLine(color = Color(0xFF2D3748), start = Offset(xPos, 0f), end = Offset(xPos, chartHeight))
        }

        // Draw points
        productsData.forEach { (price, qty) ->
            val x = ((price / maxPrice) * chartWidth).toFloat()
            val y = (chartHeight - (qty.toFloat() / maxQty.toFloat()) * chartHeight)

            drawCircle(
                color = accentColor.copy(alpha = 0.8f),
                radius = 12f,
                center = Offset(x, y)
            )
            drawCircle(
                color = accentColor,
                radius = 12f,
                center = Offset(x, y),
                style = Stroke(width = 2f)
            )
        }
    }
}

/**
 * Workaround for remember syntax helper
 */
@Composable
inline fun <T> varRemember(crossinline calculation: @DisallowComposableCalls () -> T): T =
    remember { calculation() }
