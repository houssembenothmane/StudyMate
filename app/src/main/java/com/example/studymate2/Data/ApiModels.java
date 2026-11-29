package com.example.studymate2.Data;

import java.util.ArrayList;
import java.util.List;

/** Small API response models used by the Java client. */
public final class ApiModels {
    private ApiModels() {}

    public static final class User {
        public final String id;
        public final String identifier;
        public final String firstName;
        public final String lastName;
        public final String role;
        public final String trackLevelId;

        public User(
                String id,
                String identifier,
                String firstName,
                String lastName,
                String role,
                String trackLevelId
        ) {
            this.id = id;
            this.identifier = identifier;
            this.firstName = firstName;
            this.lastName = lastName;
            this.role = role;
            this.trackLevelId = trackLevelId;
        }
    }

    public static final class LoginResult {
        public final String token;
        public final User user;

        public LoginResult(String token, User user) {
            this.token = token;
            this.user = user;
        }
    }

    public static final class Subject {
        public final String offeringId;
        public final String subjectCode;
        public final String subjectName;
        public final String trackName;
        public final String levelCode;
        public final int semester;

        public Subject(
                String offeringId,
                String subjectCode,
                String subjectName,
                String trackName,
                String levelCode,
                int semester
        ) {
            this.offeringId = offeringId;
            this.subjectCode = subjectCode;
            this.subjectName = subjectName;
            this.trackName = trackName;
            this.levelCode = levelCode;
            this.semester = semester;
        }
    }

    public static final class LessonSummary {
        public final String id;
        public final String title;
        public final String summary;
        public final int position;

        public LessonSummary(String id, String title, String summary, int position) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.position = position;
        }
    }

    public static final class Chapter {
        public final String id;
        public final String title;
        public final int position;
        public final List<LessonSummary> lessons;

        public Chapter(String id, String title, int position, List<LessonSummary> lessons) {
            this.id = id;
            this.title = title;
            this.position = position;
            this.lessons = lessons == null ? new ArrayList<>() : lessons;
        }
    }

    public static final class Material {
        public final String id;
        public final String fileName;
        public final String mediaType;
        public final String storageUrl;

        public Material(String id, String fileName, String mediaType, String storageUrl) {
            this.id = id;
            this.fileName = fileName;
            this.mediaType = mediaType;
            this.storageUrl = storageUrl;
        }
    }

    public static final class Lesson {
        public final String id;
        public final String title;
        public final String summary;
        public final String content;
        public final String chapterTitle;
        public final List<Material> materials;

        public Lesson(
                String id,
                String title,
                String summary,
                String content,
                String chapterTitle,
                List<Material> materials
        ) {
            this.id = id;
            this.title = title;
            this.summary = summary;
            this.content = content;
            this.chapterTitle = chapterTitle;
            this.materials = materials == null ? new ArrayList<>() : materials;
        }
    }

    public static final class TrackLevel {
        public final String id;
        public final String trackName;
        public final String levelCode;
        public final String academicYear;

        public TrackLevel(String id, String trackName, String levelCode, String academicYear) {
            this.id = id;
            this.trackName = trackName;
            this.levelCode = levelCode;
            this.academicYear = academicYear;
        }

        @Override
        public String toString() {
            return trackName + " · " + levelCode + " · " + academicYear;
        }
    }

    public static final class AssessmentSummary {
        public final String id;
        public final String title;
        public final String subjectName;
        public final String type;
        public final String dueAt;
        public final boolean completed;
        public final Double score;

        public AssessmentSummary(
                String id,
                String title,
                String subjectName,
                String type,
                String dueAt,
                boolean completed,
                Double score
        ) {
            this.id = id;
            this.title = title;
            this.subjectName = subjectName;
            this.type = type;
            this.dueAt = dueAt;
            this.completed = completed;
            this.score = score;
        }
    }

    public static final class AssessmentOption {
        public final String id;
        public final String text;

        public AssessmentOption(String id, String text) {
            this.id = id;
            this.text = text;
        }
    }

    public static final class AssessmentQuestion {
        public final String id;
        public final String type;
        public final String prompt;
        public final double points;
        public final List<AssessmentOption> options;

        public AssessmentQuestion(
                String id,
                String type,
                String prompt,
                double points,
                List<AssessmentOption> options
        ) {
            this.id = id;
            this.type = type;
            this.prompt = prompt;
            this.points = points;
            this.options = options == null ? new ArrayList<>() : options;
        }
    }

    public static final class Assessment {
        public final String id;
        public final String title;
        public final String instructions;
        public final String type;
        public final String dueAt;
        public final List<AssessmentQuestion> questions;

        public Assessment(
                String id,
                String title,
                String instructions,
                String type,
                String dueAt,
                List<AssessmentQuestion> questions
        ) {
            this.id = id;
            this.title = title;
            this.instructions = instructions;
            this.type = type;
            this.dueAt = dueAt;
            this.questions = questions == null ? new ArrayList<>() : questions;
        }
    }

    public static final class AssessmentAnswer {
        public final String questionId;
        public final String selectedOptionId;
        public final String answerText;

        public AssessmentAnswer(String questionId, String selectedOptionId, String answerText) {
            this.questionId = questionId;
            this.selectedOptionId = selectedOptionId;
            this.answerText = answerText;
        }
    }

    public static final class AssessmentResult {
        public final String attemptId;
        public final Double score;
        public final double maxScore;
        public final boolean pendingReview;

        public AssessmentResult(
                String attemptId,
                Double score,
                double maxScore,
                boolean pendingReview
        ) {
            this.attemptId = attemptId;
            this.score = score;
            this.maxScore = maxScore;
            this.pendingReview = pendingReview;
        }
    }
}
