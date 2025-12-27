package com.example.notetest;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.util.Patterns;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

public class SecurityActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "NoteAppPrefs";
    private static final String KEY_EMAIL = "KEY_EMAIL";
    private static final String KEY_PASSWORD = "KEY_PASSWORD";
    private static final String KEY_NAME = "KEY_NAME";

    private EditText etName;
    private EditText etEmail;
    private EditText etPassword;
    private EditText etConfirmPassword;
    private Button btnAction;
    private TextView tvForgotPassword;
    private TextView tvSwitchMode;

    private SharedPreferences sharedPreferences;
    private boolean isRegisterMode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_security);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirmPassword = findViewById(R.id.etConfirmPassword); // new
        btnAction = findViewById(R.id.btnAction);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        tvSwitchMode = findViewById(R.id.tvSwitchMode);

        sharedPreferences = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        String legacyEmail = sharedPreferences.getString(KEY_EMAIL, null);
        String legacyPass = sharedPreferences.getString(KEY_PASSWORD, null);
        String legacyName = sharedPreferences.getString(KEY_NAME, null);
        DataHelper dh = new DataHelper(this);
        if (legacyEmail != null && legacyPass != null && !dh.userExistsInDb(legacyEmail)) {
            dh.addUserToDb(legacyName == null ? "" : legacyName, legacyEmail, legacyPass);
        }

        String currentUser = dh.getCurrentUser();
        if (currentUser != null && dh.userExistsInDb(currentUser)) {
            Intent intent = new Intent(SecurityActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
            return;
        }

        boolean anyUser = dh.hasAnyUserInDb();
        if (!anyUser) {
            isRegisterMode = true;
            btnAction.setText("REGISTER");
            tvForgotPassword.setVisibility(View.GONE);
            if (etName != null) etName.setVisibility(View.VISIBLE);
            if (etConfirmPassword != null) etConfirmPassword.setVisibility(View.VISIBLE); // show confirm when forced register
            if (tvSwitchMode != null) tvSwitchMode.setText("Đã có tài khoản? Đăng nhập");
        } else {
            isRegisterMode = false;
            btnAction.setText("LOGIN");
            tvForgotPassword.setVisibility(View.VISIBLE);
            if (etName != null) etName.setVisibility(View.GONE);
            if (etConfirmPassword != null) etConfirmPassword.setVisibility(View.GONE); // hide confirm for login
            if (tvSwitchMode != null) tvSwitchMode.setText("Chưa có tài khoản? Đăng ký");
        }

        btnAction.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleButtonClick();
            }
        });

        tvForgotPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                handleForgotPassword();
            }
        });

        tvSwitchMode.setOnClickListener(v -> toggleMode());
    }

    private void toggleMode() {
        isRegisterMode = !isRegisterMode;
        if (isRegisterMode) {
            btnAction.setText("REGISTER");
            tvForgotPassword.setVisibility(View.GONE);
            if (etName != null) etName.setVisibility(View.VISIBLE);
            if (etConfirmPassword != null) etConfirmPassword.setVisibility(View.VISIBLE);
            if (tvSwitchMode != null) tvSwitchMode.setText("Đã có tài khoản? Đăng nhập");
            etName.requestFocus();
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(etName, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        } else {
            btnAction.setText("LOGIN");
            tvForgotPassword.setVisibility(View.VISIBLE);
            if (etName != null) {
                etName.setVisibility(View.GONE);
                etName.setText("");
            }
            if (etConfirmPassword != null) {
                etConfirmPassword.setVisibility(View.GONE);
                etConfirmPassword.setText("");
            }
            if (tvSwitchMode != null) tvSwitchMode.setText("Chưa có tài khoản? Đăng ký");
            if (etEmail != null) {
                etEmail.requestFocus();
                android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (imm != null) imm.showSoftInput(etEmail, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            }
            if (etPassword != null) etPassword.setText("");
        }
    }

    private boolean isValidEmail(String email) {
        return !TextUtils.isEmpty(email) && Patterns.EMAIL_ADDRESS.matcher(email).matches();
    }

    private void handleButtonClick() {
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString().trim();

        DataHelper dh = new DataHelper(this);

        if (isRegisterMode) {
            String name = etName != null ? etName.getText().toString().trim() : "";
            String confirm = etConfirmPassword != null ? etConfirmPassword.getText().toString().trim() : "";

            if (TextUtils.isEmpty(name) || TextUtils.isEmpty(email) || TextUtils.isEmpty(password) || TextUtils.isEmpty(confirm)) {
                Toast.makeText(this, "Name, Email and Password không thể rỗng", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!isValidEmail(email)) {
                Toast.makeText(this, "Email không hợp lệ", Toast.LENGTH_SHORT).show();
                return;
            }

            // Enforce minimum password length
            if (password.length() < 6) {
                Toast.makeText(this, "Mật khẩu phải ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
                return;
            }

            // Confirm password must match
            if (!password.equals(confirm)) {
                Toast.makeText(this, "Confirm Password không khớp", Toast.LENGTH_SHORT).show();
                return;
            }

            boolean created = dh.addUserToDb(name, email, password);
            if (!created) {
                Toast.makeText(this, "Email đã tồn tại", Toast.LENGTH_SHORT).show();
                return;
            }

            dh.setCurrentUser(email);
            dh.setUserName(email, name);

            Toast.makeText(this, "Registration successful", Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(SecurityActivity.this, MainActivity.class);
            startActivity(intent);
            finish();

        } else {
            if (TextUtils.isEmpty(email) || TextUtils.isEmpty(password)) {
                Toast.makeText(this, "Email và Password không thể rỗng", Toast.LENGTH_SHORT).show();
                return;
            }

            if (!isValidEmail(email)) {
                Toast.makeText(this, "Email không hợp lệ", Toast.LENGTH_SHORT).show();
                return;
            }

            boolean ok = dh.authenticateDb(email, password);
            if (ok) {
                dh.setCurrentUser(email);
                String n = dh.getUserNameFromDb(email);
                if (n != null) dh.setUserName(email, n);

                Toast.makeText(this, "Đăng nhập thành công", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(SecurityActivity.this, MainActivity.class);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "Sai email hoặc password", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void handleForgotPassword() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Quên mật khẩu");
        builder.setMessage("Nhập mail đăng ký của bạn :");

        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        builder.setView(input);

        builder.setPositiveButton("Verify", (dialog, which) -> {
            String enteredEmail = input.getText().toString().trim();
            DataHelper dh = new DataHelper(SecurityActivity.this);
            if (enteredEmail.isEmpty() || !isValidEmail(enteredEmail)) {
                Toast.makeText(SecurityActivity.this, "Email không hợp lệ", Toast.LENGTH_SHORT).show();
            } else if (!dh.userExistsInDb(enteredEmail)) {
                Toast.makeText(SecurityActivity.this, "Không tìm thấy email", Toast.LENGTH_SHORT).show();
            } else {
                showResetPasswordDialog(enteredEmail);
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void showResetPasswordDialog(String email) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Đổi Mật Khẩu");
        builder.setMessage("Nhập mật khẩu mới của bạn :");

        final EditText input = new EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        builder.setView(input);

        builder.setPositiveButton("Cập Nhật", (dialog, which) -> {
            String newPassword = input.getText().toString().trim();

            if (TextUtils.isEmpty(newPassword)) {
                Toast.makeText(SecurityActivity.this, "Mật Khẩu không thể rổng", Toast.LENGTH_SHORT).show();
                return;
            }

            // Enforce minimum password length on reset
            if (newPassword.length() < 6) {
                Toast.makeText(SecurityActivity.this, "Mật khẩu phải ít nhất 6 ký tự", Toast.LENGTH_SHORT).show();
                return;
            }

            DataHelper dh = new DataHelper(SecurityActivity.this);
            boolean ok = dh.updatePasswordInDb(email, newPassword);
            if (ok) {
                Toast.makeText(SecurityActivity.this, "Mật Khẩu Cập Nhật Thành Công", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(SecurityActivity.this, "Cập Nhật Mật Khẩu Thất Bại", Toast.LENGTH_SHORT).show();
            }
        });

        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }
}
