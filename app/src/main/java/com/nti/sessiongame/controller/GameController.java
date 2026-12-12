package com.nti.sessiongame.controller;

import com.nti.sessiongame.content.Question;
import com.nti.sessiongame.content.QuestionBank;
import com.nti.sessiongame.model.AutomatCard;
import com.nti.sessiongame.model.Board;
import com.nti.sessiongame.model.Card;
import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.Cell;
import com.nti.sessiongame.model.CellType;
import com.nti.sessiongame.model.Dice;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.ExtraTicketCard;
import com.nti.sessiongame.model.GameEventType;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.GameState;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.StolenNotesCard;
import com.nti.sessiongame.model.WorldQuestType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class GameController {

    public static final int FINAL_FAIL_STEPS_BACK = 2;
    public static final int EXTRA_TICKET_SECONDS = 15;
    public static final int BLITZ_SECONDS = 10;
    public static final int PRACTICE_SECONDS = 20;
    public static final int EXTRA_TICKET_FAIL_STEPS = 2;
    public static final double WORLD_QUEST_CHANCE = 0.12;
    public static final int LAB_SAVE_SECONDS = 30;
    public static final int WHO_FASTER_SECONDS = 20;
    public static final int EXTRA_SESSION_SECONDS = 20;

    private enum ActiveQuestionMode {
        NONE,
        EXAM,
        FINAL,
        PRACTICE,
        BLITZ,
        EXTRA_TICKET
    }

    private final GameState state;
    private final Dice dice;
    private final QuestionBank questionBank;
    private final Random random;
    private GameEventListener listener;

    private Question activeQuestion;
    private ExamDiscipline activeDiscipline;
    private ActiveQuestionMode questionMode = ActiveQuestionMode.NONE;
    private int extraTicketTargetIndex = -1;
    private int pendingSabotageSource = -1;
    private int pendingSabotageTarget = -1;
    private CardType pendingSabotageCard;

    private double worldQuestChance = WORLD_QUEST_CHANCE;
    private WorldQuestType activeWorldQuest;
    private Question worldSharedQuestion;
    private Question[] worldPlayerQuestions;
    private boolean[] worldAnswered;
    private Boolean[] worldCorrect;
    private Long[] worldTimesMs;
    private int worldResponderIndex = -1;
    private int worldSecondsLimit;

    public GameController(List<Player> players) {
        this(new GameState(players), new Dice(), QuestionBank.fromJson(DEFAULT_QUESTIONS_JSON), new Random());
    }

    public GameController(GameState state, Dice dice) {
        this(state, dice, QuestionBank.fromJson(DEFAULT_QUESTIONS_JSON), new Random());
    }

    public GameController(GameState state, Dice dice, QuestionBank questionBank) {
        this(state, dice, questionBank, new Random());
    }

    public GameController(GameState state, Dice dice, QuestionBank questionBank, Random random) {
        this.state = state;
        this.dice = dice;
        this.questionBank = questionBank;
        this.random = random;
        this.state.setPhase(GamePhase.WAITING_ROLL);
    }

    public static GameController create(String[] names, int[] colors) {
        if (names == null || colors == null || names.length != colors.length) {
            throw new IllegalArgumentException("Names and colors must match");
        }
        List<Player> players = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            players.add(new Player(i, names[i], colors[i]));
        }
        return new GameController(players);
    }

    public void setListener(GameEventListener listener) {
        this.listener = listener;
    }

    public GameState getState() {
        return state;
    }

    public Player getCurrentPlayer() {
        return state.getCurrentPlayer();
    }

    public Question getActiveQuestion() {
        return activeQuestion;
    }

    public boolean isActiveFinalExam() {
        return questionMode == ActiveQuestionMode.FINAL;
    }

    public boolean hasPendingSabotage() {
        return pendingSabotageCard != null;
    }

    public boolean isWorldQuestActive() {
        return activeWorldQuest != null;
    }

    public WorldQuestType getActiveWorldQuest() {
        return activeWorldQuest;
    }

    public Question getCurrentWorldQuestion() {
        if (activeWorldQuest == null) {
            return null;
        }
        if (activeWorldQuest == WorldQuestType.EXTRA_SESSION) {
            return worldPlayerQuestions[worldResponderIndex];
        }
        return worldSharedQuestion;
    }

    public int getWorldResponderIndex() {
        return worldResponderIndex;
    }

    public void setWorldQuestChance(double worldQuestChance) {
        this.worldQuestChance = worldQuestChance;
    }

    public int rollAndMove() {
        ensurePhase(GamePhase.WAITING_ROLL);

        Player player = state.getCurrentPlayer();
        int playerIndex = state.getCurrentPlayerIndex();

        if (player.isSkipNextRoll()) {
            player.setSkipNextRoll(false);
            notifyTurnSkipped(playerIndex);
            advanceTurn();
            return 0;
        }

        if (maybeStartWorldQuest()) {
            return 0;
        }

        state.setPhase(GamePhase.MOVING);
        int value = dice.roll();
        notifyDiceRolled(playerIndex, value);

        movePlayerForward(player, playerIndex, value);

        Cell cell = state.getBoard().getCell(player.getPosition());
        notifyCellEntered(playerIndex, cell.getType().name());
        resolveCell(player, playerIndex, cell.getType());
        return value;
    }

    /** Ход вперёд с наградой за полный круг (проход через старт). */
    private void movePlayerForward(Player player, int playerIndex, int steps) {
        if (steps <= 0) {
            return;
        }
        int from = player.getPosition();
        int to = state.getBoard().move(from, steps);
        player.setPosition(to);
        notifyMoved(playerIndex, from, to);
        if (from + steps >= Board.CELL_COUNT) {
            grantLapBonus(player, playerIndex);
        }
    }

    /**
     * Награда за круг: +1 балл к незакрытой дисциплине;
     * если все экзамены уже на 3/3 — карта «Автомат».
     */
    private void grantLapBonus(Player player, int playerIndex) {
        List<ExamDiscipline> incomplete = new ArrayList<>();
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            if (!player.hasPassedExam(discipline)) {
                incomplete.add(discipline);
            }
        }
        if (!incomplete.isEmpty()) {
            ExamDiscipline discipline = incomplete.get(random.nextInt(incomplete.size()));
            player.addExamPoint(discipline);
            notifyLapCompleted(
                    playerIndex,
                    true,
                    discipline,
                    player.getExamPoints(discipline),
                    null
            );
            return;
        }
        player.addCard(new AutomatCard());
        notifyLapCompleted(playerIndex, false, null, 0, CardType.AUTOMAT);
    }

    public void completeCellResolution() {
        ensurePhase(GamePhase.RESOLVING_CELL);
        advanceTurn();
    }

    public void skipCurrentPlayerTurn() {
        ensurePhase(GamePhase.WAITING_ROLL);
        Player player = state.getCurrentPlayer();
        player.setSkipNextRoll(false);
        notifyTurnSkipped(state.getCurrentPlayerIndex());
        advanceTurn();
    }

    public void playStolenNotes(int targetPlayerIndex) {
        playSabotageCard(CardType.STOLEN_NOTES, targetPlayerIndex);
    }

    public void playExtraTicket(int targetPlayerIndex) {
        playSabotageCard(CardType.EXTRA_TICKET, targetPlayerIndex);
    }

    public void defendWithAutomat() {
        if (pendingSabotageCard == null) {
            throw new IllegalStateException("No pending sabotage");
        }
        Player defender = state.getPlayers().get(pendingSabotageTarget);
        if (!defender.removeCardOfType(CardType.AUTOMAT)) {
            throw new IllegalStateException("Defender has no Automat card");
        }
        int defenderIndex = pendingSabotageTarget;
        clearPendingSabotage();
        state.setPhase(GamePhase.WAITING_ROLL);
        notifySabotageCancelled(defenderIndex);
    }

    public void acceptSabotage() {
        if (pendingSabotageCard == null) {
            throw new IllegalStateException("No pending sabotage");
        }
        applySabotageEffect(pendingSabotageSource, pendingSabotageTarget, pendingSabotageCard);
        clearPendingSabotage();
        if (state.getPhase() != GamePhase.WAITING_ANSWER) {
            state.setPhase(GamePhase.WAITING_ROLL);
        }
    }

    public void submitAnswer(int answerIndex) {
        if (activeQuestion == null || questionMode == ActiveQuestionMode.NONE) {
            throw new IllegalStateException("No active question");
        }

        boolean correct = answerIndex >= 0 && activeQuestion.isCorrect(answerIndex);

        switch (questionMode) {
            case FINAL:
                handleFinalAnswer(correct);
                break;
            case EXAM:
                handleExamAnswer(correct);
                break;
            case PRACTICE:
            case BLITZ:
                handleTimedCellAnswer(correct);
                break;
            case EXTRA_TICKET:
                handleExtraTicketAnswer(correct);
                break;
            default:
                throw new IllegalStateException("Unexpected question mode: " + questionMode);
        }
    }

    public void timeoutAnswer() {
        submitAnswer(-1);
    }

    private void resolveCell(Player player, int playerIndex, CellType type) {
        switch (type) {
            case EXAM:
                startExamOrFinal(player, playerIndex);
                break;
            case SABOTAGE:
                giveSabotageCard(player, playerIndex);
                state.setPhase(GamePhase.RESOLVING_CELL);
                break;
            case BREAK:
                player.addCard(new AutomatCard());
                notifyCardReceived(playerIndex, CardType.AUTOMAT);
                state.setPhase(GamePhase.RESOLVING_CELL);
                break;
            case EVENT:
                applyRandomEvent(player, playerIndex);
                state.setPhase(GamePhase.RESOLVING_CELL);
                break;
            case PRACTICE:
                startTimedQuestion(playerIndex, PRACTICE_SECONDS, false);
                break;
            case BLITZ:
                startTimedQuestion(playerIndex, BLITZ_SECONDS, true);
                break;
            case START:
            default:
                state.setPhase(GamePhase.RESOLVING_CELL);
                break;
        }
    }

    private void giveSabotageCard(Player player, int playerIndex) {
        Card card = random.nextBoolean() ? new StolenNotesCard() : new ExtraTicketCard();
        player.addCard(card);
        notifyCardReceived(playerIndex, card.getType());
    }

    private void applyRandomEvent(Player player, int playerIndex) {
        GameEventType[] events = GameEventType.values();
        GameEventType event = events[random.nextInt(events.length)];
        switch (event) {
            case MOVE_FORWARD_1: {
                movePlayerForward(player, playerIndex, 1);
                break;
            }
            case MOVE_BACK_1: {
                int from = player.getPosition();
                int to = state.getBoard().moveBack(from, 1);
                player.setPosition(to);
                notifyMoved(playerIndex, from, to);
                break;
            }
            case SKIP_NEXT_ROLL:
                player.setSkipNextRoll(true);
                break;
            case GAIN_AUTOMAT:
                player.addCard(new AutomatCard());
                notifyCardReceived(playerIndex, CardType.AUTOMAT);
                break;
            case NOTHING:
            default:
                break;
        }
        notifyEventTriggered(playerIndex, event);
    }

    private void startTimedQuestion(int playerIndex, int seconds, boolean blitz) {
        ExamDiscipline discipline = pickAnyDiscipline();
        activeQuestion = questionBank.pickForDiscipline(discipline);
        activeDiscipline = discipline;
        questionMode = blitz ? ActiveQuestionMode.BLITZ : ActiveQuestionMode.PRACTICE;
        state.setPhase(GamePhase.WAITING_ANSWER);
        notifyTimedQuestionStarted(
                playerIndex,
                activeQuestion.getId(),
                activeQuestion.getText(),
                activeQuestion.getAnswers(),
                seconds,
                blitz
        );
    }

    private ExamDiscipline pickAnyDiscipline() {
        ExamDiscipline[] values = ExamDiscipline.values();
        return values[random.nextInt(values.length)];
    }

    private void playSabotageCard(CardType cardType, int targetPlayerIndex) {
        ensurePhase(GamePhase.WAITING_ROLL);
        if (targetPlayerIndex < 0 || targetPlayerIndex >= state.getPlayers().size()) {
            throw new IndexOutOfBoundsException("Invalid target: " + targetPlayerIndex);
        }
        if (targetPlayerIndex == state.getCurrentPlayerIndex()) {
            throw new IllegalArgumentException("Cannot target yourself");
        }

        Player source = state.getCurrentPlayer();
        if (!source.removeCardOfType(cardType)) {
            throw new IllegalStateException("Player has no card: " + cardType);
        }

        int sourceIndex = state.getCurrentPlayerIndex();
        Player target = state.getPlayers().get(targetPlayerIndex);

        // Фазу и pending нужно выставить ДО notify, иначе UI не откроет защиту
        // и партия зависнет в CARD_PLAY без диалога.
        if (target.hasCard(CardType.AUTOMAT)) {
            pendingSabotageSource = sourceIndex;
            pendingSabotageTarget = targetPlayerIndex;
            pendingSabotageCard = cardType;
            state.setPhase(GamePhase.CARD_PLAY);
            notifySabotagePlayed(sourceIndex, targetPlayerIndex, cardType);
            return;
        }

        notifySabotagePlayed(sourceIndex, targetPlayerIndex, cardType);
        applySabotageEffect(sourceIndex, targetPlayerIndex, cardType);
    }

    private void applySabotageEffect(int sourceIndex, int targetIndex, CardType cardType) {
        Player target = state.getPlayers().get(targetIndex);
        if (cardType == CardType.STOLEN_NOTES) {
            target.setSkipNextRoll(true);
            state.setPhase(GamePhase.WAITING_ROLL);
            return;
        }
        if (cardType == CardType.EXTRA_TICKET) {
            ExamDiscipline discipline = pickAnyDiscipline();
            activeQuestion = questionBank.pickForDiscipline(discipline);
            questionMode = ActiveQuestionMode.EXTRA_TICKET;
            extraTicketTargetIndex = targetIndex;
            state.setPhase(GamePhase.WAITING_ANSWER);
            notifyExtraTicketStarted(
                    targetIndex,
                    activeQuestion.getId(),
                    activeQuestion.getText(),
                    activeQuestion.getAnswers(),
                    EXTRA_TICKET_SECONDS
            );
        }
    }

    private void startExamOrFinal(Player player, int playerIndex) {
        if (player.hasPassedAllExams()) {
            questionMode = ActiveQuestionMode.FINAL;
            activeDiscipline = null;
            activeQuestion = questionBank.pickFinalQuestion();
            state.setPhase(GamePhase.FINAL_EXAM);
            notifyFinalExamStarted(
                    playerIndex,
                    activeQuestion.getId(),
                    activeQuestion.getText(),
                    activeQuestion.getAnswers()
            );
            return;
        }

        questionMode = ActiveQuestionMode.EXAM;
        activeDiscipline = pickDiscipline(player);
        activeQuestion = questionBank.pickForDiscipline(activeDiscipline);
        state.setPhase(GamePhase.WAITING_ANSWER);
        notifyExamStarted(
                playerIndex,
                activeDiscipline,
                activeQuestion.getId(),
                activeQuestion.getText(),
                activeQuestion.getAnswers()
        );
    }

    private ExamDiscipline pickDiscipline(Player player) {
        List<ExamDiscipline> incomplete = new ArrayList<>();
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            if (!player.hasPassedExam(discipline)) {
                incomplete.add(discipline);
            }
        }
        if (incomplete.isEmpty()) {
            throw new IllegalStateException("All exams already passed");
        }
        return incomplete.get(random.nextInt(incomplete.size()));
    }

    private void handleFinalAnswer(boolean correct) {
        int playerIndex = state.getCurrentPlayerIndex();
        Player player = state.getCurrentPlayer();
        notifyFinalExamAnswered(playerIndex, correct);
        clearActiveQuestion();
        if (correct) {
            state.setWinnerPlayerId(player.getId());
            notifyGameWon(playerIndex);
        } else {
            int from = player.getPosition();
            int to = state.getBoard().moveBack(from, FINAL_FAIL_STEPS_BACK);
            player.setPosition(to);
            notifyMoved(playerIndex, from, to);
            advanceTurn();
        }
    }

    private void handleExamAnswer(boolean correct) {
        Player player = state.getCurrentPlayer();
        int playerIndex = state.getCurrentPlayerIndex();
        if (correct) {
            player.addExamPoint(activeDiscipline);
        }
        notifyExamAnswered(
                playerIndex,
                activeDiscipline,
                correct,
                player.getExamPoints(activeDiscipline)
        );
        clearActiveQuestion();
        advanceTurn();
    }

    private void handleTimedCellAnswer(boolean correct) {
        int playerIndex = state.getCurrentPlayerIndex();
        Player player = state.getCurrentPlayer();
        if (correct && activeDiscipline != null) {
            player.addExamPoint(activeDiscipline);
            notifyExamAnswered(
                    playerIndex,
                    activeDiscipline,
                    true,
                    player.getExamPoints(activeDiscipline)
            );
        } else if (activeDiscipline != null) {
            notifyExamAnswered(
                    playerIndex,
                    activeDiscipline,
                    false,
                    player.getExamPoints(activeDiscipline)
            );
        }
        clearActiveQuestion();
        advanceTurn();
    }

    private void handleExtraTicketAnswer(boolean correct) {
        Player target = state.getPlayers().get(extraTicketTargetIndex);
        if (!correct) {
            int from = target.getPosition();
            int to = state.getBoard().moveBack(from, EXTRA_TICKET_FAIL_STEPS);
            target.setPosition(to);
            notifyMoved(extraTicketTargetIndex, from, to);
        }
        clearActiveQuestion();
        extraTicketTargetIndex = -1;
        state.setPhase(GamePhase.WAITING_ROLL);
    }

    private void clearActiveQuestion() {
        activeQuestion = null;
        activeDiscipline = null;
        questionMode = ActiveQuestionMode.NONE;
    }

    private void clearPendingSabotage() {
        pendingSabotageSource = -1;
        pendingSabotageTarget = -1;
        pendingSabotageCard = null;
    }

    private void advanceTurn() {
        state.advanceToNextPlayer();
        state.setPhase(GamePhase.WAITING_ROLL);
        notifyTurnChanged(state.getCurrentPlayerIndex());
    }

    private void ensurePhase(GamePhase expected) {
        if (state.getPhase() != expected) {
            throw new IllegalStateException(
                    "Expected phase " + expected + " but was " + state.getPhase());
        }
    }

    private void notifyTurnChanged(int playerIndex) {
        if (listener != null) {
            listener.onTurnChanged(playerIndex);
        }
    }

    private void notifyDiceRolled(int playerIndex, int value) {
        if (listener != null) {
            listener.onDiceRolled(playerIndex, value);
        }
    }

    private void notifyTurnSkipped(int playerIndex) {
        if (listener != null) {
            listener.onTurnSkipped(playerIndex);
        }
    }

    private void notifyMoved(int playerIndex, int fromCell, int toCell) {
        if (listener != null) {
            listener.onMoved(playerIndex, fromCell, toCell);
        }
    }

    private void notifyLapCompleted(
            int playerIndex,
            boolean pointGranted,
            ExamDiscipline discipline,
            int pointsAfter,
            CardType cardType
    ) {
        if (listener != null) {
            listener.onLapCompleted(playerIndex, pointGranted, discipline, pointsAfter, cardType);
        }
    }

    private void notifyCellEntered(int playerIndex, String cellType) {
        if (listener != null) {
            listener.onCellEntered(playerIndex, cellType);
        }
    }

    private void notifyExamStarted(
            int playerIndex,
            ExamDiscipline discipline,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        if (listener != null) {
            listener.onExamStarted(playerIndex, discipline, questionId, questionText, answers);
        }
    }

    private void notifyExamAnswered(
            int playerIndex,
            ExamDiscipline discipline,
            boolean correct,
            int pointsAfter
    ) {
        if (listener != null) {
            listener.onExamAnswered(playerIndex, discipline, correct, pointsAfter);
        }
    }

    private void notifyFinalExamStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        if (listener != null) {
            listener.onFinalExamStarted(playerIndex, questionId, questionText, answers);
        }
    }

    private void notifyFinalExamAnswered(int playerIndex, boolean correct) {
        if (listener != null) {
            listener.onFinalExamAnswered(playerIndex, correct);
        }
    }

    private void notifyCardReceived(int playerIndex, CardType cardType) {
        if (listener != null) {
            listener.onCardReceived(playerIndex, cardType);
        }
    }

    private void notifyEventTriggered(int playerIndex, GameEventType eventType) {
        if (listener != null) {
            listener.onEventTriggered(playerIndex, eventType);
        }
    }

    private void notifyTimedQuestionStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit,
            boolean blitz
    ) {
        if (listener != null) {
            listener.onTimedQuestionStarted(
                    playerIndex, questionId, questionText, answers, secondsLimit, blitz);
        }
    }

    private void notifySabotagePlayed(int sourcePlayerIndex, int targetPlayerIndex, CardType cardType) {
        if (listener != null) {
            listener.onSabotagePlayed(sourcePlayerIndex, targetPlayerIndex, cardType);
        }
    }

    private void notifySabotageCancelled(int defenderPlayerIndex) {
        if (listener != null) {
            listener.onSabotageCancelled(defenderPlayerIndex);
        }
    }

    private void notifyExtraTicketStarted(
            int targetPlayerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    ) {
        if (listener != null) {
            listener.onExtraTicketStarted(
                    targetPlayerIndex, questionId, questionText, answers, secondsLimit);
        }
    }

    private void notifyGameWon(int winnerPlayerIndex) {
        if (listener != null) {
            listener.onGameWon(winnerPlayerIndex);
        }
    }

    public void startWorldQuest(WorldQuestType type) {
        clearWorldQuest();
        activeWorldQuest = type;
        int playerCount = state.getPlayers().size();
        worldAnswered = new boolean[playerCount];
        worldCorrect = new Boolean[playerCount];
        worldTimesMs = new Long[playerCount];
        worldResponderIndex = 0;
        state.setPhase(GamePhase.WORLD_QUEST);

        switch (type) {
            case LAB_SAVE:
                worldSecondsLimit = LAB_SAVE_SECONDS;
                worldSharedQuestion = questionBank.pickForDiscipline(pickAnyDiscipline());
                notifyWorldQuestStarted(
                        type,
                        worldSecondsLimit,
                        worldSharedQuestion.getId(),
                        worldSharedQuestion.getText(),
                        worldSharedQuestion.getAnswers()
                );
                notifyWorldQuestPlayerTurn(
                        type,
                        worldResponderIndex,
                        worldSharedQuestion.getId(),
                        worldSharedQuestion.getText(),
                        worldSharedQuestion.getAnswers(),
                        worldSecondsLimit
                );
                break;
            case WHO_FASTER:
                worldSecondsLimit = WHO_FASTER_SECONDS;
                worldSharedQuestion = questionBank.pickForDiscipline(pickAnyDiscipline());
                notifyWorldQuestStarted(
                        type,
                        worldSecondsLimit,
                        worldSharedQuestion.getId(),
                        worldSharedQuestion.getText(),
                        worldSharedQuestion.getAnswers()
                );
                notifyWorldQuestPlayerTurn(
                        type,
                        worldResponderIndex,
                        worldSharedQuestion.getId(),
                        worldSharedQuestion.getText(),
                        worldSharedQuestion.getAnswers(),
                        worldSecondsLimit
                );
                break;
            case EXTRA_SESSION:
                worldSecondsLimit = EXTRA_SESSION_SECONDS;
                worldPlayerQuestions = new Question[playerCount];
                for (int i = 0; i < playerCount; i++) {
                    worldPlayerQuestions[i] = questionBank.pickForDiscipline(pickAnyDiscipline());
                }
                Question first = worldPlayerQuestions[0];
                notifyWorldQuestStarted(
                        type,
                        worldSecondsLimit,
                        first.getId(),
                        first.getText(),
                        first.getAnswers()
                );
                notifyWorldQuestPlayerTurn(
                        type,
                        0,
                        first.getId(),
                        first.getText(),
                        first.getAnswers(),
                        worldSecondsLimit
                );
                break;
            default:
                throw new IllegalArgumentException("Unknown world quest: " + type);
        }
    }

    public void submitWorldAnswer(int playerIndex, int answerIndex) {
        submitWorldAnswer(playerIndex, answerIndex, null);
    }

    public void submitWorldAnswer(int playerIndex, int answerIndex, Long elapsedMs) {
        if (activeWorldQuest == null) {
            throw new IllegalStateException("No active world quest");
        }
        ensurePhase(GamePhase.WORLD_QUEST);
        if (playerIndex != worldResponderIndex) {
            throw new IllegalStateException("Not this player's world-quest turn");
        }
        if (worldAnswered[playerIndex]) {
            throw new IllegalStateException("Player already answered");
        }

        Question question = activeWorldQuest == WorldQuestType.EXTRA_SESSION
                ? worldPlayerQuestions[playerIndex]
                : worldSharedQuestion;
        boolean correct = answerIndex >= 0 && question.isCorrect(answerIndex);
        worldAnswered[playerIndex] = true;
        worldCorrect[playerIndex] = correct;
        worldTimesMs[playerIndex] = elapsedMs;

        if (allWorldAnswersCollected()) {
            finishWorldQuest();
            return;
        }

        worldResponderIndex = nextUnansweredPlayer(playerIndex);
        Question nextQuestion = activeWorldQuest == WorldQuestType.EXTRA_SESSION
                ? worldPlayerQuestions[worldResponderIndex]
                : worldSharedQuestion;
        notifyWorldQuestPlayerTurn(
                activeWorldQuest,
                worldResponderIndex,
                nextQuestion.getId(),
                nextQuestion.getText(),
                nextQuestion.getAnswers(),
                worldSecondsLimit
        );
    }

    public void timeoutWorldAnswer(int playerIndex) {
        submitWorldAnswer(playerIndex, -1, worldSecondsLimit * 1000L);
    }

    private boolean maybeStartWorldQuest() {
        if (worldQuestChance <= 0) {
            return false;
        }
        if (random.nextDouble() >= worldQuestChance) {
            return false;
        }
        WorldQuestType[] types = WorldQuestType.values();
        startWorldQuest(types[random.nextInt(types.length)]);
        return true;
    }

    private boolean allWorldAnswersCollected() {
        for (boolean answered : worldAnswered) {
            if (!answered) {
                return false;
            }
        }
        return true;
    }

    private int nextUnansweredPlayer(int fromExclusive) {
        int count = worldAnswered.length;
        for (int offset = 1; offset <= count; offset++) {
            int index = (fromExclusive + offset) % count;
            if (!worldAnswered[index]) {
                return index;
            }
        }
        throw new IllegalStateException("No unanswered players left");
    }

    private void finishWorldQuest() {
        WorldQuestType type = activeWorldQuest;
        List<Integer> rewarded = new ArrayList<>();

        switch (type) {
            case LAB_SAVE: {
                int correctCount = 0;
                for (Boolean value : worldCorrect) {
                    if (Boolean.TRUE.equals(value)) {
                        correctCount++;
                    }
                }
                if (correctCount * 2 >= worldCorrect.length) {
                    for (int i = 0; i < state.getPlayers().size(); i++) {
                        rewardWorldPlayer(i);
                        rewarded.add(i);
                    }
                }
                break;
            }
            case WHO_FASTER: {
                int winner = -1;
                long bestTime = Long.MAX_VALUE;
                for (int i = 0; i < worldCorrect.length; i++) {
                    if (!Boolean.TRUE.equals(worldCorrect[i])) {
                        continue;
                    }
                    long time = worldTimesMs[i] == null ? Long.MAX_VALUE : worldTimesMs[i];
                    if (time < bestTime) {
                        bestTime = time;
                        winner = i;
                    }
                }
                if (winner >= 0) {
                    rewardWorldPlayer(winner);
                    rewarded.add(winner);
                }
                break;
            }
            case EXTRA_SESSION: {
                for (int i = 0; i < worldCorrect.length; i++) {
                    if (Boolean.TRUE.equals(worldCorrect[i])) {
                        rewardWorldPlayer(i);
                        rewarded.add(i);
                    }
                }
                break;
            }
            default:
                break;
        }

        notifyWorldQuestFinished(type, Collections.unmodifiableList(rewarded));
        clearWorldQuest();
        state.setPhase(GamePhase.WAITING_ROLL);
    }

    private void rewardWorldPlayer(int playerIndex) {
        Player player = state.getPlayers().get(playerIndex);
        ExamDiscipline discipline = pickDisciplineOrAny(player);
        player.addExamPoint(discipline);
        notifyExamAnswered(
                playerIndex,
                discipline,
                true,
                player.getExamPoints(discipline)
        );
    }

    private ExamDiscipline pickDisciplineOrAny(Player player) {
        List<ExamDiscipline> incomplete = new ArrayList<>();
        for (ExamDiscipline discipline : ExamDiscipline.values()) {
            if (!player.hasPassedExam(discipline)) {
                incomplete.add(discipline);
            }
        }
        if (incomplete.isEmpty()) {
            return pickAnyDiscipline();
        }
        return incomplete.get(random.nextInt(incomplete.size()));
    }

    private void clearWorldQuest() {
        activeWorldQuest = null;
        worldSharedQuestion = null;
        worldPlayerQuestions = null;
        worldAnswered = null;
        worldCorrect = null;
        worldTimesMs = null;
        worldResponderIndex = -1;
        worldSecondsLimit = 0;
    }

    private void notifyWorldQuestStarted(
            WorldQuestType type,
            int secondsLimit,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        if (listener != null) {
            listener.onWorldQuestStarted(type, secondsLimit, questionId, questionText, answers);
        }
    }

    private void notifyWorldQuestPlayerTurn(
            WorldQuestType type,
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    ) {
        if (listener != null) {
            listener.onWorldQuestPlayerTurn(
                    type, playerIndex, questionId, questionText, answers, secondsLimit);
        }
    }

    private void notifyWorldQuestFinished(WorldQuestType type, List<Integer> rewardedPlayerIndexes) {
        if (listener != null) {
            listener.onWorldQuestFinished(type, rewardedPlayerIndexes);
        }
    }

    public static final String DEFAULT_QUESTIONS_JSON = "["
            + "{\"id\":\"it_001\",\"discipline\":\"IT\",\"question\":\"Что означает CPU?\","
            + "\"answers\":[\"Central Processing Unit\",\"Computer Personal Utility\",\"Control Program Unit\",\"Core Power Unit\"],\"correctIndex\":0},"
            + "{\"id\":\"it_002\",\"discipline\":\"IT\",\"question\":\"Оператор сравнения ссылок в Java?\","
            + "\"answers\":[\"equals()\",\"==\",\"compareTo()\",\"===\"],\"correctIndex\":1},"
            + "{\"id\":\"eng_001\",\"discipline\":\"ENGINEERING\",\"question\":\"Единица силы тока?\","
            + "\"answers\":[\"Вольт\",\"Ампер\",\"Ом\",\"Ватт\"],\"correctIndex\":1},"
            + "{\"id\":\"eng_002\",\"discipline\":\"ENGINEERING\",\"question\":\"Что измеряет омметр?\","
            + "\"answers\":[\"Напряжение\",\"Сопротивление\",\"Мощность\",\"Частоту\"],\"correctIndex\":1},"
            + "{\"id\":\"nti_001\",\"discipline\":\"NTI_LIFE\",\"question\":\"Что такое сессия для студента?\","
            + "\"answers\":[\"Каникулы\",\"Период экзаменов\",\"Практика\",\"Выбор группы\"],\"correctIndex\":1},"
            + "{\"id\":\"nti_002\",\"discipline\":\"NTI_LIFE\",\"question\":\"Зачётка в этой игре — это?\","
            + "\"answers\":[\"Карта саботажа\",\"Фишка игрока с баллами\",\"Кубик\",\"Клетка старта\"],\"correctIndex\":1},"
            + "{\"id\":\"final_001\",\"discipline\":\"IT\",\"question\":\"Зачем нужен GameController?\","
            + "\"answers\":[\"Только для анимаций\",\"Хранить цвета\",\"Применять правила игры\",\"Рисовать поле\"],\"correctIndex\":2}"
            + "]";
}
