package com.example.studymate2.Ui;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AssessmentListActivity extends AppCompatActivity {
    public static final String EXTRA_ASSESSMENT_ID = "assessment_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private SessionManager session;
    private AssessmentAdapter adapter;
    private ProgressBar progressBar;
    private TextView emptyText;
    private boolean resumedOnce;
    private boolean loadedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_assessment_list);

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        progressBar = findViewById(R.id.assessments_progress);
        emptyText = findViewById(R.id.assessments_empty);
        Button backButton = findViewById(R.id.button_back);
        backButton.setOnClickListener(view -> finish());

        RecyclerView list = findViewById(R.id.assessments_list);
        adapter = new AssessmentAdapter(assessment -> {
            Intent intent = new Intent(this, TakeAssessmentActivity.class);
            intent.putExtra(EXTRA_ASSESSMENT_ID, assessment.id);
            startActivity(intent);
        });
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);
        loadAssessments();
    }

    private void loadAssessments() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                List<ApiModels.AssessmentSummary> assessments = api.getAssessments(token);
                runOnUiThread(() -> {
                    loadedOnce = true;
                    progressBar.setVisibility(View.GONE);
                    adapter.setItems(assessments);
                    emptyText.setVisibility(assessments.isEmpty() ? View.VISIBLE : View.GONE);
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

    private void showError(String message) {
        runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (resumedOnce && loadedOnce) loadAssessments();
        resumedOnce = true;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}