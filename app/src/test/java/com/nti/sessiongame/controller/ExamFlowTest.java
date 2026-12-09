package com.nti.sessiongame.controller;

import com.nti.sessiongame.content.Question;
import com.nti.sessiongame.content.QuestionBank;
import com.nti.sessiongame.model.Cell;
import com.nti.sessiongame.model.CellType;
import com.nti.sessiongame.model.Dice;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.GameState;
import com.nti.sessiongame.model.Player;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class ExamFlowTest {

    private Player p0;
    private Player p1;
    private GameController controller;
    private GameControllerTest.RecordingListener listener;

    @Before
    public void setUp() {
        p0 = new Player(0, "A", 0xFFFF0000);
        p1 = new Player(1, "B", 0xFF0000FF);
        QuestionBank bank = QuestionBank.fromJson(GameController.DEFAULT_QUESTIONS_JSON, new Random(1L));
        controller = new GameController(
                new GameState(Arrays.asList(p0, p1)),
                new Dice(new Random(42L)),
                bank,
                new Random(7L)
        );
        controller.setWorldQuestChance(0);
        listener = new GameControllerTest.RecordingListener();
        controller.setListener(listener);
    }

    @Test
    public void examCellStartsQuestionAndCorrectAnswerAddsPoint() {
        moveCurrentPlayerToExamCell();
        assertEquals(GamePhase.WAITING_ANSWER, controller.getState().getPhase());
        assertEquals(1, listener.examStartedCount);
        assertNotNull(controller.getActiveQuestion());

        ExamDiscipline discipline = listener.lastExamDiscipline;
        Question question = controller.getActiveQuestion();
        controller.submitAnswer(question.getCorrectIndex());

        assertEquals(Boolean.TRUE, listener.lastExamCorrect);
        assertEquals(1, p0.getExamPoints(discipline));
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
        assertEquals(1, controller.getState().getCurrentPlayerIndex());
    }

    @Test
    public void wrongAnswerDoesNotAddPoint() {
        moveCurrentPlayerToExamCell();
        ExamDiscipline discipline = listener.lastExamDiscipline;
        Question question = controller.getActiveQuestion();
        int wrong = (question.getCorrectIndex() + 1) % question.getAnswers().size();
        controller.submitAnswer(wrong);

        assertEquals(Boolean.FALSE, listener.lastExamCorrect);
        assertEquals(0, p0.getExamPoints(discipline));
    }

    @Test
    public void finalExamWinAfterAllExamsPassed() {
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            for (int i = 0; i < ExamDiscipline.POINTS_TO_PASS; i++) {
                p0.addExamPoint(discipline);
            }
        }
        assertTrue(p0.hasPassedAllExams());

        moveCurrentPlayerToExamCell();
        assertEquals(GamePhase.FINAL_EXAM, controller.getState().getPhase());
        assertTrue(controller.isActiveFinalExam());

        controller.submitAnswer(controller.getActiveQuestion().getCorrectIndex());
        assertEquals(Boolean.TRUE, listener.lastFinalCorrect);
        assertEquals(1, listener.wonCount);
        assertEquals(GamePhase.FINISHED, controller.getState().getPhase());
        assertEquals(Integer.valueOf(0), controller.getState().getWinnerPlayerId());
    }

    @Test
    public void finalExamFailMovesPlayerBack() {
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            for (int i = 0; i < ExamDiscipline.POINTS_TO_PASS; i++) {
                p0.addExamPoint(discipline);
            }
        }
        moveCurrentPlayerToExamCell();
        int before = p0.getPosition();
        Question question = controller.getActiveQuestion();
        int wrong = (question.getCorrectIndex() + 1) % question.getAnswers().size();
        controller.submitAnswer(wrong);

        assertEquals(Boolean.FALSE, listener.lastFinalCorrect);
        assertEquals(0, listener.wonCount);
        int expected = controller.getState().getBoard().moveBack(before, GameController.FINAL_FAIL_STEPS_BACK);
        assertEquals(expected, p0.getPosition());
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
    }

    private void moveCurrentPlayerToExamCell() {
        int examIndex = -1;
        for (Cell cell : controller.getState().getBoard().getCells()) {
            if (cell.getType() == CellType.EXAM) {
                examIndex = cell.getIndex();
                break;
            }
        }
        assertTrue(examIndex > 0);
        p0.setPosition(0);

        final int steps = examIndex;
        Dice fixed = new Dice(new Random(0L)) {
            @Override
            public int roll() {
                return steps;
            }
        };
        QuestionBank bank = QuestionBank.fromJson(GameController.DEFAULT_QUESTIONS_JSON, new Random(1L));
        controller = new GameController(
                new GameState(Arrays.asList(p0, p1)),
                fixed,
                bank,
                new Random(7L)
        );
        controller.setWorldQuestChance(0);
        listener = new GameControllerTest.RecordingListener();
        controller.setListener(listener);
        controller.rollAndMove();
    }
}
