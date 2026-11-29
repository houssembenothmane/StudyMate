package com.example.studymate2;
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
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;
import com.example.studymate2.Ui.AdminCreateUserActivity;
import com.example.studymate2.Ui.LoginActivity;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class activity_subject_list extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private SessionManager session;
    private RecyclerView subjectsList;
    private SubjectAdapter adapter;
    private ProgressBar progressBar;
    private TextView nameText;
    private TextView roleText;
    private TextView emptyText;
    private Button createUserButton;
    private Button assessmentsButton;
    private String role = "student"; // set once the user is loaded

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subject_list);

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        subjectsList = findViewById(R.id.subjects_list);
        progressBar = findViewById(R.id.subjects_progress);
        nameText = findViewById(R.id.user_name);
        roleText = findViewById(R.id.user_role);
        emptyText = findViewById(R.id.subjects_empty);
        createUserButton = findViewById(R.id.button_create_user);
        assessmentsButton = findViewById(R.id.button_assessments);
        Button logoutButton = findViewById(R.id.button_logout);

        adapter = new SubjectAdapter(subject -> {
            boolean manager = "teacher".equals(role) || "admin".equals(role);
            Intent intent = new Intent(
                    this, manager ? Activity_manage_chapters.class : activity_chapter_list.class);
            intent.putExtra(activity_chapter_list.EXTRA_OFFERING_ID, subject.offeringId);
            intent.putExtra(activity_chapter_list.EXTRA_SUBJECT_NAME, subject.subjectName);
            intent.putExtra(activity_chapter_list.EXTRA_SUBJECT_CODE, subject.subjectCode);
            startActivity(intent);
        });
        subjectsList.setLayoutManager(new LinearLayoutManager(this));
        subjectsList.setAdapter(adapter);
        createUserButton.setOnClickListener(view ->
                startActivity(new Intent(this, AdminCreateUserActivity.class)));
        assessmentsButton.setOnClickListener(view ->
                startActivity(new Intent(this, AssessmentListActivity.class)));
        logoutButton.setOnClickListener(view -> signOut());

        loadDashboard();
    }

    private void loadDashboard() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        emptyText.setVisibility(View.GONE);
        executor.execute(() -> {
            try {
                ApiModels.User user = api.getCurrentUser(token);
                List<ApiModels.Subject> subjects = api.getSubjects(token);
                runOnUiThread(() -> {
                    role = user.role;
                    progressBar.setVisibility(View.GONE);
                    nameText.setText(getString(
                            R.string.welcome_user,
                            user.firstName,
                            user.lastName
                    ));
                    roleText.setText(roleLabel(user.role));
                    createUserButton.setVisibility(
                            "admin".equals(user.role) ? View.VISIBLE : View.GONE
                    );
                    assessmentsButton.setVisibility(
                            "student".equals(user.role) ? View.VISIBLE : View.GONE
                    );
                    adapter.setItems(subjects);
                    emptyText.setVisibility(subjects.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (ApiException exception) {
                handleApiFailure(exception);
            } catch (IOException | org.json.JSONException exception) {
                runOnUiThread(() -> {
                    progressBar.setVisibility(View.GONE);
                    Toast.makeText(this, R.string.error_server_connection, Toast.LENGTH_LONG).show();
                });
            }
        });
    }

    private String roleLabel(String role) {
        if ("admin".equals(role)) return getString(R.string.role_admin);
        if ("teacher".equals(role)) return getString(R.string.role_teacher);
        return getString(R.string.role_student);
    }

    private void handleApiFailure(ApiException exception) {
        if (exception.isUnauthorized()) {
            session.clear();
            runOnUiThread(this::goToLogin);
            return;
        }
        runOnUiThread(() -> {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
        });
    }

    private void signOut() {
        session.clear();
        goToLogin();
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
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