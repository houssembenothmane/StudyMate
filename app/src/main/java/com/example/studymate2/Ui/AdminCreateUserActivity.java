package com.example.studymate2.Ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AdminCreateUserActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final List<ApiModels.TrackLevel> trackLevels = new ArrayList<>();
    private ApiClient api;
    private SessionManager session;
    private EditText identifierInput;
    private EditText passwordInput;
    private EditText firstNameInput;
    private EditText lastNameInput;
    private Spinner roleSpinner;
    private Spinner trackLevelSpinner;
    private LinearLayout trackLevelContainer;
    private ProgressBar progressBar;
    private TextView messageText;
    private Button submitButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_create_user);

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        identifierInput = findViewById(R.id.input_new_identifier);
        passwordInput = findViewById(R.id.input_new_password);
        firstNameInput = findViewById(R.id.input_first_name);
        lastNameInput = findViewById(R.id.input_last_name);
        roleSpinner = findViewById(R.id.spinner_role);
        trackLevelSpinner = findViewById(R.id.spinner_track_level);
        trackLevelContainer = findViewById(R.id.track_level_container);
        progressBar = findViewById(R.id.create_user_progress);
        messageText = findViewById(R.id.create_user_message);
        submitButton = findViewById(R.id.button_submit_user);
        Button backButton = findViewById(R.id.button_back);

        String[] roleLabels = {
                getString(R.string.role_student),
                getString(R.string.role_teacher),
                getString(R.string.role_admin)
        };
        ArrayAdapter<String> roleAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                roleLabels
        );
        roleAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        roleSpinner.setAdapter(roleAdapter);
        roleSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(
                    android.widget.AdapterView<?> parent,
                    View view,
                    int position,
                    long id
            ) {
                trackLevelContainer.setVisibility(position == 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
                trackLevelContainer.setVisibility(View.GONE);
            }
        });
        backButton.setOnClickListener(view -> finish());
        submitButton.setOnClickListener(view -> submit());

        loadTrackLevels();
    }

    private void loadTrackLevels() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                List<ApiModels.TrackLevel> options = api.getAdminTrackLevels(token);
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    trackLevels.clear();
                    trackLevels.addAll(options);
                    ArrayAdapter<ApiModels.TrackLevel> adapter = new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_spinner_item,
                            trackLevels
                    );
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                    trackLevelSpinner.setAdapter(adapter);
                    if (options.isEmpty()) {
                        showMessage(getString(R.string.no_track_levels));
                    }
                });
            } catch (ApiException exception) {
                handleApiFailure(exception);
            } catch (IOException | org.json.JSONException exception) {
                showError(getString(R.string.error_server_connection));
            }
        });
    }

    private void submit() {
        clearFieldErrors();
        String identifier = identifierInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
        String firstName = firstNameInput.getText().toString().trim();
        String lastName = lastNameInput.getText().toString().trim();
        int rolePosition = roleSpinner.getSelectedItemPosition();
        String role = rolePosition == 0 ? "student" : rolePosition == 1 ? "teacher" : "admin";

        boolean valid = true;
        if (identifier.isEmpty()) {
            identifierInput.setError(getString(R.string.error_identifier_required));
            valid = false;
        }
        if (password.length() < 8) {
            passwordInput.setError(getString(R.string.error_password_minimum));
            valid = false;
        }
        if (firstName.isEmpty()) {
            firstNameInput.setError(getString(R.string.error_required));
            valid = false;
        }
        if (lastName.isEmpty()) {
            lastNameInput.setError(getString(R.string.error_required));
            valid = false;
        }

        String trackLevelId = null;
        if ("student".equals(role)) {
            if (trackLevels.isEmpty() || trackLevelSpinner.getSelectedItem() == null) {
                showMessage(getString(R.string.no_track_levels));
                valid = false;
            } else {
                trackLevelId = ((ApiModels.TrackLevel) trackLevelSpinner.getSelectedItem()).id;
            }
        }
        if (!valid) return;

        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        setLoading(true);
        String selectedTrackLevelId = trackLevelId;
        executor.execute(() -> {
            try {
                api.createUser(
                        token,
                        identifier,
                        password,
                        firstName,
                        lastName,
                        role,
                        selectedTrackLevelId
                );
                runOnUiThread(() -> {
                    setLoading(false);
                    Toast.makeText(this, R.string.user_created, Toast.LENGTH_LONG).show();
                    finish();
                });
            } catch (ApiException exception) {
                if (exception.isUnauthorized()) {
                    session.clear();
                    runOnUiThread(this::goToLogin);
                } else {
                    showError(exception.getMessage());
                }
            } catch (IOException | org.json.JSONException exception) {
                showError(getString(R.string.error_server_connection));
            }
        });
    }

    private void clearFieldErrors() {
        identifierInput.setError(null);
        passwordInput.setError(null);
        firstNameInput.setError(null);
        lastNameInput.setError(null);
        messageText.setVisibility(View.GONE);
    }

    private void handleApiFailure(ApiException exception) {
        if (exception.isUnauthorized()) {
            session.clear();
            runOnUiThread(this::goToLogin);
        } else {
            showError(exception.getMessage());
        }
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        submitButton.setEnabled(!loading);
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            setLoading(false);
            showMessage(message);
        });
    }

    private void showMessage(String message) {
        messageText.setText(message);
        messageText.setVisibility(View.VISIBLE);
    }

    private void goToLogin() {
        Intent intent = new Intent(this, com.example.studymate2.Ui.LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
