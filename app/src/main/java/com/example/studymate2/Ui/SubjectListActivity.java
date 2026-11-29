package edu.esprit.studymate.ui;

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

import edu.esprit.studymate.BuildConfig;
import edu.esprit.studymate.R;
import edu.esprit.studymate.data.ApiClient;
import edu.esprit.studymate.data.ApiException;
import edu.esprit.studymate.data.ApiModels;
import edu.esprit.studymate.data.LocalDb;
import edu.esprit.studymate.data.OfflineApi;
import edu.esprit.studymate.data.SessionManager;

import java.io.IOException;
import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SubjectListActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private OfflineApi offlineApi;
    private LocalDb localDb;
    private SessionManager session;
    private RecyclerView subjectsList;
    private SubjectAdapter adapter;
    private ProgressBar progressBar;
    private TextView nameText;
    private TextView roleText;
    private TextView emptyText;
    private TextView offlineStatus;
    private Button createUserButton;
    private Button assessmentsButton;
    private Button offlineButton;
    private String role = "student"; // set once the user is known

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_subject_list);

        api = new ApiClient(BuildConfig.API_BASE_URL);
        offlineApi = new OfflineApi(api);
        localDb = LocalDb.get(this);
        session = new SessionManager(this);
        subjectsList = findViewById(R.id.subjects_list);
        progressBar = findViewById(R.id.subjects_progress);
        nameText = findViewById(R.id.user_name);
        roleText = findViewById(R.id.user_role);
        emptyText = findViewById(R.id.subjects_empty);
        offlineStatus = findViewById(R.id.offline_status);
        createUserButton = findViewById(R.id.button_create_user);
        assessmentsButton = findViewById(R.id.button_assessments);
        offlineButton = findViewById(R.id.button_offline);
        Button logoutButton = findViewById(R.id.button_logout);

        adapter = new SubjectAdapter(subject -> {
            boolean manager = "teacher".equals(role) || "admin".equals(role);
            Intent intent = new Intent(
                    this, manager ? ManageChaptersActivity.class : ChapterListActivity.class);
            intent.putExtra(ChapterListActivity.EXTRA_OFFERING_ID, subject.offeringId);
            intent.putExtra(ChapterListActivity.EXTRA_SUBJECT_NAME, subject.subjectName);
            intent.putExtra(ChapterListActivity.EXTRA_SUBJECT_CODE, subject.subjectCode);
            startActivity(intent);
        });
        subjectsList.setLayoutManager(new LinearLayoutManager(this));
        subjectsList.setAdapter(adapter);
        createUserButton.setOnClickListener(view ->
                startActivity(new Intent(this, AdminCreateUserActivity.class)));
        assessmentsButton.setOnClickListener(view ->
                startActivity(new Intent(this, AssessmentListActivity.class)));
        offlineButton.setOnClickListener(view -> syncOffline(false));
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
                runOnUiThread(() -> showDashboard(user, subjects, false));
                // first time on this phone: download the lessons for offline use automatically
                if ("student".equals(user.role) && !localDb.hasData()) syncOffline(true);
            } catch (ApiException exception) {
                handleApiFailure(exception);
            } catch (IOException | org.json.JSONException exception) {
                // no connection: show the copy stored on the phone
                ApiModels.User cachedUser = localDb.getUser();
                List<ApiModels.Subject> cachedSubjects = localDb.getSubjects();
                runOnUiThread(() -> {
                    if (cachedUser == null || cachedSubjects.isEmpty()) {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(this, R.string.error_server_connection, Toast.LENGTH_LONG).show();
                    } else {
                        showDashboard(cachedUser, cachedSubjects, true);
                    }
                });
            }
        });
    }

    private void showDashboard(ApiModels.User user, List<ApiModels.Subject> subjects, boolean offline) {
        if (isFinishing() || isDestroyed()) return;
        role = user.role;
        progressBar.setVisibility(View.GONE);
        nameText.setText(getString(R.string.welcome_user, user.firstName, user.lastName));
        roleText.setText(roleLabel(user.role));
        createUserButton.setVisibility("admin".equals(user.role) ? View.VISIBLE : View.GONE);
        boolean student = "student".equals(user.role);
        assessmentsButton.setVisibility(student && !offline ? View.VISIBLE : View.GONE);
        offlineButton.setVisibility(student && !offline ? View.VISIBLE : View.GONE);
        offlineStatus.setVisibility(student ? View.VISIBLE : View.GONE);
        refreshOfflineStatus(offline);
        adapter.setItems(subjects);
        emptyText.setVisibility(subjects.isEmpty() ? View.VISIBLE : View.GONE);
    }

    /** Downloads every subject, chapter and lesson text of the student into the phone database. */
    private void syncOffline(boolean silent) {
        String token = session.getToken();
        if (token == null || token.isEmpty()) return;
        if (!silent) {
            offlineButton.setEnabled(false);
            Toast.makeText(this, R.string.offline_downloading, Toast.LENGTH_SHORT).show();
        }
        executor.execute(() -> {
            try {
                String pack = offlineApi.downloadPack(token);
                localDb.replaceAll(pack);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    offlineButton.setEnabled(true);
                    refreshOfflineStatus(false);
                    if (!silent) Toast.makeText(this, R.string.offline_done, Toast.LENGTH_LONG).show();
                });
            } catch (ApiException exception) {
                if (exception.isUnauthorized()) {
                    session.clear();
                    localDb.clear();
                    runOnUiThread(this::goToLogin);
                } else {
                    syncFailed(silent, exception.getMessage());
                }
            } catch (IOException | org.json.JSONException exception) {
                syncFailed(silent, getString(R.string.offline_failed));
            }
        });
    }

    private void syncFailed(boolean silent, String message) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            offlineButton.setEnabled(true);
            if (!silent) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        });
    }

    private void refreshOfflineStatus(boolean offlineMode) {
        String last = localDb.getLastSync();
        if (last == null) {
            offlineStatus.setText(R.string.offline_status_none);
        } else if (offlineMode) {
            offlineStatus.setText(getString(R.string.offline_status_mode, formatSync(last)));
        } else {
            offlineStatus.setText(getString(R.string.offline_status_ready, formatSync(last)));
        }
    }

    private String formatSync(String iso) {
        SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US);
        parser.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            Date date = parser.parse(iso);
            if (date != null) {
                return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date);
            }
        } catch (ParseException ignored) {
            // fall through
        }
        return iso;
    }

    private String roleLabel(String role) {
        if ("admin".equals(role)) return getString(R.string.role_admin);
        if ("teacher".equals(role)) return getString(R.string.role_teacher);
        return getString(R.string.role_student);
    }

    private void handleApiFailure(ApiException exception) {
        if (exception.isUnauthorized()) {
            session.clear();
            localDb.clear();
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
        localDb.clear(); // the offline copy belongs to the person who just left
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
