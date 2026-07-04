"""
Advanced Business Intelligence & Data Science Engine
Author: Lead Software Engineer & Principal Data Scientist

This module provides the core data processing, statistical analytics, and predictive models
for the enterprise-grade SMB BI Dashboard.
"""

import pandas as pd
import numpy as np
from datetime import datetime, timedelta
from sklearn.linear_model import LinearRegression

class AdvancedBusinessIntelligence:
    def __init__(self, filepath_or_buffer):
        """
        Initializes the BI engine by loading and cleansing the CSV/Excel data.
        """
        try:
            if isinstance(filepath_or_buffer, str):
                if filepath_or_buffer.endswith('.xlsx') or filepath_or_buffer.endswith('.xls'):
                    self.df = pd.read_excel(filepath_or_buffer)
                else:
                    self.df = pd.read_csv(filepath_or_buffer)
            else:
                # Direct file-like buffer from streamlit uploader
                try:
                    self.df = pd.read_csv(filepath_or_buffer)
                except Exception:
                    filepath_or_buffer.seek(0)
                    self.df = pd.read_excel(filepath_or_buffer)
            
            self._cleanse_data()
        except Exception as e:
            raise ValueError(f"Data loading and cleansing failed: {str(e)}")

    def _cleanse_data(self):
        """
        Cleans and normalizes columns, ensures robust datatypes, and handles missing data.
        """
        # Strip string columns
        for col in self.df.select_dtypes(include=['object']).columns:
            self.df[col] = self.df[col].astype(str).str.strip()

        # Enforce proper date format
        self.df['Date'] = pd.to_datetime(self.df['Date'], errors='coerce')
        # Drop rows where critical Date or Order ID is missing
        self.df.dropna(subset=['Date', 'Order_ID'], inplace=True)
        
        # Numeric conversions with robust defaults
        self.df['Quantity_Sold'] = pd.to_numeric(self.df['Quantity_Sold'], errors='coerce').fillna(0).astype(int)
        self.df['Unit_Cost'] = pd.to_numeric(self.df['Unit_Cost'], errors='coerce').fillna(0.0).astype(float)
        self.df['Unit_Selling_Price'] = pd.to_numeric(self.df['Unit_Selling_Price'], errors='coerce').fillna(0.0).astype(float)
        
        # Calculate derived basic financials per row for downstream queries
        self.df['Gross_Revenue'] = self.df['Quantity_Sold'] * self.df['Unit_Selling_Price']
        self.df['COGS'] = self.df['Quantity_Sold'] * self.df['Unit_Cost']
        self.df['Net_Profit'] = self.df['Gross_Revenue'] - self.df['COGS']
        
        # Sort by Date chronologically
        self.df.sort_values(by='Date', inplace=True)

    def get_filtered_data(self, start_date=None, end_date=None, categories=None, payment_methods=None):
        """
        Applies multi-dimensional dynamic filters to the dataset.
        """
        filtered_df = self.df.copy()
        
        if start_date:
            filtered_df = filtered_df[filtered_df['Date'] >= pd.to_datetime(start_date)]
        if end_date:
            filtered_df = filtered_df[filtered_df['Date'] <= pd.to_datetime(end_date)]
        if categories and len(categories) > 0:
            filtered_df = filtered_df[filtered_df['Category'].isin(categories)]
        if payment_methods and len(payment_methods) > 0:
            filtered_df = filtered_df[filtered_df['Payment_Method'].isin(payment_methods)]
            
        return filtered_df

    @staticmethod
    def calculate_financials(df):
        """
        Framework 1: Core Financial Health Metrics
        Computes Gross Revenue, COGS, Net Profit, and Gross Profit Margin.
        """
        if df.empty:
            return {
                "gross_revenue": 0.0,
                "cogs": 0.0,
                "net_profit": 0.0,
                "profit_margin": 0.0
            }
        
        gross_rev = float(df['Gross_Revenue'].sum())
        cogs = float(df['COGS'].sum())
        net_profit = float(df['Net_Profit'].sum())
        
        # Gross profit margin = (Revenue - COGS) / Revenue
        profit_margin = (net_profit / gross_rev * 100.0) if gross_rev > 0 else 0.0
        
        return {
            "gross_revenue": gross_rev,
            "cogs": cogs,
            "net_profit": net_profit,
            "profit_margin": profit_margin
        }

    @staticmethod
    def calculate_cohort_behavior(df):
        """
        Framework 2: Customer Cohort & Behavior Analysis
        1. Customer Retention Rate proxy: returning customers (placed >=2 orders) / total unique customers.
        2. Customer Lifetime Value (CLV) Proxy metric: Average Order Value * Purchase Frequency.
        """
        if df.empty:
            return {
                "retention_rate": 0.0,
                "avg_order_value": 0.0,
                "purchase_frequency": 0.0,
                "clv_proxy": 0.0,
                "total_unique_customers": 0
            }
            
        unique_custs = df['Customer_ID'].nunique()
        if unique_custs == 0:
            return {
                "retention_rate": 0.0,
                "avg_order_value": 0.0,
                "purchase_frequency": 0.0,
                "clv_proxy": 0.0,
                "total_unique_customers": 0
            }
            
        # Orders per customer
        orders_per_customer = df.groupby('Customer_ID')['Order_ID'].nunique()
        returning_customers = int((orders_per_customer >= 2).sum())
        retention_rate = (returning_customers / unique_custs) * 100.0
        
        # AOV = Total Gross Revenue / Total Orders
        total_orders = df['Order_ID'].nunique()
        total_rev = df['Gross_Revenue'].sum()
        avg_order_value = (total_rev / total_orders) if total_orders > 0 else 0.0
        
        # Purchase Frequency = Total Orders / Total Unique Customers
        purchase_frequency = (total_orders / unique_custs)
        
        # CLV Proxy = Average Order Value * Purchase Frequency
        clv_proxy = avg_order_value * purchase_frequency
        
        return {
            "retention_rate": retention_rate,
            "avg_order_value": avg_order_value,
            "purchase_frequency": purchase_frequency,
            "clv_proxy": clv_proxy,
            "total_unique_customers": unique_custs
        }

    @staticmethod
    def calculate_inventory_optimization(df):
        """
        Framework 3: Inventory Optimization & Risk Analysis
        1. Stock Turnover Velocity: Rank products by Total Quantity Sold.
        2. Dead Stock Risk: Flags items making up less than 1.5% of total quantity sold with low transaction count.
        """
        if df.empty:
            return {
                "turnover_velocity": pd.DataFrame(),
                "dead_stock_alerts": []
            }
            
        # Group by product
        prod_stats = df.groupby(['Product_ID', 'Product_Name', 'Category']).agg(
            total_qty=('Quantity_Sold', 'sum'),
            txn_count=('Order_ID', 'count'),
            total_profit=('Net_Profit', 'sum')
        ).reset_index()
        
        total_qty_sold = prod_stats['total_qty'].sum()
        
        # 1. Stock Turnover Velocity (Rank by Quantity)
        prod_stats['velocity_score'] = prod_stats['total_qty']
        prod_stats['turnover_rank'] = prod_stats['velocity_score'].rank(ascending=False, method='min')
        turnover_velocity = prod_stats.sort_values(by='total_qty', ascending=False)
        
        # 2. Dead Stock Risk definition
        # If total sales volume percentage < 1.5% of business overall volume, or total quantity sold is <= 3 items
        dead_stock_alerts = []
        for _, row in prod_stats.iterrows():
            pct_contribution = (row['total_qty'] / total_qty_sold * 100.0) if total_qty_sold > 0 else 0.0
            if pct_contribution < 2.5 or row['total_qty'] <= 3:
                dead_stock_alerts.append({
                    "product_id": row['Product_ID'],
                    "product_name": row['Product_Name'],
                    "category": row['Category'],
                    "quantity_sold": int(row['total_qty']),
                    "pct_contribution": pct_contribution,
                    "risk_level": "CRITICAL" if row['total_qty'] <= 2 else "WARNING"
                })
                
        return {
            "turnover_velocity": turnover_velocity,
            "dead_stock_alerts": dead_stock_alerts
        }

    @staticmethod
    def detect_statistical_anomalies(df):
        """
        Framework 4: Statistical Anomaly Detection
        Computes aggregate Daily Sales and identifies days where aggregate daily sales
        exceed Mean + 1.8 * Standard Deviation (unusually high, promo spikes) or
        fall below Mean - 1.8 * Standard Deviation (suspiciously low operations).
        """
        if df.empty:
            return []
            
        daily_sales = df.groupby(df['Date'].dt.date)['Gross_Revenue'].sum().reset_index()
        daily_sales.columns = ['Date', 'Daily_Revenue']
        
        if len(daily_sales) < 3:
            return []  # Insufficient days to calculate meaningful variance
            
        mean_rev = daily_sales['Daily_Revenue'].mean()
        std_rev = daily_sales['Daily_Revenue'].std()
        
        # Edge case: If standard deviation is 0, no anomalies possible
        if std_rev == 0:
            std_rev = 1e-5
            
        upper_bound = mean_rev + (1.8 * std_rev)
        lower_bound = mean_rev - (1.8 * std_rev)
        
        anomalies = []
        for _, row in daily_sales.iterrows():
            rev = float(row['Daily_Revenue'])
            dt = row['Date']
            
            if rev > upper_bound:
                anomalies.append({
                    "date": dt.strftime('%Y-%m-%d'),
                    "revenue": rev,
                    "type": "SPIKE (Unusually High Sales)",
                    "deviation": (rev - mean_rev) / std_rev,
                    "description": f"Daily sales of ${rev:,.2f} is significantly above typical average of ${mean_rev:,.2f}."
                })
            elif rev < lower_bound and rev > 0:
                anomalies.append({
                    "date": dt.strftime('%Y-%m-%d'),
                    "revenue": rev,
                    "type": "DIP (Suspiciously Low Sales)",
                    "deviation": (mean_rev - rev) / std_rev,
                    "description": f"Daily sales of ${rev:,.2f} represents a severe dip compared to daily average."
                })
                
        return anomalies

    def forecast_sales_trend(self, days_to_forecast=7):
        """
        Framework 5: Lightweight Predictive Forecasting
        Fits an Ordinary Least Squares (OLS) Linear Regression model of aggregate daily revenue over time,
        and projects future sales for the next 7 days based on the calculated historical trend.
        """
        if self.df.empty:
            return []
            
        # Aggregate revenue by Date
        daily_sales = self.df.groupby('Date')['Gross_Revenue'].sum().reset_index()
        
        if len(daily_sales) < 2:
            # Insufficient points to plot trend, return current values
            return []
            
        # Convert date to ordinal integer representations for regression input
        daily_sales['Date_Ordinal'] = daily_sales['Date'].apply(lambda d: d.toordinal())
        
        X = daily_sales[['Date_Ordinal']].values
        y = daily_sales['Gross_Revenue'].values
        
        # Fit Linear Regression Model
        model = LinearRegression()
        model.fit(X, y)
        
        # Generate future dates
        last_date = daily_sales['Date'].max()
        forecast_dates = [last_date + timedelta(days=i) for i in range(1, days_to_forecast + 1)]
        
        forecast_results = []
        for dt in forecast_dates:
            ordinal_val = np.array([[dt.toordinal()]])
            pred_rev = max(0.0, float(model.predict(ordinal_val)[0]))  # Ensure no negative revenue
            
            forecast_results.append({
                "Date": dt,
                "Date_Str": dt.strftime('%Y-%m-%d'),
                "Forecasted_Revenue": pred_rev,
                "Is_Forecast": True
            })
            
        return forecast_results
