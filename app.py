"""
Enterprise Business Intelligence & Sales Analytics Dashboard
Author: Principal Data Scientist & Lead Software Engineer

A fully functional, free, enterprise-grade business intelligence platform
built with Python, Streamlit, Pandas, and Plotly.
"""

import streamlit as st
import pandas as pd
import plotly.express as px
import plotly.graph_objects as go
from datetime import datetime
from io import BytesIO

# Import our production-grade analytical processor
from data_processor import AdvancedBusinessIntelligence

# ----------------- PAGE CONFIGURATION & THEMING -----------------
st.set_page_config(
    page_title="Enterprise BI & Sales Dashboard",
    page_icon="📊",
    layout="wide",
    initial_sidebar_state="expanded"
)

# Custom Style Sheet Injection for premium aesthetics
st.markdown("""
    <style>
        /* General Canvas Customizations */
        .main {
            background-color: #0f111a;
            color: #f1f3f9;
        }
        div[data-testid="stMetricValue"] {
            font-size: 1.8rem !important;
            font-weight: 700 !important;
            color: #00ffd0 !important;
        }
        div[data-testid="stMetricLabel"] {
            font-size: 0.95rem !important;
            font-weight: 500 !important;
            text-transform: uppercase;
            letter-spacing: 0.05em;
            color: #a0aec0 !important;
        }
        div[data-testid="stExpander"] {
            background-color: #171923 !important;
            border: 1px solid #2d3748 !important;
            border-radius: 8px !important;
        }
        .reportview-container .main .block-container{
            padding-top: 1.5rem !important;
        }
        h1, h2, h3 {
            font-weight: 700 !important;
            letter-spacing: -0.02em !important;
        }
    </style>
""", unsafe_allow_html=True)

# Title Area
st.title("📊 Enterprise BI & Business Intelligence Engine")
st.caption("Designed for Small-to-Medium Businesses (SMBs) • Real-Time Financials, Cohort Science & Predictive Forecasts")

# ----------------- DATA LOADING FLOW -----------------
@st.cache_data(show_spinner=False)
def load_and_initialize_engine(file_obj=None):
    """
    Initializes and caches the analytical engine. If no file is uploaded,
    it gracefully falls back to the default production file.
    """
    if file_obj is not None:
        return AdvancedBusinessIntelligence(file_obj)
    return AdvancedBusinessIntelligence("enterprise_sales_data.csv")

# Sidebar Configuration Header
st.sidebar.image("https://images.unsplash.com/photo-1551288049-bebda4e38f71?auto=format&fit=crop&w=400&q=80", use_container_width=True)
st.sidebar.title("🛠️ BI Control Center")
st.sidebar.markdown("---")

uploaded_file = st.sidebar.file_uploader(
    "Upload Transactions (CSV or Excel)",
    type=["csv", "xlsx"],
    help="Upload your transaction sales file containing Date, Order_ID, Customer_ID, Category, etc."
)

# Load engine based on file upload state
if uploaded_file is not None:
    bi_engine = load_and_initialize_engine(uploaded_file)
    st.toast("Successfully processed custom dataset!", icon="🚀")
else:
    bi_engine = load_and_initialize_engine(None)
    st.toast("Loaded enterprise_sales_data.csv dataset.", icon="📁")

# Extract complete dataframe for metadata bounds
df_raw = bi_engine.df

# ----------------- SIDEBAR FILTER CRITERIA -----------------
st.sidebar.subheader("📅 Date Horizon")
min_date = df_raw['Date'].min().to_pydatetime()
max_date = df_raw['Date'].max().to_pydatetime()

selected_dates = st.sidebar.date_input(
    "Select Range",
    value=(min_date, max_date),
    min_value=min_date,
    max_value=max_date,
    help="Select a custom window to filter all executive statistics and charts."
)

st.sidebar.subheader("🏷️ Category & Channel Filters")
all_categories = sorted(df_raw['Category'].unique().tolist())
selected_categories = st.sidebar.multiselect(
    "Categories",
    options=all_categories,
    default=all_categories,
    help="Filter by specific product category."
)

all_payment_methods = sorted(df_raw['Payment_Method'].unique().tolist())
selected_payments = st.sidebar.multiselect(
    "Payment Methods",
    options=all_payment_methods,
    default=all_payment_methods,
    help="Filter transactions by customer payment channels."
)

