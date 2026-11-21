package com.nti.sessiongame.content;

import com.nti.sessiongame.model.ExamDiscipline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class Question {

    private final String id;
    private final ExamDiscipline discipline;
    private final String text;
    private final List<String> answers;
    private final int correctIndex;

    public Question(
            String id,
            ExamDiscipline discipline,
            String text,
            List<String> answers,
            int correctIndex
    ) {
        if (answers == null || answers.isEmpty()) {
            throw new IllegalArgumentException("Answers must not be empty");
        }
        if (correctIndex < 0 || correctIndex >= answers.size()) {
            throw new IllegalArgumentException("Invalid correctIndex");
        }
        this.id = id;
        this.discipline = discipline;
        this.text = text;
        this.answers = Collections.unmodifiableList(new ArrayList<>(answers));
        this.correctIndex = correctIndex;
    }

    public String getId() {
        return id;
    }

    public ExamDiscipline getDiscipline() {
        return discipline;
    }

    public String getText() {
        return text;
    }

    public List<String> getAnswers() {
        return answers;
    }

    public int getCorrectIndex() {
        return correctIndex;
    }

    public boolean isCorrect(int answerIndex) {
        return answerIndex == correctIndex;
    }
}
