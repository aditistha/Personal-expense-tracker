package com.example.personalexpensetracker;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.personalexpensetracker.Model.Data;
import com.firebase.ui.database.FirebaseRecyclerAdapter;
import com.firebase.ui.database.FirebaseRecyclerOptions;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class DashboardFragment extends Fragment {

    // UI Components
    private FloatingActionButton fab_main_btn;
    private TextView welcomeText, currentDate, expenseTotalSum, weeklyTotalSum, monthlyTotalSum;
    private RecyclerView recentExpensesRecycler;
    private ProgressBar progressBar;

    // Firebase
    private FirebaseAuth mAuth;
    private DatabaseReference mExpenseDatabase;

    // Adapter
    private FirebaseRecyclerAdapter<Data, RecentExpenseViewHolder> recentExpensesAdapter;

    // Date formats
    private SimpleDateFormat dateFormat = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
    private SimpleDateFormat dayFormat = new SimpleDateFormat("EEEE", Locale.getDefault());
    private SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM", Locale.getDefault());
    private SimpleDateFormat displayDateFormat = new SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault());

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        // Apply theme before inflating the view
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext());
        boolean darkThemeEnabled = sharedPreferences.getBoolean("dark_theme", false);

        // Create context with correct theme
        Context themeContext = new ContextThemeWrapper(getActivity(),
                darkThemeEnabled ? R.style.Theme_PersonalExpenseTracker_Dark
                        : R.style.Theme_PersonalExpenseTracker);

        LayoutInflater themedInflater = inflater.cloneInContext(themeContext);
        View view = themedInflater.inflate(R.layout.fragment_dashboard, container, false);

        // Initialize Firebase and views
        mAuth = FirebaseAuth.getInstance();
        FirebaseUser mUser = mAuth.getCurrentUser();
        if (mUser == null) {
            requireActivity().finish();
            return view;
        }

        String uid = mUser.getUid();
        mExpenseDatabase = FirebaseDatabase.getInstance().getReference().child("ExpenseData").child(uid);

        // Initialize UI components and apply theme colors
        initializeViews(view);
      // Pass the root view here
        setupWelcomeMessage(mUser);
        setupCurrentDate();
        setupRecyclerView();
        applyThemeColors(darkThemeEnabled);
        // Load data and set up FAB
        loadTodayTotal();
        loadWeeklyTotal();
        loadMonthlyTotal();
        loadRecentExpenses();
        fab_main_btn.setOnClickListener(v -> expenseDataInsert());

        return view;

    }
    private void applyThemeColors(boolean darkThemeEnabled) {
        // Set text colors
        int textColor = ContextCompat.getColor(requireContext(),
                darkThemeEnabled ? android.R.color.white : android.R.color.black);

        welcomeText.setTextColor(textColor);
        currentDate.setTextColor(textColor);

        // Set background for RecyclerView items if needed
        if (recentExpensesAdapter != null) {
            recentExpensesAdapter.notifyDataSetChanged();
        }
    }
    private void initializeViews(View view) {
        fab_main_btn = view.findViewById(R.id.fb_main_plus);
        welcomeText = view.findViewById(R.id.welcome_text);
        currentDate = view.findViewById(R.id.current_date);
        expenseTotalSum = view.findViewById(R.id.expense_today_result);
        weeklyTotalSum = view.findViewById(R.id.expense_weekly_result);
        monthlyTotalSum = view.findViewById(R.id.expense_monthly_result);
        recentExpensesRecycler = view.findViewById(R.id.recent_expenses_recycler);
        progressBar = view.findViewById(R.id.progress_bar);


    }



    private void setupWelcomeMessage(FirebaseUser user) {
        if (user.getDisplayName() != null && !user.getDisplayName().isEmpty()) {
            welcomeText.setText(getString(R.string.welcome_message, user.getDisplayName()));
        } else {
            welcomeText.setText(R.string.welcome_generic);
        }
    }

    private void setupCurrentDate() {
        currentDate.setText(displayDateFormat.format(new Date()));
    }

    private void setupRecyclerView() {
        recentExpensesRecycler.setLayoutManager(new LinearLayoutManager(getActivity()));
        recentExpensesRecycler.setHasFixedSize(true);
    }

    private void loadTodayTotal() {
        SimpleDateFormat dbDateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        String today = dbDateFormat.format(new Date());

        progressBar.setVisibility(View.VISIBLE);

        Query todayQuery = mExpenseDatabase.orderByChild("date").equalTo(today);

        todayQuery.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int total = 0;
                int count = 0;

                for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                    Data data = itemSnapshot.getValue(Data.class);
                    if (data != null && today.equals(data.getDate())) {
                        total += data.getAmount();
                        count++;
                    }
                }

                expenseTotalSum.setText(getString(R.string.amount_format, total));
                progressBar.setVisibility(View.GONE);
                Log.d("TodayTotal", "Found " + count + " expenses for " + today + " totaling: " + total);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(getActivity(), "Failed to load today's total", Toast.LENGTH_SHORT).show();
                progressBar.setVisibility(View.GONE);
                Log.e("TodayTotal", "Error: " + error.getMessage());
            }
        });
    }

    private void loadWeeklyTotal() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_WEEK, calendar.getFirstDayOfWeek());
        String startDate = dateFormat.format(calendar.getTime());
        calendar.add(Calendar.DATE, 6);
        String endDate = dateFormat.format(calendar.getTime());

        progressBar.setVisibility(View.VISIBLE);

        mExpenseDatabase.orderByChild("date").startAt(startDate).endAt(endDate)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        int total = 0;
                        for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                            Data data = itemSnapshot.getValue(Data.class);
                            if (data != null) {
                                total += data.getAmount();
                            }
                        }
                        weeklyTotalSum.setText(getString(R.string.amount_format, total));
                        progressBar.setVisibility(View.GONE);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        Toast.makeText(getActivity(), "Failed to load weekly total", Toast.LENGTH_SHORT).show();
                        progressBar.setVisibility(View.GONE);
                    }
                });
    }

    private void loadMonthlyTotal() {
        progressBar.setVisibility(View.VISIBLE);
        Calendar calendar = Calendar.getInstance();
        int currentYear = calendar.get(Calendar.YEAR);
        int currentMonth = calendar.get(Calendar.MONTH) + 1;

        mExpenseDatabase.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int total = 0;
                int count = 0;
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());

                for (DataSnapshot itemSnapshot : snapshot.getChildren()) {
                    Data data = itemSnapshot.getValue(Data.class);
                    if (data != null && data.getDate() != null) {
                        try {
                            Date expenseDate = dateFormat.parse(data.getDate());
                            Calendar expenseCalendar = Calendar.getInstance();
                            expenseCalendar.setTime(expenseDate);

                            int expenseMonth = expenseCalendar.get(Calendar.MONTH) + 1;
                            int expenseYear = expenseCalendar.get(Calendar.YEAR);

                            if (expenseMonth == currentMonth && expenseYear == currentYear) {
                                total += data.getAmount();
                                count++;
                            }
                        } catch (ParseException e) {
                            Log.e("MonthlyTotal", "Error parsing date: " + data.getDate(), e);
                        }
                    }
                }

                monthlyTotalSum.setText(getString(R.string.amount_format, total));
                progressBar.setVisibility(View.GONE);
                Log.d("MonthlyTotal", "Found " + count + " expenses totaling: " + total);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(getActivity(), "Failed to load monthly total", Toast.LENGTH_SHORT).show();
                progressBar.setVisibility(View.GONE);
                Log.e("MonthlyTotal", "Error: " + error.getMessage());
            }
        });
    }

    private void loadRecentExpenses() {
        SimpleDateFormat storedDateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat displayFormat = new SimpleDateFormat("MMM dd, yyyy", Locale.getDefault());

        Query recentQuery = mExpenseDatabase.orderByChild("timestamp").limitToLast(5);

        FirebaseRecyclerOptions<Data> options = new FirebaseRecyclerOptions.Builder<Data>()
                .setQuery(recentQuery, Data.class)
                .build();

        recentExpensesAdapter = new FirebaseRecyclerAdapter<Data, RecentExpenseViewHolder>(options) {
            @Override
            protected void onBindViewHolder(@NonNull RecentExpenseViewHolder holder, int position, @NonNull Data model) {
                holder.setTitle(model.getTitle());
                holder.setType(model.getType());

                String displayDate;
                try {
                    Date expenseDate = storedDateFormat.parse(model.getDate());
                    displayDate = displayFormat.format(expenseDate);
                } catch (ParseException e) {
                    displayDate = model.getDate() + " (check format)";
                    Log.w("DateParse", "Failed to parse date: " + model.getDate());
                }

                holder.setDate(displayDate);
                holder.setAmount(model.getAmount());
                holder.setLocation(model.getLocation());
            }

            @NonNull
            @Override
            public RecentExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
                View view = LayoutInflater.from(parent.getContext())
                        .inflate(R.layout.recent_expense_item, parent, false);
                return new RecentExpenseViewHolder(view);
            }

            @Override
            public void onDataChanged() {
                super.onDataChanged();
                progressBar.setVisibility(View.GONE);
            }
        };

        recentExpensesRecycler.setAdapter(recentExpensesAdapter);
        recentExpensesAdapter.startListening();
    }

    private void expenseDataInsert() {
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext());
        boolean darkThemeEnabled = sharedPreferences.getBoolean("dark_theme", false);

        AlertDialog.Builder mydialog = new AlertDialog.Builder(
                new ContextThemeWrapper(getActivity(),
                        darkThemeEnabled ? R.style.DialogThemeDark : R.style.DialogThemeLight));

        LayoutInflater inflater = LayoutInflater.from(getActivity());
        View myview = inflater.inflate(R.layout.custom_layout, null);
        mydialog.setView(myview);
        AlertDialog dialog = mydialog.create();

        EditText editAmount = myview.findViewById(R.id.amount_edit);
        EditText editTitle = myview.findViewById(R.id.title_edit);
        EditText editType = myview.findViewById(R.id.type_edit);
        EditText editDate = myview.findViewById(R.id.date_edit);
        EditText editLocation = myview.findViewById(R.id.location_edit);

        Button btnSave = myview.findViewById(R.id.btnSave);
        Button btnCancel = myview.findViewById(R.id.btnCancel);

        editDate.setFocusable(false);
        editDate.setOnClickListener(v -> showDatePicker(editDate));

        btnSave.setOnClickListener(v -> {
            String type = editType.getText().toString().trim();
            String amountStr = editAmount.getText().toString().trim();
            String title = editTitle.getText().toString().trim();
            String date = editDate.getText().toString().trim();
            String location = editLocation.getText().toString().trim();

            if (validateInputs(editTitle, editType, editAmount, editDate, editLocation)) {
                try {
                    int amount = Integer.parseInt(amountStr);
                    String id = mExpenseDatabase.push().getKey();
                    String mDate = DateFormat.getDateInstance().format(new Date());

                    Data expenseData = new Data(amount, type, date, id, location, title, mDate);

                    if (id != null) {
                        mExpenseDatabase.child(id).setValue(expenseData)
                                .addOnCompleteListener(task -> {
                                    if (task.isSuccessful()) {
                                        Toast.makeText(getActivity(), "Expense Added", Toast.LENGTH_SHORT).show();
                                        clearFields(editAmount, editTitle, editType, editDate, editLocation);
                                    } else {
                                        Toast.makeText(getActivity(), "Failed: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                                    }
                                });
                    }
                    dialog.dismiss();
                } catch (NumberFormatException e) {
                    editAmount.setError("Enter valid number");
                }
            }
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private boolean validateInputs(EditText... editTexts) {
        boolean valid = true;
        for (EditText editText : editTexts) {
            if (TextUtils.isEmpty(editText.getText().toString().trim())) {
                editText.setError("Required Field");
                valid = false;
            }
        }
        return valid;
    }

    private void clearFields(EditText... editTexts) {
        for (EditText editText : editTexts) {
            editText.setText("");
        }
    }

    private void showDatePicker(EditText editDate) {
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(requireContext());
        boolean darkThemeEnabled = sharedPreferences.getBoolean("dark_theme", false);

        final Calendar calendar = Calendar.getInstance();
        DatePickerDialog datePickerDialog = new DatePickerDialog(
                new ContextThemeWrapper(getActivity(),
                        darkThemeEnabled ? R.style.DialogThemeDark : R.style.Base_Theme_PersonalExpenseTracker),
                (view, selectedYear, selectedMonth, selectedDay) -> {
                    String selectedDate = String.format("%02d/%02d/%d",
                            selectedDay, selectedMonth + 1, selectedYear);
                    editDate.setText(selectedDate);
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
        );
        datePickerDialog.show();
    }

    public static class RecentExpenseViewHolder extends RecyclerView.ViewHolder {
        View mView;

        public RecentExpenseViewHolder(View itemView) {
            super(itemView);
            mView = itemView;
        }

        public void setTitle(String title) {
            TextView mTitle = mView.findViewById(R.id.recent_expense_title);
            mTitle.setText(title);
        }

        public void setType(String type) {
            TextView mType = mView.findViewById(R.id.recent_expense_type);
            mType.setText(type);
        }

        public void setDate(String date) {
            TextView mDate = mView.findViewById(R.id.recent_expense_date);
            mDate.setText(date);
        }

        public void setLocation(String location) {
            TextView mLocation = mView.findViewById(R.id.recent_expense_location);
            mLocation.setText(location);
        }

        public void setAmount(int amount) {
            TextView mAmount = mView.findViewById(R.id.recent_expense_amount);
            mAmount.setText(String.format("$%d", amount));
        }
    }

    @Override
    public void onStart() {
        super.onStart();
        if (recentExpensesAdapter != null) {
            recentExpensesAdapter.startListening();
        }
    }

    @Override
    public void onStop() {
        super.onStop();
        if (recentExpensesAdapter != null) {
            recentExpensesAdapter.stopListening();
        }
    }
}