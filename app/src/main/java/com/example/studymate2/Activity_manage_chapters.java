package com.example.studymate2;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

import com.example.studymate2.Ui.LoginActivity;

import com.example.studymate2.R;
import com.example.studymate2.BuildConfig;
import com.example.studymate2.Data.TeacherApi;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;



import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Teacher screen for one subject: AI switch, chapters and lessons. */
public class Activity_manage_chapters extends AppCompatActivity {
    public static final String EXTRA_OFFERING_ID = "offering_id";
    public static final String EXTRA_SUBJECT_NAME = "subject_name";
    public static final String EXTRA_SUBJECT_CODE = "subject_code";

    private interface Task {
        void run() throws Exception;
    }

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ApiClient api;
    private TeacherApi teacherApi;
    private SessionManager session;
    private String offeringId;
    private ProgressBar progressBar;
    private LinearLayout container;
    private TextView emptyText;
    private SwitchCompat aiSwitch;
    private CompoundButton.OnCheckedChangeListener aiListener;
    private boolean resumedOnce;
    private boolean loadedOnce;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_manage_chapters);

        offeringId = getIntent().getStringExtra(EXTRA_OFFERING_ID);
        if (offeringId == null || offeringId.isEmpty()) {
            finish();
            return;
        }
        api = new ApiClient(BuildConfig.API_BASE_URL);
        teacherApi = new TeacherApi(api);
        session = new SessionManager(this);

        progressBar = findViewById(R.id.manage_progress);
        container = findViewById(R.id.manage_container);
        emptyText = findViewById(R.id.manage_empty);
        aiSwitch = findViewById(R.id.switch_ai);
        TextView title = findViewById(R.id.manage_title);
        TextView subtitle = findViewById(R.id.manage_subtitle);
        String name = getIntent().getStringExtra(EXTRA_SUBJECT_NAME);
        String code = getIntent().getStringExtra(EXTRA_SUBJECT_CODE);
        title.setText(name == null ? "" : name);
        subtitle.setText(code == null ? "" : code);

        findViewById(R.id.button_back).setOnClickListener(view -> finish());
        findViewById(R.id.button_add_chapter).setOnClickListener(view ->
                askTitle(R.string.dialog_new_chapter, "", this::createChapter));

        aiListener = (button, checked) -> saveAiSwitch(checked);
        loadAll();
    }

    // ----- loading -----

    private void loadAll() {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            List<ApiModels.Chapter> chapters = api.getChapters(token, offeringId);
            boolean ai = teacherApi.getAiEnabled(token, offeringId);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                loadedOnce = true;
                progressBar.setVisibility(View.GONE);
                setAiSwitchSilently(ai);
                render(chapters);
            });
        });
    }

    private void render(List<ApiModels.Chapter> chapters) {
        container.removeAllViews();
        emptyText.setVisibility(chapters.isEmpty() ? View.VISIBLE : View.GONE);
        for (ApiModels.Chapter chapter : chapters) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            container.addView(card, margins(0, 0, 0, 12));

            TextView title = new TextView(this);
            title.setText(chapter.title);
            title.setTextColor(getColor(R.color.ink));
            title.setTextSize(16);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(title);

            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            card.addView(actions, margins(0, 8, 0, 4));
            actions.addView(smallButton(R.string.button_rename, view ->
                    askTitle(R.string.dialog_rename_chapter, chapter.title,
                            newTitle -> renameChapter(chapter.id, newTitle))));
            actions.addView(smallButton(R.string.button_delete, view ->
                    confirm(R.string.dialog_delete_chapter, R.string.dialog_delete_chapter_msg,
                            () -> deleteChapter(chapter.id))));
            actions.addView(smallButton(R.string.button_add_lesson, view -> {
                Intent intent = new Intent(this, Activity_edit_lesson.class);
                intent.putExtra(Activity_edit_lesson.EXTRA_CHAPTER_ID, chapter.id);
                startActivity(intent);
            }));

            for (ApiModels.LessonSummary lesson : chapter.lessons) {
                TextView row = new TextView(this);
                row.setText(lesson.title);
                row.setTextColor(getColor(R.color.ink));
                row.setTextSize(15);
                row.setPadding(dp(12), dp(12), dp(12), dp(12));
                row.setBackgroundResource(R.drawable.bg_chapter_row);
                row.setClickable(true);
                row.setOnClickListener(view -> {
                    Intent intent = new Intent(this,Activity_edit_lesson.class);
                    intent.putExtra(Activity_edit_lesson.EXTRA_LESSON_ID, lesson.id);
                    startActivity(intent);
                });
                card.addView(row, margins(0, 6, 0, 0));
            }
        }
    }

    // ----- actions -----

    private void saveAiSwitch(boolean enabled) {
        String token = requireToken();
        if (token == null) return;
        executor.execute(() -> {
            try {
                teacherApi.setAiEnabled(token, offeringId, enabled);
                runOnUiThread(() -> Toast.makeText(this,
                        enabled ? R.string.ai_enabled_msg : R.string.ai_disabled_msg,
                        Toast.LENGTH_SHORT).show());
            } catch (Exception exception) {
                runOnUiThread(() -> {
                    setAiSwitchSilently(!enabled);
                    handleFailure(exception);
                });
            }
        });
    }

    private void createChapter(String title) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            teacherApi.createChapter(token, offeringId, title);
            runOnUiThread(this::loadAll);
        });
    }

    private void renameChapter(String chapterId, String title) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            teacherApi.renameChapter(token, chapterId, title);
            runOnUiThread(this::loadAll);
        });
    }

    private void deleteChapter(String chapterId) {
        String token = requireToken();
        if (token == null) return;
        background(() -> {
            teacherApi.deleteChapter(token, chapterId);
            runOnUiThread(this::loadAll);
        });
    }

    // ----- helpers -----

    private void askTitle(int dialogTitle, String initial, Consumer<String> onValue) {
        EditText input = new EditText(this);
        input.setHint(R.string.chapter_title_hint);
        input.setText(initial);
        input.setSelection(input.getText().length());
        input.setTextColor(getColor(R.color.ink));
        new AlertDialog.Builder(this)
                .setTitle(dialogTitle)
                .setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.button_save, (dialog, which) -> {
                    String value = input.getText().toString().trim();
                    if (value.isEmpty()) {
                        Toast.makeText(this, R.string.error_title_required, Toast.LENGTH_SHORT).show();
                    } else {
                        onValue.accept(value);
                    }
                })
                .show();
    }

    private void confirm(int title, int message, Runnable onYes) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.button_delete, (dialog, which) -> onYes.run())
                .show();
    }

    private Button smallButton(int text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(12);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(40));
        params.setMarginEnd(dp(6));
        button.setLayoutParams(params);
        return button;
    }

    private LinearLayout.LayoutParams margins(int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(dp(left), dp(top), dp(right), dp(bottom));
        return params;
    }

    private void setAiSwitchSilently(boolean value) {
        aiSwitch.setOnCheckedChangeListener(null);
        aiSwitch.setChecked(value);
        aiSwitch.setOnCheckedChangeListener(aiListener);
    }

    private void background(Task task) {
        progressBar.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            try {
                task.run();
            } catch (Exception exception) {
                runOnUiThread(() -> handleFailure(exception));
            }
        });
    }

    private void handleFailure(Exception exception) {
        if (isFinishing() || isDestroyed()) return;
        progressBar.setVisibility(View.GONE);
        if (exception instanceof ApiException) {
            ApiException apiException = (ApiException) exception;
            if (apiException.isUnauthorized()) {
                session.clear();
                goToLogin();
                return;
            }
            Toast.makeText(this, apiException.getMessage(), Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.error_server_connection, Toast.LENGTH_LONG).show();
        }
    }

    private String requireToken() {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return null;
        }
        return token;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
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
        if (resumedOnce && loadedOnce) loadAll(); // refresh after editing a lesson
        resumedOnce = true;
    }

    @Override
    protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
