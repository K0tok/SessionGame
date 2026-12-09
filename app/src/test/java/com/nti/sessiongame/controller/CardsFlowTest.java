package com.nti.sessiongame.controller;

import com.nti.sessiongame.content.QuestionBank;
import com.nti.sessiongame.model.AutomatCard;
import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.Dice;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.GameState;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.StolenNotesCard;

import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CardsFlowTest {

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
    public void stolenNotesMakesTargetSkip() {
        p0.addCard(new StolenNotesCard());
        controller.playStolenNotes(1);
        assertTrue(p1.isSkipNextRoll());
        assertFalse(p0.hasCard(CardType.STOLEN_NOTES));
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
    }

    @Test
    public void automatCancelsPendingSabotage() {
        p0.addCard(new StolenNotesCard());
        p1.addCard(new AutomatCard());
        controller.playStolenNotes(1);
        assertTrue(controller.hasPendingSabotage());
        assertEquals(GamePhase.CARD_PLAY, controller.getState().getPhase());

        controller.defendWithAutomat();
        assertFalse(controller.hasPendingSabotage());
        assertFalse(p1.isSkipNextRoll());
        assertFalse(p1.hasCard(CardType.AUTOMAT));
        assertEquals(GamePhase.WAITING_ROLL, controller.getState().getPhase());
    }
}
