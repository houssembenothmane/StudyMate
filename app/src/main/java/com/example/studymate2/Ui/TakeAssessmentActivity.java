package com.example.studymate2.Ui;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.studymate2.BuildConfig;
import com.example.studymate2.R;
import com.example.studymate2.Data.ApiClient;
import com.example.studymate2.Data.ApiException;
import com.example.studymate2.Data.ApiModels;
import com.example.studymate2.Data.SessionManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TakeAssessmentActivity extends AppCompatActivity {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Map<String, View> answerViews = new HashMap<>();
    private ApiClient api;
    private SessionManager session;
    private ApiModels.Assessment assessment;
    private ProgressBar progressBar;
    private Button submitButton;
    private TextView titleText;
    private TextView instructionsText;
    private LinearLayout questionsContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_take_assessment);

        String assessmentId = getIntent().getStringExtra(AssessmentListActivity.EXTRA_ASSESSMENT_ID);
        if (assessmentId == null || assessmentId.isEmpty()) {
            finish();
            return;
        }

        api = new ApiClient(BuildConfig.API_BASE_URL);
        session = new SessionManager(this);
        progressBar = findViewById(R.id.assessment_progress);
        submitButton = findViewById(R.id.button_submit_assessment);
        titleText = findViewById(R.id.take_assessment_title);
        instructionsText = findViewById(R.id.take_assessment_instructions);
        questionsContainer = findViewById(R.id.assessment_questions);
        Button backButton = findViewById(R.id.button_back);
        backButton.setOnClickListener(view -> finish());
        submitButton.setOnClickListener(view -> confirmSubmission());
        loadAssessment(assessmentId);
    }

    private void loadAssessment(String assessmentId) {
        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        setLoading(true);
        executor.execute(() -> {
            try {
                ApiModels.Assessment result = api.getAssessment(token, assessmentId);
                runOnUiThread(() -> {
                    setLoading(false);
                    assessment = result;
                    renderAssessment(result);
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

    private void renderAssessment(ApiModels.Assessment data) {
        titleText.setText(data.title);
        instructionsText.setText(data.instructions);
        answerViews.clear();
        questionsContainer.removeAllViews();

        for (int index = 0; index < data.questions.size(); index++) {
            ApiModels.AssessmentQuestion question = data.questions.get(index);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(18, 16, 18, 18);
            card.setBackgroundResource(R.drawable.bg_card);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            cardParams.bottomMargin = dp(12);
            questionsContainer.addView(card, cardParams);

            TextView prompt = new TextView(this);
            prompt.setText(getString(R.string.assessment_question_number, index + 1, question.prompt));
            prompt.setTextColor(getColor(R.color.ink));
            prompt.setTextSize(17);
            prompt.setTypeface(null, android.graphics.Typeface.BOLD);
            card.addView(prompt);

            TextView points = new TextView(this);
            points.setText(getString(R.string.assessment_question_points, question.points));
            points.setTextColor(getColor(R.color.muted));
            points.setTextSize(13);
            LinearLayout.LayoutParams pointsParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            pointsParams.topMargin = dp(5);
            card.addView(points, pointsParams);

            if ("multiple_choice".equals(question.type)) {
                RadioGroup group = new RadioGroup(this);
                group.setOrientation(RadioGroup.VERTICAL);
                LinearLayout.LayoutParams groupParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                groupParams.topMargin = dp(10);
                card.addView(group, groupParams);
                for (ApiModels.AssessmentOption option : question.options) {
                    RadioButton choice = new RadioButton(this);
                    choice.setId(View.generateViewId());
                    choice.setText(option.text);
                    choice.setTag(option.id);
                    choice.setTextColor(getColor(R.color.ink));
                    group.addView(choice);
                }
                answerViews.put(question.id, group);
            } else {
                EditText response = new EditText(this);
                response.setHint(R.string.assessment_answer_hint);
                response.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
                response.setInputType(
                        android.text.InputType.TYPE_CLASS_TEXT
                                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                );
                response.setMinLines("essay".equals(question.type) ? 5 : 2);
                response.setPadding(dp(12), dp(10), dp(12), dp(10));
                LinearLayout.LayoutParams responseParams = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );
                responseParams.topMargin = dp(10);
                card.addView(response, responseParams);
                answerViews.put(question.id, response);
            }
        }
    }

    private void confirmSubmission() {
        if (assessment == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.submit_assessment_title)
                .setMessage(R.string.submit_assessment_confirmation)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.submit_assessment_button, (dialog, which) -> submit())
                .show();
    }

    private void submit() {
        List<ApiModels.AssessmentAnswer> answers = new ArrayList<>();
        for (ApiModels.AssessmentQuestion question : assessment.questions) {
            View answerView = answerViews.get(question.id);
            if ("multiple_choice".equals(question.type)) {
                RadioGroup group = (RadioGroup) answerView;
                int selectedId = group.getCheckedRadioButtonId();
                if (selectedId == -1) {
                    showError(getString(R.string.error_answer_all_questions));
                    return;
                }
                RadioButton selected = group.findViewById(selectedId);
                answers.add(new ApiModels.AssessmentAnswer(
                        question.id,
                        String.valueOf(selected.getTag()),
                        null
                ));
            } else {
                EditText response = (EditText) answerView;
                String text = response.getText().toString().trim();
                if (text.isEmpty()) {
                    response.setError(getString(R.string.error_required));
                    return;
                }
                answers.add(new ApiModels.AssessmentAnswer(question.id, null, text));
            }
        }

        String token = session.getToken();
        if (token == null || token.isEmpty()) {
            goToLogin();
            return;
        }
        setLoading(true);
        executor.execute(() -> {
            try {
                ApiModels.AssessmentResult result = api.submitAssessment(
                        token,
                        assessment.id,
                        answers
                );
                runOnUiThread(() -> showResult(result));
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

    private void showResult(ApiModels.AssessmentResult result) {
        setLoading(false);
        String message = result.pendingReview
                ? getString(R.string.assessment_submitted_for_review)
                : getString(R.string.assessment_result, result.score, result.maxScore);
        new AlertDialog.Builder(this)
                .setTitle(R.string.assessment_submitted_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> finish())
                .setOnCancelListener(dialog -> finish())
                .show();
    }

    private void setLoading(boolean loading) {
        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        submitButton.setEnabled(!loading);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void showError(String message) {
        runOnUiThread(() -> {
            setLoading(false);
            new AlertDialog.Builder(this)
                    .setMessage(message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
        });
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