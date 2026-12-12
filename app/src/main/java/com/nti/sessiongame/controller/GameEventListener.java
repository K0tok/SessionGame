package com.nti.sessiongame.controller;

import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GameEventType;
import com.nti.sessiongame.model.WorldQuestType;

import java.util.List;

/**
 * Контракт событий логики → UI.
 */
public interface GameEventListener {

    void onTurnChanged(int playerIndex);

    void onDiceRolled(int playerIndex, int value);

    void onTurnSkipped(int playerIndex);

    void onMoved(int playerIndex, int fromCell, int toCell);

    /**
     * Игрок завершил круг (прошёл через старт вперёд).
     * @param pointGranted true — выдан зачётный балл; false — вместо балла выдана карта
     * @param discipline дисциплина балла или null, если выдали карту
     * @param pointsAfter баллы по дисциплине после награды (0, если карта)
     * @param cardType тип выданной карты или null
     */
    void onLapCompleted(
            int playerIndex,
            boolean pointGranted,
            ExamDiscipline discipline,
            int pointsAfter,
            CardType cardType
    );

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

    void onCardReceived(int playerIndex, CardType cardType);

    void onEventTriggered(int playerIndex, GameEventType eventType);

    void onTimedQuestionStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit,
            boolean blitz
    );

    void onSabotagePlayed(int sourcePlayerIndex, int targetPlayerIndex, CardType cardType);

    void onSabotageCancelled(int defenderPlayerIndex);

    void onExtraTicketStarted(
            int targetPlayerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    );

    void onWorldQuestStarted(
            WorldQuestType type,
            int secondsLimit,
            String questionId,
            String questionText,
            List<String> answers
    );

    void onWorldQuestPlayerTurn(
            WorldQuestType type,
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    );

    void onWorldQuestFinished(WorldQuestType type, List<Integer> rewardedPlayerIndexes);

    void onGameWon(int winnerPlayerIndex);
}
