package com.nti.sessiongame.controller;

import com.nti.sessiongame.content.Question;
import com.nti.sessiongame.content.QuestionBank;
import com.nti.sessiongame.model.Dice;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.GameState;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.WorldQuestType;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class WorldQuestTest {

    private Player p0;
    private Player p1;
    private GameController controller;

    @Before
    public void setUp() {
        p0 = new Player(0, "A", 0xFFFF0000);
        p1 = new Player(1, "B", 0xFF0000FF);
        controller = new GameController(
                new GameState(Arrays.asList(p0, p1)),
                new Dice(new Random(42L)),
                QuestionBank.fromJson(GameController.DEFAULT_QUESTIONS_JSON, new Random(1L)),
                new Random(7L)
        );
        controller.setWorldQuestChance(0);
        controller.setListener(new GameControllerTest.RecordingListener());
    }

    @Test
    public void labSaveMajorityRewardsEveryone() {
        controller.startWorldQuest(WorldQuestType.LAB_SAVE);
        assertEquals(GamePhase.WORLD_QUEST, controller.getState().getPhase());

        answerCurrentCorrect(null);
        answerCurrentCorrect(null);

        assertFalse(controller.isWorldQuestActive());
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
        assertTrue(totalPoints(p0) >= 1);
        assertTrue(totalPoints(p1) >= 1);
    }

    @Test
    public void whoFasterRewardsFastestCorrect() {
        controller.startWorldQuest(WorldQuestType.WHO_FASTER);
        answerCurrentCorrect(500L);
        answerCurrentWrong(100L);

        assertEquals(1, totalPoints(p0));
        assertEquals(0, totalPoints(p1));
    }

    @Test
    public void extraSessionRewardsOnlyCorrectPlayers() {
        controller.startWorldQuest(WorldQuestType.EXTRA_SESSION);
        answerCurrentCorrect(null);
        answerCurrentWrong(null);

        assertEquals(1, totalPoints(p0));
        assertEquals(0, totalPoints(p1));
    }

    private void answerCurrentCorrect(Long elapsedMs) {
        int playerIndex = controller.getWorldResponderIndex();
        Question question = controller.getCurrentWorldQuestion();
        controller.submitWorldAnswer(playerIndex, question.getCorrectIndex(), elapsedMs);
    }

    private void answerCurrentWrong(Long elapsedMs) {
        int playerIndex = controller.getWorldResponderIndex();
        controller.submitWorldAnswer(playerIndex, -1, elapsedMs);
    }

    private int totalPoints(Player player) {
        int sum = 0;
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            sum += player.getExamPoints(discipline);
        }
        return sum;
    }
}
