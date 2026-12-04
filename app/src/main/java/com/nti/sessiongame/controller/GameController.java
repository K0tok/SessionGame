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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public final class GameController {

    public static final int FINAL_FAIL_STEPS_BACK = 2;

    private final GameState state;
    private final Dice dice;
    private final QuestionBank questionBank;
    private final Random random;
    private GameEventListener listener;

    private Question activeQuestion;
    private ExamDiscipline activeDiscipline;
    private boolean activeIsFinal;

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
        return activeIsFinal;
    }

    /**
     * Бросок кубика и перемещение. Если игрок пропускает ход — кубик не бросается.
     *
     * @return значение кубика или 0, если ход пропущен
     */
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

        state.setPhase(GamePhase.MOVING);
        int value = dice.roll();
        notifyDiceRolled(playerIndex, value);

        int from = player.getPosition();
        int to = state.getBoard().move(from, value);
        player.setPosition(to);
        notifyMoved(playerIndex, from, to);

        Cell cell = state.getBoard().getCell(to);
        notifyCellEntered(playerIndex, cell.getType().name());

        if (cell.getType() == CellType.EXAM) {
            startExamOrFinal(player, playerIndex);
        } else {
            state.setPhase(GamePhase.RESOLVING_CELL);
        }
        return value;
    }

    /**
     * Вызвать после обработки клетки в UI, чтобы передать ход дальше.
     */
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

    public void submitAnswer(int answerIndex) {
        if (activeQuestion == null) {
            throw new IllegalStateException("No active question");
        }
        if (state.getPhase() != GamePhase.WAITING_ANSWER && state.getPhase() != GamePhase.FINAL_EXAM) {
            throw new IllegalStateException("Not waiting for an answer, phase=" + state.getPhase());
        }

        Player player = state.getCurrentPlayer();
        int playerIndex = state.getCurrentPlayerIndex();
        boolean correct = activeQuestion.isCorrect(answerIndex);

        if (activeIsFinal) {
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
            return;
        }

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

    private void startExamOrFinal(Player player, int playerIndex) {
        if (player.hasPassedAllExams()) {
            activeIsFinal = true;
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

        activeIsFinal = false;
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

    private void clearActiveQuestion() {
        activeQuestion = null;
        activeDiscipline = null;
        activeIsFinal = false;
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

    private void notifyGameWon(int winnerPlayerIndex) {
        if (listener != null) {
            listener.onGameWon(winnerPlayerIndex);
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
