package com.example.personalexpensetracker;

import android.os.Bundle;
import android.util.Log;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.example.personalexpensetracker.Model.Data;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class ExpenseFragment extends Fragment {

    private TextView totalSpent, avgDaily;
    private PieChart categoryChart;
    private BarChart monthlyTrendChart;
    private DatabaseReference mExpenseDatabase;
    private FirebaseAuth mAuth;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_expense, container, false);

        // Initialize views
        totalSpent = view.findViewById(R.id.totalSpent);
        avgDaily = view.findViewById(R.id.avgDaily);
        categoryChart = view.findViewById(R.id.categoryChart);
        monthlyTrendChart = view.findViewById(R.id.monthlyTrendChart);

        // Initialize Firebase
        mAuth = FirebaseAuth.getInstance();
        FirebaseUser mUser = mAuth.getCurrentUser();
        if (mUser != null) {
            String uid = mUser.getUid();
            mExpenseDatabase = FirebaseDatabase.getInstance().getReference().child("ExpenseData").child(uid);
            loadExpenseData();
        }

        return view;
    }

    private void loadExpenseData() {
        mExpenseDatabase.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                List<Data> expenses = new ArrayList<>();
                for (DataSnapshot dataSnapshot : snapshot.getChildren()) {
                    Data data = dataSnapshot.getValue(Data.class);
                    if (data != null) {
                        expenses.add(data);
                    }
                }
                if (!expenses.isEmpty()) {
                    updateAnalytics(expenses);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(getActivity(), "Failed to load expenses: " + error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void updateAnalytics(List<Data> expenses) {
        // Calculate total and average
        int total = 0;
        for (Data expense : expenses) {
            total += expense.getAmount();
        }
        totalSpent.setText(String.format("£%d", total));

        // Calculate average daily spending (last 30 days)
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.DAY_OF_MONTH, -30);
        Date thirtyDaysAgo = calendar.getTime();

        int daysWithExpenses = 0;
        int totalLast30Days = 0;
        Map<String, Integer> dailyTotals = new HashMap<>();

        SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());

        for (Data expense : expenses) {
            try {
                Date expenseDate = dateFormat.parse(expense.getDate());
                if (expenseDate != null && expenseDate.after(thirtyDaysAgo)) {
                    totalLast30Days += expense.getAmount();
                    String dayKey = dateFormat.format(expenseDate);
                    if (!dailyTotals.containsKey(dayKey)) {
                        daysWithExpenses++;
                    }
                    dailyTotals.put(dayKey, dailyTotals.getOrDefault(dayKey, 0) + expense.getAmount());
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        int avg = daysWithExpenses > 0 ? totalLast30Days / daysWithExpenses : 0;
        avgDaily.setText(String.format("£%d", avg));

        // Category breakdown
        Map<String, Integer> categoryTotals = new HashMap<>();
        for (Data expense : expenses) {
            String type = expense.getType() != null ? expense.getType() : "Other";
            categoryTotals.put(type, categoryTotals.getOrDefault(type, 0) + expense.getAmount());
        }
        setupPieChart(categoryTotals);

        // Monthly trend
        Map<String, Integer> monthlyTotals = new HashMap<>();
        SimpleDateFormat monthFormat = new SimpleDateFormat("MMM yyyy", Locale.getDefault());

        for (Data expense : expenses) {
            try {
                Date expenseDate = dateFormat.parse(expense.getDate());
                if (expenseDate != null) {
                    String monthKey = monthFormat.format(expenseDate);
                    monthlyTotals.put(monthKey, monthlyTotals.getOrDefault(monthKey, 0) + expense.getAmount());
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        setupBarChart(monthlyTotals);
    }

    private void setupPieChart(Map<String, Integer> categoryTotals) {
        List<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : categoryTotals.entrySet()) {
            entries.add(new PieEntry(entry.getValue(), entry.getKey()));
        }

        PieDataSet dataSet = new PieDataSet(entries, "Expense Categories");
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextSize(12f);

        PieData pieData = new PieData(dataSet);
        pieData.setValueTextColor(android.R.color.white);

        categoryChart.setData(pieData);
        categoryChart.getDescription().setEnabled(false);
        categoryChart.setEntryLabelColor(android.R.color.black);
        categoryChart.setCenterText("Spending by Category");
        categoryChart.animateY(1000);
        categoryChart.invalidate();
    }

    private void setupBarChart(Map<String, Integer> monthlyTotals) {
        if (monthlyTotals == null || monthlyTotals.isEmpty()) {
            return;
        }

        // Use TreeMap for automatic sorting by date
        Map<Date, Pair<String, Integer>> sortedMap = new TreeMap<>();
        SimpleDateFormat monthFormat = new SimpleDateFormat("MMM yyyy", Locale.US); // Explicit US locale

        // Parse all dates and handle errors
        for (Map.Entry<String, Integer> entry : monthlyTotals.entrySet()) {
            try {
                Date date = monthFormat.parse(entry.getKey());
                if (date != null) {
                    sortedMap.put(date, new Pair<>(entry.getKey(), entry.getValue()));
                } else {
                    Log.w("Chart", "Null date for: " + entry.getKey());
                }
            } catch (ParseException e) {
                Log.e("Chart", "Failed to parse date: " + entry.getKey(), e);
                // Optionally add with default date or skip
            }
        }

        // Prepare chart data
        List<BarEntry> entries = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        int index = 0;

        for (Map.Entry<Date, Pair<String, Integer>> entry : sortedMap.entrySet()) {
            entries.add(new BarEntry(index++, entry.getValue().second));
            labels.add(entry.getValue().first);
        }

        // Configure chart
        BarDataSet dataSet = new BarDataSet(entries, "Monthly Spending");
        dataSet.setColors(ColorTemplate.COLORFUL_COLORS);
        dataSet.setValueTextSize(12f);

        BarData barData = new BarData(dataSet);
        monthlyTrendChart.setData(barData);

        // X-axis configuration
        XAxis xAxis = monthlyTrendChart.getXAxis();
        xAxis.setValueFormatter(new IndexAxisValueFormatter(labels));
        xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);
        xAxis.setGranularity(1f);
        xAxis.setLabelCount(labels.size());
        xAxis.setLabelRotationAngle(-45);

        // Y-axis configuration
        YAxis leftAxis = monthlyTrendChart.getAxisLeft();
        leftAxis.setAxisMinimum(0f);
        monthlyTrendChart.getAxisRight().setEnabled(false);

        // Final chart settings
        monthlyTrendChart.getDescription().setEnabled(false);
        monthlyTrendChart.setFitBars(true);
        monthlyTrendChart.animateY(1000);
        monthlyTrendChart.invalidate();
    }
}