# Apply Filters
start_d = selected_dates[0] if isinstance(selected_dates, tuple) and len(selected_dates) > 0 else min_date
end_d = selected_dates[1] if isinstance(selected_dates, tuple) and len(selected_dates) > 1 else max_date

filtered_df = bi_engine.get_filtered_data(
    start_date=start_d,
    end_date=end_d,
    categories=selected_categories,
    payment_methods=selected_payments
)

# Stop app gracefully if filters result in an empty dataset
if filtered_df.empty:
    st.error("⚠️ Filter combination produced zero rows. Please adjust date range or categorizations in the sidebar.")
    st.stop()

# Calculate All Statistical Frameworks
financials = bi_engine.calculate_financials(filtered_df)
cohorts = bi_engine.calculate_cohort_behavior(filtered_df)
inventory_data = bi_engine.calculate_inventory_optimization(filtered_df)
anomalies = bi_engine.detect_statistical_anomalies(filtered_df)
forecast_results = bi_engine.forecast_sales_trend(7)

# ----------------- ROW 1: EXECUTIVE KPI SUMMARY CARDS -----------------
st.subheader("💼 Executive Performance Indicators")
col1, col2, col3, col4 = st.columns(4)

# Calculate Deltas dynamically relative to business benchmarks
# E.g., showing performance indicator benchmarks
benchmark_rev = 5000.0
benchmark_profit = 2500.0
benchmark_margin = 40.0
benchmark_customers = 10

with col1:
    rev_delta = f"{(financials['gross_revenue'] - benchmark_rev) / benchmark_rev * 100.0:+.1f}% vs Goal"
    st.metric(
        label="Gross Revenue",
        value=f"${financials['gross_revenue']:,.2f}",
        delta=rev_delta,
        help="Sum of quantities sold multiplied by selling unit prices across filtered data."
    )

with col2:
    profit_delta = f"{(financials['net_profit'] - benchmark_profit) / benchmark_profit * 100.0:+.1f}% vs Goal"
    st.metric(
        label="Net profit",
        value=f"${financials['net_profit']:,.2f}",
        delta=profit_delta,
        help="Gross Revenue minus total Cost of Goods Sold (COGS)."
    )

with col3:
    margin_delta = f"{financials['profit_margin'] - benchmark_margin:+.1f}% Delta"
    st.metric(
        label="Profit Margin %",
        value=f"{financials['profit_margin']:.1f}%",
        delta=margin_delta,
        help="Calculated as (Net Profit / Gross Revenue) * 100."
    )

with col4:
    cust_delta = f"{(cohorts['total_unique_customers'] - benchmark_customers):+d} vs Baseline"
    st.metric(
        label="Active Customers",
        value=f"{cohorts['total_unique_customers']} Unique",
        delta=cust_delta,
        help="Total number of distinct, repeating Customer ID values in active ledger."
    )

st.markdown("---")

# ----------------- ROW 2: INTERACTIVE VISUAL ANALYTICS -----------------
st.subheader("📈 Multi-Dimensional Interactive Visual Analytics")
viz_col1, viz_col2 = st.columns([3, 2])

with viz_col1:
    st.write("**Daily Revenue vs. Net Profit Trends & 7-Day Machine Learning Trend Forecast**")
    
    # Pre-process daily figures
    daily_stats = filtered_df.groupby('Date')[['Gross_Revenue', 'Net_Profit']].sum().reset_index()
    
    fig_trends = go.Figure()
    
    # Historical Lines
    fig_trends.add_trace(go.Scatter(
        x=daily_stats['Date'], y=daily_stats['Gross_Revenue'],
        mode='lines+markers', name='Gross Revenue',
        line=dict(color='#00ffd0', width=3),
        marker=dict(size=6)
    ))
    fig_trends.add_trace(go.Scatter(
        x=daily_stats['Date'], y=daily_stats['Net_Profit'],
        mode='lines+markers', name='Net Profit',
        line=dict(color='#a0aec0', width=2, dash='dot'),
        marker=dict(size=5)
    ))
    
    # 7-day predictive trendline overlay
    if len(forecast_results) > 0:
        forecast_dates = [f['Date'] for f in forecast_results]
        forecast_revs = [f['Forecasted_Revenue'] for f in forecast_results]
        
        # Connect last actual data point to first forecast point smoothly
        last_actual_date = daily_stats['Date'].max()
        last_actual_val = daily_stats[daily_stats['Date'] == last_actual_date]['Gross_Revenue'].values[0]
        
        extended_dates = [last_actual_date] + forecast_dates
        extended_revs = [last_actual_val] + forecast_revs
        
        fig_trends.add_trace(go.Scatter(
            x=extended_dates, y=extended_revs,
            mode='lines', name='Linear Forecast (7D)',
            line=dict(color='#ff6b6b', width=3, dash='dash')
        ))
        
    fig_trends.update_layout(
        template="plotly_dark",
        plot_bgcolor="#11131c",
        paper_bgcolor="#0f111a",
        margin=dict(l=20, r=20, t=10, b=20),
        legend=dict(orientation="h", yanchor="bottom", y=1.02, xanchor="right", x=1),
        xaxis=dict(showgrid=False),
        yaxis=dict(gridcolor="#2d3748")
    )
    
    st.plotly_chart(fig_trends, use_container_width=True)

