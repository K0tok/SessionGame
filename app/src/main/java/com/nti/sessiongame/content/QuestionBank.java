package com.nti.sessiongame.content;

import com.nti.sessiongame.model.ExamDiscipline;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class QuestionBank {

    private final Map<ExamDiscipline, List<Question>> byDiscipline;
    private final List<Question> all;
    private final Random random;

    public QuestionBank(List<Question> questions) {
        this(questions, new Random());
    }

    public QuestionBank(List<Question> questions, Random random) {
        this.random = random;
        this.all = Collections.unmodifiableList(new ArrayList<>(questions));
        this.byDiscipline = new EnumMap<>(ExamDiscipline.class);
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            byDiscipline.put(discipline, new ArrayList<>());
        }
        for (Question question : questions) {
            byDiscipline.get(question.getDiscipline()).add(question);
        }
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            byDiscipline.put(
                    discipline,
                    Collections.unmodifiableList(byDiscipline.get(discipline))
            );
        }
    }

    public static QuestionBank fromJson(String json) {
        return new QuestionBank(QuestionJsonParser.parse(json));
    }

    public static QuestionBank fromJson(String json, Random random) {
        return new QuestionBank(QuestionJsonParser.parse(json), random);
    }

    public Question pickForDiscipline(ExamDiscipline discipline) {
        List<Question> list = byDiscipline.get(discipline);
        if (list == null || list.isEmpty()) {
            throw new IllegalStateException("No questions for " + discipline);
        }
        return list.get(random.nextInt(list.size()));
    }

    public Question pickFinalQuestion() {
        if (all.isEmpty()) {
            throw new IllegalStateException("Question bank is empty");
        }
        List<Question> finals = new ArrayList<>();
        for (Question question : all) {
            if (question.getId().startsWith("final_")) {
                finals.add(question);
            }
        }
        List<Question> pool = finals.isEmpty() ? all : finals;
        return pool.get(random.nextInt(pool.size()));
    }

    public List<Question> getAll() {
        return all;
    }
}
