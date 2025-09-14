package com.example.personalexpensetracker;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.personalexpensetracker.Model.Data;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HistoryFragment extends Fragment {

    private FirebaseAuth mAuth;
    private DatabaseReference mExpenseDatabase;
    private RecyclerView recyclerView;
    private TextView expenseTotalSum;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View myview = inflater.inflate(R.layout.fragment_history, container, false);

        initializeViews(myview);
        setupRecyclerView();
        loadExpenseData();

        return myview;
    }

    private void initializeViews(View view) {
        mAuth = FirebaseAuth.getInstance();
        FirebaseUser mUser = mAuth.getCurrentUser();
        String uid = mUser.getUid();
        mExpenseDatabase = FirebaseDatabase.getInstance().getReference().child("ExpenseData").child(uid);

        expenseTotalSum = view.findViewById(R.id.expense_txt_result);
        recyclerView = view.findViewById(R.id.recycler_id_expense);
    }

    private void setupRecyclerView() {
        LinearLayoutManager layoutManager = new LinearLayoutManager(getActivity());
        layoutManager.setReverseLayout(true);
        layoutManager.setStackFromEnd(true);
        recyclerView.setHasFixedSize(true);
        recyclerView.setLayoutManager(layoutManager);
    }

    private void loadExpenseData() {
        mExpenseDatabase.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int totalValue = 0;
                Map<String, List<Data>> groupedExpenses = new LinkedHashMap<>();
                Map<String, Integer> dateTotals = new HashMap<>();

                for (DataSnapshot mySnapshot : snapshot.getChildren()) {
                    Data data = mySnapshot.getValue(Data.class);
                    if (data != null) {
                        totalValue += data.getAmount();

                        String date = data.getDate();
                        if (!groupedExpenses.containsKey(date)) {
                            groupedExpenses.put(date, new ArrayList<>());
                            dateTotals.put(date, 0);
                        }
                        groupedExpenses.get(date).add(data);
                        dateTotals.put(date, dateTotals.get(date) + data.getAmount());
                    }
                }

                expenseTotalSum.setText(String.format("£%d", totalValue));
                setupGroupedAdapter(groupedExpenses, dateTotals);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(getActivity(), "Failed to load expenses: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                Log.e("HistoryFragment", "Database error: ", error.toException());
            }
        });
    }

    private void setupGroupedAdapter(Map<String, List<Data>> groupedExpenses,
                                     Map<String, Integer> dateTotals) {
        List<String> sortedDates = new ArrayList<>(groupedExpenses.keySet());
        Collections.sort(sortedDates, Collections.reverseOrder());

        GroupedExpenseAdapter adapter = new GroupedExpenseAdapter(sortedDates, groupedExpenses, dateTotals);
        recyclerView.setAdapter(adapter);
    }

    public static class GroupedExpenseAdapter extends RecyclerView.Adapter<GroupedExpenseAdapter.GroupedExpenseViewHolder> {
        private final List<String> dates;
        private final Map<String, List<Data>> groupedExpenses;
        private final Map<String, Integer> dateTotals;

        public GroupedExpenseAdapter(List<String> dates,
                                     Map<String, List<Data>> groupedExpenses,
                                     Map<String, Integer> dateTotals) {
            this.dates = dates;
            this.groupedExpenses = groupedExpenses;
            this.dateTotals = dateTotals;
        }

        @NonNull
        @Override
        public GroupedExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.expense_recycler_data, parent, false);
            return new GroupedExpenseViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull GroupedExpenseViewHolder holder, int position) {
            String date = dates.get(position);
            List<Data> expenses = groupedExpenses.get(date);
            Integer total = dateTotals.get(date);

            if (expenses != null && total != null) {
                holder.bind(date, total, expenses);
            } else {
                Log.e("GroupedExpenseAdapter", "No expenses found for date: " + date);
            }
        }

        @Override
        public int getItemCount() {
            return dates.size();
        }

        static class GroupedExpenseViewHolder extends RecyclerView.ViewHolder {
            private final TextView dateText;
            private final TextView dateTotalText;
            private final LinearLayout expensesContainer;
            private final DatabaseReference mExpenseDatabase;
            private final FirebaseAuth mAuth;

            public GroupedExpenseViewHolder(@NonNull View itemView) {
                super(itemView);
                dateText = itemView.findViewById(R.id.date_text_expense);
                dateTotalText = itemView.findViewById(R.id.date_total_text);
                expensesContainer = itemView.findViewById(R.id.expenses_container);

                mAuth = FirebaseAuth.getInstance();
                FirebaseUser mUser = mAuth.getCurrentUser();
                String uid = mUser.getUid();
                mExpenseDatabase = FirebaseDatabase.getInstance().getReference().child("ExpenseData").child(uid);
            }

            public void bind(String date, int total, List<Data> expenses) {
                dateText.setText(date);
                dateTotalText.setText(String.format("£%d", total));
                expensesContainer.removeAllViews();

                for (Data expense : expenses) {
                    View expenseView = LayoutInflater.from(itemView.getContext())
                            .inflate(R.layout.expense_item, expensesContainer, false);

                    TextView title = expenseView.findViewById(R.id.title_text_expense);
                    TextView type = expenseView.findViewById(R.id.type_text_expense);
                    TextView location = expenseView.findViewById(R.id.location_text_expense);
                    TextView amount = expenseView.findViewById(R.id.amount_text_expense);
                    ImageView deleteIcon = expenseView.findViewById(R.id.delete_icon);
                    ImageView editIcon = expenseView.findViewById(R.id.edit_icon);

                    title.setText(expense.getTitle() != null ? expense.getTitle() : "No Title");
                    type.setText(expense.getType() != null ? expense.getType() : "No Type");
                    location.setText(expense.getLocation() != null ? expense.getLocation() : "No Location");
                    amount.setText(String.format("£%d", expense.getAmount()));

                    editIcon.setOnClickListener(v -> showEditDialog(expense));

                    deleteIcon.setOnClickListener(v -> {
                        AlertDialog.Builder builder = new AlertDialog.Builder(itemView.getContext());
                        builder.setTitle("Delete Expense");
                        builder.setMessage("Are you sure you want to delete this expense?");
                        builder.setPositiveButton("Yes", (dialog, which) -> {
                            mExpenseDatabase.child(expense.getId()).removeValue()
                                    .addOnCompleteListener(task -> {
                                        if (task.isSuccessful()) {
                                            Toast.makeText(itemView.getContext(),
                                                    "Expense deleted", Toast.LENGTH_SHORT).show();
                                        } else {
                                            Toast.makeText(itemView.getContext(),
                                                    "Failed to delete expense", Toast.LENGTH_SHORT).show();
                                        }
                                    });
                        });
                        builder.setNegativeButton("No", (dialog, which) -> dialog.dismiss());
                        builder.create().show();
                    });

                    expensesContainer.addView(expenseView);
                }
            }

            private void showEditDialog(Data expense) {
                AlertDialog.Builder builder = new AlertDialog.Builder(itemView.getContext());
                View dialogView = LayoutInflater.from(itemView.getContext()).inflate(R.layout.dialog_edit_expense, null);
                builder.setView(dialogView);
                AlertDialog dialog = builder.create();

                EditText editTitle = dialogView.findViewById(R.id.edit_title);
                EditText editType = dialogView.findViewById(R.id.edit_type);
                EditText editAmount = dialogView.findViewById(R.id.edit_amount);
                EditText editLocation = dialogView.findViewById(R.id.edit_location);
                EditText editDate = dialogView.findViewById(R.id.edit_date);
                Button btnUpdate = dialogView.findViewById(R.id.btn_update);

                editTitle.setText(expense.getTitle());
                editType.setText(expense.getType());
                editAmount.setText(String.valueOf(expense.getAmount()));
                editLocation.setText(expense.getLocation());
                editDate.setText(expense.getDate());

                btnUpdate.setOnClickListener(v -> {
                    String title = editTitle.getText().toString().trim();
                    String type = editType.getText().toString().trim();
                    String amountStr = editAmount.getText().toString().trim();
                    String location = editLocation.getText().toString().trim();
                    String date = editDate.getText().toString().trim();

                    if (validateInput(title, type, amountStr, location, date)) {
                        try {
                            int amount = Integer.parseInt(amountStr);
                            updateExpense(expense.getId(), title, type, amount, location, date);
                            dialog.dismiss();
                        } catch (NumberFormatException e) {
                            Toast.makeText(itemView.getContext(), "Invalid amount", Toast.LENGTH_SHORT).show();
                        }
                    }
                });

                dialog.show();
            }

            private boolean validateInput(String title, String type, String amount, String location, String date) {
                if (TextUtils.isEmpty(title)) {
                    Toast.makeText(itemView.getContext(), "Title is required", Toast.LENGTH_SHORT).show();
                    return false;
                }
                if (TextUtils.isEmpty(type)) {
                    Toast.makeText(itemView.getContext(), "Type is required", Toast.LENGTH_SHORT).show();
                    return false;
                }
                if (TextUtils.isEmpty(amount)) {
                    Toast.makeText(itemView.getContext(), "Amount is required", Toast.LENGTH_SHORT).show();
                    return false;
                }
                if (TextUtils.isEmpty(location)) {
                    Toast.makeText(itemView.getContext(), "Location is required", Toast.LENGTH_SHORT).show();
                    return false;
                }
                if (TextUtils.isEmpty(date)) {
                    Toast.makeText(itemView.getContext(), "Date is required", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }

            private void updateExpense(String expenseId, String title, String type, int amount, String location, String date) {
                Data updatedData = new Data(
                        amount,
                        type,
                        date,
                        expenseId,
                        location,
                        title,
                        new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault()).format(new Date())
                );

                mExpenseDatabase.child(expenseId).setValue(updatedData)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                Toast.makeText(itemView.getContext(), "Expense updated successfully", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(itemView.getContext(), "Failed to update expense", Toast.LENGTH_SHORT).show();
                            }
                        });
            }
        }
    }
}