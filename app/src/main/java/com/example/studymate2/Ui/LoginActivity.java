package com.example.studymate2.Ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;


import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LoginActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private SessionManager session;
    private EditText identifierInput;
    private EditText passwordInput;
    private Button loginButton;
    private ProgressBar progressBar;
    private TextView messageText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        identifierInput = findViewById(R.id.input_identifier);
        passwordInput = findViewById(R.id.input_password);
        loginButton = findViewById(R.id.button_login);
        progressBar = findViewById(R.id.login_progress);
        messageText = findViewById(R.id.login_message);
        loginButton.setOnClickListener(view -> signIn());

        String savedToken = session.getToken();
        if (savedToken != null && !savedToken.isEmpty()) {
            validateExistingSession(savedToken);
        }
    }

    private void signIn() {
        String identifier = identifierInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        identifierInput.setError(null);
        passwordInput.setError(null);
        messageText.setVisibility(View.GONE);

        boolean valid = true;
        if (identifier.isEmpty()) {
            identifierInput.setError(getString(R.string.error_identifier_required));
            valid = false;
        }
        if (password.length() < 8) {
            passwordInput.setError(getString(R.string.error_password_minimum));
            valid = false;
        }
        if (!valid) return;

        setLoading(true);
        executor.execute(() -> {
            try {
                ApiModels.LoginResult result = api.login(identifier, password);
                session.saveToken(result.token);
                runOnUiThread(this::openDashboard);
            } catch (IOException | ApiException | org.json.JSONException exception) {
                runOnUiThread(() -> {
                    setLoading(false);
                    showMessage(readableError(exception));
                });
            }
        });
    }

    private void validateExistingSession(String token) {
        setLoading(true);
        executor.execute(() -> {
            try {
                api.getCurrentUser(token);
                runOnUiThread(this::openDashboard);
            } catch (ApiException exception) {
                if (exception.isUnauthorized()) session.clear();
                runOnUiThread(() -> {
                    setLoading(false);
                    if (!exception.isUnauthorized()) showMessage(readableError(exception));
                });
            } catch (IOException | org.json.JSONException exception) {
                runOnUiThread(() -> {
                    setLoading(false);
                    showMessage(readableError(exception));
                });
            }
        });
    }

    private String readableError(Exception exception) {
        if (exception instanceof ApiException) {
            return exception.getMessage();
        }
        return getString(R.string.error_server_connection);
    }

    private void setLoading(boolean loading) {
        loginButton.setEnabled(!loading);
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
    }

    private void showMessage(String message) {
        messageText.setText(message);
        messageText.setVisibility(View.VISIBLE);
    }

    private void openDashboard() {
        Intent intent = new Intent(this, SubjectListActivity.class);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
