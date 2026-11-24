package com.nti.sessiongame.controller;

import com.nti.sessiongame.model.ExamDiscipline;

import java.util.List;

/**
 * Контракт событий логики → UI.
 */
public interface GameEventListener {

    void onTurnChanged(int playerIndex);

    void onDiceRolled(int playerIndex, int value);

    void onTurnSkipped(int playerIndex);

    void onMoved(int playerIndex, int fromCell, int toCell);

    void onCellEntered(int playerIndex, String cellType);

    void onExamStarted(
            int playerIndex,
            ExamDiscipline discipline,
            String questionId,
            String questionText,
            List<String> answers
    );

    void onExamAnswered(
            int playerIndex,
            ExamDiscipline discipline,
            boolean correct,
            int pointsAfter
    );

    void onFinalExamStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers
    );

    void onFinalExamAnswered(int playerIndex, boolean correct);

    void onGameWon(int winnerPlayerIndex);
}
