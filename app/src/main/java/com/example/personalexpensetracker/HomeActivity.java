package com.example.personalexpensetracker;

import static com.example.personalexpensetracker.R.*;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.appcompat.widget.Toolbar;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationView;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

public class HomeActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private ActionBarDrawerToggle toggle;
    private BottomNavigationView bottomNavigationView;
    private FrameLayout frameLayout;
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_home);

        // Initialize Firebase Auth
        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();

        // Initialize Toolbar
        Toolbar toolbar = findViewById(R.id.my_toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setTitle("Expense Manager");
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        // Initialize DrawerLayout and NavigationView
        drawerLayout = findViewById(R.id.drawer_layout);
        NavigationView navigationView = findViewById(R.id.navView);

        // Set up the ActionBarDrawerToggle
        toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar,
                R.string.navigation_drawer_open,
                R.string.navigation_drawer_close
        );
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        // Set navigation item selected listener
        navigationView.setNavigationItemSelectedListener(this);

        bottomNavigationView = findViewById(R.id.bottomNavigationbar);
        frameLayout = findViewById(R.id.main_frame);

        bottomNavigationView.setOnNavigationItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.dashboard) {
                loadFragment(new DashboardFragment());
            } else if (id == R.id.expense) {
                loadFragment(new ExpenseFragment());
            } else if (id == R.id.history) {
                loadFragment(new HistoryFragment());
            }

            drawerLayout.closeDrawer(GravityCompat.START);
            return true;
        });

        // Load default fragment
        if (savedInstanceState == null) {
            loadFragment(new DashboardFragment());
            navigationView.setCheckedItem(R.id.dashboard);
        }
    }

    private void loadFragment(Fragment fragment) {
        FragmentTransaction ft = getSupportFragmentManager().beginTransaction();
        ft.replace(R.id.main_frame, fragment);
        ft.commit();
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        if (toggle.onOptionsItemSelected(item)) {
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.dashboard) {
            loadFragment(new DashboardFragment());
        } else if (id == R.id.expense) {
            loadFragment(new ExpenseFragment());
        } else if (id == R.id.history) {
            loadFragment(new HistoryFragment());
        } else if (id == R.id.setting) {
            showSettingsDialog();
        } else if (id == R.id.logout) {
            confirmLogout();
        }

        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void showSettingsDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_settings, null);
        builder.setView(dialogView);
        AlertDialog dialog = builder.create();

        // Initialize SharedPreferences
        SharedPreferences sharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        SharedPreferences.Editor editor = sharedPreferences.edit();

        // Initialize UI components
        SwitchCompat themeSwitch = dialogView.findViewById(R.id.theme_switch);
        TextView currentEmail = dialogView.findViewById(R.id.current_email);
        EditText newEmail = dialogView.findViewById(R.id.new_email);
        EditText passwordForEmail = dialogView.findViewById(R.id.password_for_email);
        EditText currentPassword = dialogView.findViewById(R.id.current_password);
        EditText newPassword = dialogView.findViewById(R.id.new_password);
        EditText confirmNewPassword = dialogView.findViewById(R.id.confirm_new_password);
        Button btnChangeEmail = dialogView.findViewById(R.id.btn_change_email);
        Button btnChangePassword = dialogView.findViewById(R.id.btn_change_password);
        Button btnSave = dialogView.findViewById(R.id.btn_save_settings);
        Button btnCancel = dialogView.findViewById(R.id.btn_cancel_settings);

        // Set current values
        themeSwitch.setChecked(sharedPreferences.getBoolean("dark_theme", false));
        if (currentUser != null && currentUser.getEmail() != null) {
            currentEmail.setText(currentUser.getEmail());
        }

        // Email change functionality
        btnChangeEmail.setOnClickListener(v -> {
            String email = newEmail.getText().toString().trim();
            String password = passwordForEmail.getText().toString().trim();

            if (TextUtils.isEmpty(email)) {
                newEmail.setError("Enter new email");
                return;
            }

            if (TextUtils.isEmpty(password)) {
                passwordForEmail.setError("Enter your password");
                return;
            }

            changeEmail(email, password, dialog);
        });

        // Password change functionality
        btnChangePassword.setOnClickListener(v -> {
            String oldPass = currentPassword.getText().toString().trim();
            String newPass = newPassword.getText().toString().trim();
            String confirmPass = confirmNewPassword.getText().toString().trim();

            if (TextUtils.isEmpty(oldPass)) {
                currentPassword.setError("Enter current password");
                return;
            }

            if (TextUtils.isEmpty(newPass)) {
                newPassword.setError("Enter new password");
                return;
            }

            if (TextUtils.isEmpty(confirmPass)) {
                confirmNewPassword.setError("Confirm new password");
                return;
            }

            if (!newPass.equals(confirmPass)) {
                confirmNewPassword.setError("Passwords don't match");
                return;
            }

            if (newPass.length() < 6) {
                newPassword.setError("Password too short (min 6 chars)");
                return;
            }

            changePassword(oldPass, newPass, dialog);
        });

        // Save theme preference
        btnSave.setOnClickListener(v -> {
            boolean darkTheme = themeSwitch.isChecked();
            editor.putBoolean("dark_theme", darkTheme);
            editor.apply();

            // Restart activity to apply theme changes
            recreate();
            dialog.dismiss();
        });

        btnCancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private void changeEmail(String newEmail, String password, AlertDialog dialog) {
        if (currentUser == null) {
            Toast.makeText(this, "User not logged in", Toast.LENGTH_SHORT).show();
            return;
        }

        // Validate email format
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newEmail).matches()) {
            Toast.makeText(this, "Please enter a valid email address", Toast.LENGTH_SHORT).show();
            return;
        }

        // Check if new email is different from current email
        if (newEmail.equals(currentUser.getEmail())) {
            Toast.makeText(this, "New email cannot be same as current email", Toast.LENGTH_SHORT).show();
            return;
        }

        // Show progress dialog
        AlertDialog progressDialog = new AlertDialog.Builder(this)
                .setMessage("Updating email...")
                .setCancelable(false)
                .create();
        progressDialog.show();

        // Re-authenticate user
        AuthCredential credential = EmailAuthProvider
                .getCredential(currentUser.getEmail(), password);

        currentUser.reauthenticate(credential)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Update email
                        currentUser.updateEmail(newEmail)
                                .addOnCompleteListener(task1 -> {
                                    progressDialog.dismiss();
                                    if (task1.isSuccessful()) {
                                        Toast.makeText(HomeActivity.this,
                                                "Email updated successfully. Please verify your new email.",
                                                Toast.LENGTH_LONG).show();

                                        // Send verification email to new address
                                        sendEmailVerification();

                                        dialog.dismiss();
                                    } else {
                                        String error = task1.getException() != null ?
                                                task1.getException().getMessage() : "Unknown error";
                                        Toast.makeText(HomeActivity.this,
                                                "Error updating email: " + error,
                                                Toast.LENGTH_LONG).show();
                                    }
                                });
                    } else {
                        progressDialog.dismiss();
                        String error = task.getException() != null ?
                                task.getException().getMessage() : "Authentication failed";
                        Toast.makeText(HomeActivity.this,
                                "Authentication failed: " + error,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void sendEmailVerification() {
        if (currentUser != null) {
            currentUser.sendEmailVerification()
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(HomeActivity.this,
                                    "Verification email sent to your new email address",
                                    Toast.LENGTH_LONG).show();
                        } else {
                            Toast.makeText(HomeActivity.this,
                                    "Failed to send verification email: " +
                                            (task.getException() != null ?
                                                    task.getException().getMessage() : "Unknown error"),
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        }
    }

    private void changePassword(String oldPassword, String newPassword, AlertDialog dialog) {
        if (currentUser == null) return;

        // Re-authenticate user
        AuthCredential credential = EmailAuthProvider
                .getCredential(currentUser.getEmail(), oldPassword);

        currentUser.reauthenticate(credential)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        // Update password
                        currentUser.updatePassword(newPassword)
                                .addOnCompleteListener(task1 -> {
                                    if (task1.isSuccessful()) {
                                        Toast.makeText(HomeActivity.this,
                                                "Password updated successfully",
                                                Toast.LENGTH_SHORT).show();
                                        dialog.dismiss();
                                    } else {
                                        Toast.makeText(HomeActivity.this,
                                                "Error updating password: " + task1.getException().getMessage(),
                                                Toast.LENGTH_SHORT).show();
                                    }
                                });
                    } else {
                        Toast.makeText(HomeActivity.this,
                                "Authentication failed: " + task.getException().getMessage(),
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Yes", (dialog, which) -> logoutUser())
                .setNegativeButton("No", null)
                .show();
    }

    private void logoutUser() {
        mAuth.signOut();
        Intent intent = new Intent(HomeActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }
}