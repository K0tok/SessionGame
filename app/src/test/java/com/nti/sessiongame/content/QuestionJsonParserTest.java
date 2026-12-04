package com.nti.sessiongame.content;

import com.nti.sessiongame.model.ExamDiscipline;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class QuestionJsonParserTest {

    private static final String SAMPLE = "["
            + "{\"id\":\"it_001\",\"discipline\":\"IT\",\"question\":\"CPU?\","
            + "\"answers\":[\"Central Processing Unit\",\"Other\"],\"correctIndex\":0}"
            + "]";

    @Test
    public void parsesSampleQuestions() {
        List<Question> questions = QuestionJsonParser.parse(SAMPLE);
        assertEquals(1, questions.size());
        Question first = questions.get(0);
        assertEquals("it_001", first.getId());
        assertEquals(ExamDiscipline.IT, first.getDiscipline());
        assertTrue(first.isCorrect(0));
    }
}