with viz_col2:
    st.write("**Customer Payment Channel Contribution**")
    
    payment_dist = filtered_df.groupby('Payment_Method')['Gross_Revenue'].sum().reset_index()
    fig_donut = px.pie(
        payment_dist,
        values='Gross_Revenue',
        names='Payment_Method',
        hole=0.45,
        color_discrete_sequence=px.colors.sequential.Tealgrn_r
    )
    fig_donut.update_layout(
        template="plotly_dark",
        plot_bgcolor="#11131c",
        paper_bgcolor="#0f111a",
        margin=dict(l=10, r=10, t=10, b=10),
        legend=dict(orientation="h", yanchor="bottom", y=-0.1, xanchor="center", x=0.5)
    )
    fig_donut.update_traces(textinfo='percent+label', marker=dict(line=dict(color='#0f111a', width=2)))
    st.plotly_chart(fig_donut, use_container_width=True)

st.markdown("### Product Performance Matrix")
top_products_df = inventory_data["turnover_velocity"].head(10)

if not top_products_df.empty:
    fig_products = px.bar(
        top_products_df,
        x='total_profit',
        y='Product_Name',
        orientation='h',
        color='total_qty',
        title="Top 10 Products by Net Profit Contribution (Color indicates units sold)",
        labels={'total_profit': 'Cumulative Net Profit ($)', 'Product_Name': 'Product Name', 'total_qty': 'Units Sold'},
        color_continuous_scale='Tealgrn'
    )
    fig_products.update_layout(
        template="plotly_dark",
        plot_bgcolor="#11131c",
        paper_bgcolor="#0f111a",
        yaxis={'categoryorder': 'total ascending'},
        margin=dict(l=20, r=20, t=40, b=20)
    )
    st.plotly_chart(fig_products, use_container_width=True)

st.markdown("---")

# ----------------- ROW 3: ADVANCED DATA SCIENTIST INSIGHTS & WARNINGS -----------------
st.subheader("🧠 Advanced Data Science Insights & Operational Auditing")
insight_col1, insight_col2 = st.columns(2)

with insight_col1:
    st.markdown("##### 🚨 Critical Operational Risks (Fraud, Audits & Stock Velocity)")
    
    # 1. Anomaly alerts
    if len(anomalies) > 0:
        for anomaly in anomalies:
            st.error(
                f"**Statistical Anomaly - {anomaly['type']}**\n\n"
                f"**Date:** {anomaly['date']} | **Revenue:** ${anomaly['revenue']:,.2f}\n\n"
                f"{anomaly['description']} This day has deviated by {anomaly['deviation']:.2f}x standard deviations from benchmark limits. "
                f"Requires operational audit for potential invoicing/entry errors or fraud."
            )
    else:
        st.success("✅ No extreme statistical sales anomalies detected in current timeline. Baseline sales stability is normal.")
        
    # 2. Dead stock warnings
    dead_stock_list = inventory_data["dead_stock_alerts"]
    if len(dead_stock_list) > 0:
        critical_count = sum(1 for d in dead_stock_list if d["risk_level"] == "CRITICAL")
        warn_text = f"**Dead Stock Alerts:** {len(dead_stock_list)} products are locking up business cash flow with extremely low sales velocity (<2.5% share).\n\n"
        for d in dead_stock_list[:3]:  # Show top 3 dead stock items
            level_emoji = "🔴" if d["risk_level"] == "CRITICAL" else "🟡"
            warn_text += f"- {level_emoji} **{d['product_name']}** ({d['category']}): Sold only **{d['quantity_sold']}** units total.\n"
        if len(dead_stock_list) > 3:
            warn_text += f"- *And {len(dead_stock_list) - 3} other items listed in inventory ledger.*"
        
        st.warning(warn_text)
    else:
        st.success("✅ Stock turnover velocity across all catalog codes is healthy.")

