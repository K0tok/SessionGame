package com.nti.sessiongame.controller;

import com.nti.sessiongame.content.QuestionBank;
import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.Dice;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GameEventType;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.GameState;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.WorldQuestType;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

public class GameControllerTest {

    static class RecordingListener implements GameEventListener {
        int lastTurn = -1;
        int lastDice = -1;
        int lastMovedTo = -1;
        String lastCellType;
        int skippedCount;
        int movedCount;
        int examStartedCount;
        int wonCount;
        int lapCount;
        ExamDiscipline lastExamDiscipline;
        ExamDiscipline lastLapDiscipline;
        Boolean lastExamCorrect;
        Boolean lastFinalCorrect;
        Boolean lastLapPointGranted;

        @Override
        public void onTurnChanged(int playerIndex) {
            lastTurn = playerIndex;
        }

        @Override
        public void onDiceRolled(int playerIndex, int value) {
            lastDice = value;
        }

        @Override
        public void onTurnSkipped(int playerIndex) {
            skippedCount++;
        }

        @Override
        public void onMoved(int playerIndex, int fromCell, int toCell) {
            movedCount++;
            lastMovedTo = toCell;
        }

        @Override
        public void onLapCompleted(
                int playerIndex,
                boolean pointGranted,
                ExamDiscipline discipline,
                int pointsAfter,
                CardType cardType
        ) {
            lapCount++;
            lastLapPointGranted = pointGranted;
            lastLapDiscipline = discipline;
        }

        @Override
        public void onCellEntered(int playerIndex, String cellType) {
            lastCellType = cellType;
        }

        @Override
        public void onExamStarted(
                int playerIndex,
                ExamDiscipline discipline,
                String questionId,
                String questionText,
                List<String> answers
        ) {
            examStartedCount++;
            lastExamDiscipline = discipline;
        }

        @Override
        public void onExamAnswered(
                int playerIndex,
                ExamDiscipline discipline,
                boolean correct,
                int pointsAfter
        ) {
            lastExamCorrect = correct;
        }

        @Override
        public void onFinalExamStarted(
                int playerIndex,
                String questionId,
                String questionText,
                List<String> answers
        ) {
        }

        @Override
        public void onFinalExamAnswered(int playerIndex, boolean correct) {
            lastFinalCorrect = correct;
        }

        @Override
        public void onCardReceived(int playerIndex, CardType cardType) {
        }

        @Override
        public void onEventTriggered(int playerIndex, GameEventType eventType) {
        }

        @Override
        public void onTimedQuestionStarted(
                int playerIndex,
                String questionId,
                String questionText,
                List<String> answers,
                int secondsLimit,
                boolean blitz
        ) {
        }

        @Override
        public void onSabotagePlayed(int sourcePlayerIndex, int targetPlayerIndex, CardType cardType) {
        }

        @Override
        public void onSabotageCancelled(int defenderPlayerIndex) {
        }

        @Override
        public void onExtraTicketStarted(
                int targetPlayerIndex,
                String questionId,
                String questionText,
                List<String> answers,
                int secondsLimit
        ) {
        }

        @Override
        public void onWorldQuestStarted(
                WorldQuestType type,
                int secondsLimit,
                String questionId,
                String questionText,
                List<String> answers
        ) {
        }

        @Override
        public void onWorldQuestPlayerTurn(
                WorldQuestType type,
                int playerIndex,
                String questionId,
                String questionText,
                List<String> answers,
                int secondsLimit
        ) {
        }

        @Override
        public void onWorldQuestFinished(WorldQuestType type, List<Integer> rewardedPlayerIndexes) {
        }

        @Override
        public void onGameWon(int winnerPlayerIndex) {
            wonCount++;
        }
    }

    private Player p0;
    private Player p1;
    private GameController controller;
    private RecordingListener listener;

    @Before
    public void setUp() {
        p0 = new Player(0, "A", 0xFFFF0000);
        p1 = new Player(1, "B", 0xFF0000FF);
        // Бросок 4 → клетка SABOTAGE (RESOLVING_CELL), без вопроса
        Dice dice = new Dice(new Random(0L)) {
            @Override
            public int roll() {
                return 4;
            }
        };
        controller = new GameController(
                new GameState(Arrays.asList(p0, p1)),
                dice,
                QuestionBank.fromJson(GameController.DEFAULT_QUESTIONS_JSON, new Random(1L)),
                new Random(7L)
        );
        controller.setWorldQuestChance(0);
        listener = new RecordingListener();
        controller.setListener(listener);
    }

    @Test
    public void rollAndMoveChangesPositionAndNotifies() {
        int value = controller.rollAndMove();
        assertEquals(4, value);
        assertEquals(4, p0.getPosition());
        assertEquals(4, listener.lastDice);
        assertEquals(1, listener.movedCount);
        assertEquals(GamePhase.RESOLVING_CELL, controller.getState().getPhase());
        assertEquals("SABOTAGE", listener.lastCellType);
    }

    @Test
    public void completeCellResolutionPassesTurn() {
        controller.rollAndMove();
        controller.completeCellResolution();
        assertEquals(1, controller.getState().getCurrentPlayerIndex());
        assertEquals(1, listener.lastTurn);
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
    }

    @Test
    public void skipNextRollDoesNotMovePlayer() {
        p0.setSkipNextRoll(true);
        int value = controller.rollAndMove();
        assertEquals(0, value);
        assertEquals(0, p0.getPosition());
        assertFalse(p0.isSkipNextRoll());
        assertEquals(1, listener.skippedCount);
        assertEquals(0, listener.movedCount);
        assertEquals(1, controller.getState().getCurrentPlayerIndex());
    }

    @Test
    public void completingLapGrantsExamPoint() {
        p0.setPosition(18);
        int beforeIt = p0.getExamPoints(ExamDiscipline.IT);
        int beforeEng = p0.getExamPoints(ExamDiscipline.ENGINEERING);
        int beforeNti = p0.getExamPoints(ExamDiscipline.NTI_LIFE);

        int value = controller.rollAndMove(); // dice всегда 4 → 18+4=22 → клетка 2
        assertEquals(4, value);
        assertEquals(2, p0.getPosition());
        assertEquals(1, listener.lapCount);
        assertTrue(Boolean.TRUE.equals(listener.lastLapPointGranted));
        assertNotNull(listener.lastLapDiscipline);

        int totalBefore = beforeIt + beforeEng + beforeNti;
        int totalAfter = p0.getExamPoints(ExamDiscipline.IT)
                + p0.getExamPoints(ExamDiscipline.ENGINEERING)
                + p0.getExamPoints(ExamDiscipline.NTI_LIFE);
        assertEquals(totalBefore + 1, totalAfter);
    }
}
