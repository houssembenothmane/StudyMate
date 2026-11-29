package com.example.studymate2.Ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.studymate2.R;
import com.example.studymate2.Data.ApiModels;

import java.text.DateFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class AssessmentAdapter extends RecyclerView.Adapter<AssessmentAdapter.AssessmentViewHolder> {
    public interface OnAssessmentClickListener {
        void onAssessmentClick(ApiModels.AssessmentSummary assessment);
    }

    private final List<ApiModels.AssessmentSummary> items = new ArrayList<>();
    private final OnAssessmentClickListener listener;

    public AssessmentAdapter(OnAssessmentClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<ApiModels.AssessmentSummary> assessments) {
        items.clear();
        items.addAll(assessments);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AssessmentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_assessment, parent, false);
        return new AssessmentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AssessmentViewHolder holder, int position) {
        ApiModels.AssessmentSummary assessment = items.get(position);
        boolean overdue = isOverdue(assessment.dueAt);
        holder.title.setText(assessment.title);
        holder.subject.setText(assessment.subjectName);
        holder.type.setText("quiz".equals(assessment.type)
                ? R.string.assessment_quiz
                : R.string.assessment_assignment);

        if (assessment.completed) {
            if (assessment.score == null) {
                holder.status.setText(R.string.assessment_pending_review);
            } else {
                holder.status.setText(holder.itemView.getContext().getString(
                        R.string.assessment_score,
                        assessment.score
                ));
            }
        } else if (overdue) {
            holder.status.setText(R.string.assessment_overdue);
        } else {
            holder.status.setText(holder.itemView.getContext().getString(
                    R.string.assessment_due,
                    formatDate(assessment.dueAt)
            ));
        }

        boolean canOpen = !assessment.completed && !overdue;
        holder.itemView.setAlpha(canOpen ? 1f : 0.72f);
        holder.itemView.setClickable(canOpen);
        holder.itemView.setOnClickListener(
                canOpen ? view -> listener.onAssessmentClick(assessment) : null
        );
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private boolean isOverdue(String isoDate) {
        Date dueDate = parseDate(isoDate);
        return dueDate != null && dueDate.before(new Date());
    }

    private String formatDate(String isoDate) {
        Date date = parseDate(isoDate);
        if (date == null) return isoDate.replace('T', ' ').replace("Z", "");
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(date);
    }

    private Date parseDate(String isoDate) {
        SimpleDateFormat parser = new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
                Locale.US
        );
        parser.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            return parser.parse(isoDate);
        } catch (ParseException ignored) {
            return null;
        }
    }

    static class AssessmentViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView subject;
        final TextView type;
        final TextView status;

        AssessmentViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.assessment_title);
            subject = itemView.findViewById(R.id.assessment_subject);
            type = itemView.findViewById(R.id.assessment_type);
            status = itemView.findViewById(R.id.assessment_status);
        }
    }
}