with insight_col2:
    st.markdown("##### 🧠 Strategic Cohort & CLV Recommendations")
    
    ret_rate = cohorts["retention_rate"]
    clv_val = cohorts["clv_proxy"]
    
    # Advanced Advisory Logic based on scientific results
    if ret_rate < 20.0:
        advice_severity = "low"
        advice_box = st.info(
            f"**⚠️ Urgent Retention Action Required (Current: {ret_rate:.1f}%)**\n\n"
            f"Your current customer retention rate is extremely low. Over 80% of your business consists of one-off customers. "
            f"Acquiring new buyers costs up to 5x more than retaining existing ones. We highly recommend launching "
            f"a targeted loyalty program or sending automated email discounts via UPI checkout integrations to improve repeat frequencies."
        )
    elif 20.0 <= ret_rate < 40.0:
        advice_box = st.info(
            f"**📈 Standard Retention Metrics (Current: {ret_rate:.1f}%)**\n\n"
            f"Your retention velocity is moderate. Your Customer Lifetime Value (CLV) proxy is currently **${clv_val:,.2f}** per buyer. "
            f"To maximize margins, bundle your top high-turnover items (like accessories) with low-turnover furniture products. "
            f"This raises Customer Average Order Value from the current standard average of **${cohorts['avg_order_value']:,.2f}**."
        )
    else:
        advice_box = st.success(
            f"**🌟 Elite Customer Cohort Performance (Current: {ret_rate:.1f}%)**\n\n"
            f"Phenomenonal! Your returning buyer metrics are in the upper quartile for SMBs. Your Customer Lifetime Value proxy "
            f"stands at an excellent **${clv_val:,.2f}** with an average purchase count of **{cohorts['purchase_frequency']:.2f}** per buyer. "
            f"Maximize value by introducing exclusive early-access programs for top-tier products, cementing your moat."
        )

st.markdown("---")

# ----------------- ROW 4: RAW DATA & REPORTING EXPORTS -----------------
st.subheader("📥 Operational Ledger & Reporting Export Panel")

with st.expander("🔍 View Active Filtered Transactions Ledger"):
    st.write("Below is the cleaned dynamic transaction dataset based on active dashboard filter selections:")
    st.dataframe(
        filtered_df.style.format({
            "Unit_Cost": "${:,.2f}",
            "Unit_Selling_Price": "${:,.2f}",
            "Gross_Revenue": "${:,.2f}",
            "COGS": "${:,.2f}",
            "Net_Profit": "${:,.2f}"
        }),
        use_container_width=True
    )

# Excel Export preparation
def convert_df_to_excel(df):
    output = BytesIO()
    # Use pandas ExcelWriter
    with pd.ExcelWriter(output, engine='openpyxl') as writer:
        df.to_excel(writer, index=False, sheet_name='Cleaned Sales Report')
    return output.getvalue()

col_dl_1, col_dl_2, _ = st.columns([1, 1, 3])

with col_dl_1:
    # CSV download button
    csv_data = filtered_df.to_csv(index=False).encode('utf-8')
    st.download_button(
        label="📥 Export Dynamic CSV Report",
        data=csv_data,
        file_name=f"Cleaned_BI_Sales_Report_{datetime.now().strftime('%Y%m%d_%H%M%S')}.csv",
        mime="text/csv",
        use_container_width=True
    )

with col_dl_2:
    try:
        excel_data = convert_df_to_excel(filtered_df)
        st.download_button(
            label="📥 Export Dynamic Excel Report",
            data=excel_data,
            file_name=f"Cleaned_BI_Sales_Report_{datetime.now().strftime('%Y%m%d_%H%M%S')}.xlsx",
            mime="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            use_container_width=True
        )
    except Exception as ex:
        st.write("Excel Export unavailable.")
