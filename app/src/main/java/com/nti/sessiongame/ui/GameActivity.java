package com.nti.sessiongame.ui;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.nti.sessiongame.MainActivity;
import com.nti.sessiongame.R;
import com.nti.sessiongame.content.Question;
import com.nti.sessiongame.controller.GameController;
import com.nti.sessiongame.controller.GameEventListener;
import com.nti.sessiongame.model.Card;
import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.Cell;
import com.nti.sessiongame.model.CellType;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GameEventType;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.WorldQuestType;

import java.util.ArrayList;
import java.util.List;

public class GameActivity extends AppCompatActivity implements GameEventListener {

    private GameController gameController;
    private BoardView boardView;
    private ImageButton btnDice;
    private LinearLayout layoutHandCards;
    private TextView tvHandTitle;
    private TextView tvCurrentPlayer;
    private TextView tvScores;
    private TextView tvPhase;
    private TextView tvHint;
    private boolean isRolling = false;
    private boolean deferDialogs = false;
    private boolean lastAnswerTimedOut = false;
    private Runnable pendingDialog;
    private String lastDetailHint = "";
    private String lastResolveMessage = "";
    private String pendingLapBanner = "";
    private AlertDialog activeQuestionDialog;
    private CountDownTimer questionTimer;
    private final int[] diceImages = {
            R.drawable.dice_1, R.drawable.dice_2, R.drawable.dice_3,
            R.drawable.dice_4, R.drawable.dice_5, R.drawable.dice_6
    };
    private final Handler diceHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        tvCurrentPlayer = findViewById(R.id.tvCurrentPlayer);
        tvScores = findViewById(R.id.tvScores);
        tvPhase = findViewById(R.id.tvPhase);
        tvHint = findViewById(R.id.tvHint);
        boardView = findViewById(R.id.boardView);
        layoutHandCards = findViewById(R.id.layoutHandCards);
        tvHandTitle = findViewById(R.id.tvHandTitle);

        Intent intent = getIntent();
        String[] playerNames = intent.getStringArrayExtra(LobbyActivity.EXTRA_PLAYER_NAMES);
        int[] playerColors = intent.getIntArrayExtra(LobbyActivity.EXTRA_PLAYER_COLORS);

        if (playerNames != null && playerColors != null) {
            gameController = GameController.create(playerNames, playerColors);
            gameController.setListener(this);
            setupBoardTokens(playerNames, playerColors);
            lastDetailHint = "Нажмите кубик, чтобы сделать ход.";
            refreshHud();
        } else {
            Toast.makeText(this, "Нет данных об игроках", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnMenu = findViewById(R.id.btnMenu);
        btnMenu.setOnClickListener(v -> showGameMenu());

        btnDice = findViewById(R.id.btnDice);
        btnDice.setImageResource(R.drawable.dice_1);
        btnDice.setOnClickListener(v -> {
            if (isRolling) {
                return;
            }
            if (gameController.getState().getPhase() != GamePhase.WAITING_ROLL) {
                refreshHud();
                Toast.makeText(this, tvHint.getText(), Toast.LENGTH_SHORT).show();
                return;
            }
            setDetailHint("Бросаем кубик…");
            animateDiceThen(this::performRollAfterAnimation);
        });
    }

    private void performRollAfterAnimation() {
        deferDialogs = true;
        pendingDialog = null;
        try {
            int result = gameController.rollAndMove();
            if (result > 0) {
                btnDice.setImageResource(diceImages[result - 1]);
                // Пауза: сначала видно число, потом диалог клетки/вопроса
                diceHandler.postDelayed(this::releaseDeferredDialogs, 750);
                return;
            }
        } catch (IllegalStateException e) {
            Toast.makeText(this, "Ход сейчас недоступен", Toast.LENGTH_SHORT).show();
        }
        releaseDeferredDialogs();
    }

    private void releaseDeferredDialogs() {
        deferDialogs = false;
        isRolling = false;
        Runnable dialog = pendingDialog;
        pendingDialog = null;
        if (dialog != null) {
            dialog.run();
        }
        refreshHud();
    }

    private void runOrDeferDialog(Runnable showDialog) {
        if (deferDialogs) {
            pendingDialog = showDialog;
        } else {
            showDialog.run();
        }
    }

    private void refreshHud() {
        if (gameController == null) {
            return;
        }
        Player current = gameController.getCurrentPlayer();
        int currentIndex = gameController.getState().getCurrentPlayerIndex();
        tvCurrentPlayer.setText("Ход: " + current.getName());

        SpannableStringBuilder scores = new SpannableStringBuilder("Баллы (ИТ / Инж / НТИ)\n");
        List<Player> players = gameController.getState().getPlayers();
        for (int i = 0; i < players.size(); i++) {
            Player p = players.get(i);
            if (i > 0) {
                scores.append('\n');
            }
            String marker = i == currentIndex ? "▶ " : "● ";
            int markerStart = scores.length();
            scores.append(marker);
            scores.setSpan(
                    new ForegroundColorSpan(p.getColorArgb()),
                    markerStart,
                    scores.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            int nameStart = scores.length();
            scores.append(p.getName());
            scores.setSpan(
                    new ForegroundColorSpan(p.getColorArgb()),
                    nameStart,
                    scores.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            );
            scores.append(": ")
                    .append(String.valueOf(p.getExamPoints(ExamDiscipline.IT)))
                    .append(" / ")
                    .append(String.valueOf(p.getExamPoints(ExamDiscipline.ENGINEERING)))
                    .append(" / ")
                    .append(String.valueOf(p.getExamPoints(ExamDiscipline.NTI_LIFE)));
        }
        tvScores.setText(scores);

        GamePhase phase = gameController.getState().getPhase();
        tvPhase.setText(phaseTitle(phase));
        tvHint.setText(buildHint(phase));
        refreshHandCards();
    }

    private void refreshHandCards() {
        if (layoutHandCards == null || gameController == null) {
            return;
        }
        layoutHandCards.removeAllViews();
        int currentIndex = gameController.getState().getCurrentPlayerIndex();
        boolean canPlay = gameController.getState().getPhase() == GamePhase.WAITING_ROLL && !isRolling;
        List<Player> players = gameController.getState().getPlayers();

        tvHandTitle.setText(canPlay
                ? "Карты · нажмите свою, чтобы разыграть"
                : "Карты игроков");

        for (int p = 0; p < players.size(); p++) {
            Player player = players.get(p);
            boolean isCurrent = p == currentIndex;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(4), dp(4), dp(4), dp(4));
            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setCornerRadius(dp(8));
            rowBg.setColor(Color.WHITE);
            rowBg.setStroke(isCurrent ? dp(2) : dp(1), player.getColorArgb());
            row.setBackground(rowBg);

            TextView name = new TextView(this);
            name.setText((isCurrent ? "▶ " : "") + player.getName());
            name.setTextColor(player.getColorArgb());
            name.setTextSize(12f);
            name.setTypeface(name.getTypeface(), android.graphics.Typeface.BOLD);
            row.addView(name);

            LinearLayout cardsRow = new LinearLayout(this);
            cardsRow.setOrientation(LinearLayout.HORIZONTAL);
            List<Card> hand = player.getHand();
            if (hand.isEmpty()) {
                TextView empty = new TextView(this);
                empty.setText("нет карт");
                empty.setTextColor(Color.parseColor("#5D6D7E"));
                empty.setTextSize(11f);
                cardsRow.addView(empty);
            } else {
                for (Card card : hand) {
                    CardType type = card.getType();
                    Button cardBtn = new Button(this);
                    cardBtn.setAllCaps(false);
                    cardBtn.setTextSize(11f);
                    cardBtn.setMinHeight(0);
                    cardBtn.setMinimumHeight(dp(34));
                    cardBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.WRAP_CONTENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );
                    lp.setMargins(0, dp(2), dp(4), 0);
                    cardBtn.setLayoutParams(lp);

                    if (type == CardType.AUTOMAT) {
                        cardBtn.setText("🛡 Автомат");
                        cardBtn.setEnabled(false);
                    } else if (isCurrent && canPlay) {
                        cardBtn.setText(cardLabel(type));
                        cardBtn.setOnClickListener(v -> showCardTargetPicker(type));
                    } else {
                        cardBtn.setText(cardLabel(type));
                        cardBtn.setEnabled(false);
                    }
                    cardsRow.addView(cardBtn);
                }
            }
            row.addView(cardsRow);

            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            rowLp.topMargin = dp(4);
            layoutHandCards.addView(row, rowLp);
        }
    }

    private void setDetailHint(String detail) {
        lastDetailHint = detail == null ? "" : detail;
        refreshHud();
    }

    private String phaseTitle(GamePhase phase) {
        switch (phase) {
            case WAITING_ROLL:
                return "Бросок кубика";
            case MOVING:
                return "Перемещение";
            case RESOLVING_CELL:
                return "Клетка";
            case WAITING_ANSWER:
                return "Ответ на вопрос";
            case FINAL_EXAM:
                return "Финальная защита";
            case WORLD_QUEST:
                return "Мировой квест";
            case CARD_PLAY:
                return "Саботаж";
            case FINISHED:
                return "Игра окончена";
            default:
                return "Игра";
        }
    }

    private String buildHint(GamePhase phase) {
        Player current = gameController.getCurrentPlayer();
        String name = current.getName();
        if (lastDetailHint != null && !lastDetailHint.isEmpty()) {
            switch (phase) {
                case WAITING_ANSWER:
                case FINAL_EXAM:
                case WORLD_QUEST:
                case RESOLVING_CELL:
                case CARD_PLAY:
                case MOVING:
                    return lastDetailHint;
                default:
                    break;
            }
        }
        switch (phase) {
            case WAITING_ROLL:
                if (current.isSkipNextRoll()) {
                    return name + " пропускает этот бросок — нажмите кубик, ход перейдёт дальше.";
                }
                return "Сейчас ходит " + name + ". Нажмите кубик, чтобы бросить.";
            case MOVING:
                return name + " перемещается по полю…";
            case RESOLVING_CELL:
                return "Разберите клетку и нажмите «Продолжить».";
            case WAITING_ANSWER:
                return name + " отвечает на вопрос в диалоге.";
            case FINAL_EXAM:
                return name + " сдаёт финальную защиту — ответьте в диалоге.";
            case WORLD_QUEST:
                if (gameController.isWorldQuestActive()) {
                    int responder = gameController.getWorldResponderIndex();
                    if (responder >= 0) {
                        String who = gameController.getState().getPlayers().get(responder).getName();
                        return "Мировой квест. Передайте устройство игроку " + who + " и ответьте.";
                    }
                }
                return "Идёт мировой квест — отвечайте по очереди.";
            case CARD_PLAY:
                return "Саботаж: защититесь «Автоматом» или примите эффект.";
            case FINISHED:
                return "Партия завершена.";
            default:
                return "Следите за подсказкой и диалогами.";
        }
    }

    private void animateDiceThen(Runnable onFinished) {
        isRolling = true;
        refreshHandCards();
        final int frames = 18;
        final long frameDelayMs = 70L;
        final int[] count = {0};

        Runnable diceRunnable = new Runnable() {
            @Override
            public void run() {
                if (isFinishing()) {
                    isRolling = false;
                    return;
                }
                if (count[0] < frames) {
                    int randomIndex = (int) (Math.random() * diceImages.length);
                    btnDice.setImageResource(diceImages[randomIndex]);
                    count[0]++;
                    diceHandler.postDelayed(this, frameDelayMs);
                } else {
                    onFinished.run();
                }
            }
        };
        diceHandler.post(diceRunnable);
    }


    @Override
    public void onTurnChanged(int playerIndex) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint("Ход перешёл к " + player.getName() + ". Нажмите кубик.");
    }

    @Override
    public void onDiceRolled(int playerIndex, int value) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint(player.getName() + " выбросил " + value + ". Фишка движется…");
    }

    @Override
    public void onTurnSkipped(int playerIndex) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint(player.getName() + " пропускает ход.");
    }

    @Override
    public void onMoved(int playerIndex, int fromCell, int toCell) {
        if (boardView != null) {
            boardView.animatePlayerMove(playerIndex, fromCell, toCell);
        }
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint(player.getName() + " с клетки " + fromCell + " на " + toCell + ".");
    }

    @Override
    public void onLapCompleted(
            int playerIndex,
            boolean pointGranted,
            ExamDiscipline discipline,
            int pointsAfter,
            CardType cardType
    ) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        if (pointGranted && discipline != null) {
            pendingLapBanner = "Круг пройден! " + player.getName()
                    + " получает +1 к «" + disciplineLabel(discipline) + "» ("
                    + pointsAfter + "/3).";
        } else if (cardType != null) {
            pendingLapBanner = "Круг пройден! У " + player.getName()
                    + " все экзамены закрыты — выдана карта «" + cardLabel(cardType) + "».";
        } else {
            pendingLapBanner = "Круг пройден! " + player.getName() + " получает награду.";
        }
        setDetailHint(pendingLapBanner);
    }

    private void setupBoardTokens(String[] playerNames, int[] playerColors) {
        boardView.setPlayers(playerNames, playerColors);
        List<Cell> cells = gameController.getState().getBoard().getCells();
        CellType[] types = new CellType[cells.size()];
        for (int i = 0; i < cells.size(); i++) {
            types[i] = cells.get(i).getType();
        }
        boardView.setCellTypes(types);

        List<Player> players = gameController.getState().getPlayers();
        int[] positions = new int[players.size()];
        for (int i = 0; i < players.size(); i++) {
            positions[i] = players.get(i).getPosition();
        }
        boardView.syncPositions(positions);
    }

    @Override
    public void onCellEntered(int playerIndex, String cellType) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint(player.getName() + " попал на клетку «" + cellTypeLabel(cellType) + "».");
        // resolveCell вызывается после этого колбэка — фазу смотрим на следующем кадре
        btnDice.post(() -> {
            if (isFinishing() || gameController == null) {
                return;
            }
            GamePhase phase = gameController.getState().getPhase();
            if (phase == GamePhase.RESOLVING_CELL) {
                String task = withLapBanner(cellTaskDescription(cellType, player));
                setDetailHint(task);
                runOrDeferDialog(() -> showInfoThenComplete(task, "Продолжить"));
            } else if (pendingLapBanner != null && !pendingLapBanner.isEmpty()
                    && phase != GamePhase.WAITING_ANSWER
                    && phase != GamePhase.FINAL_EXAM) {
                String banner = consumeLapBanner();
                runOrDeferDialog(() -> showNeutralInfoDialog("Круг пройден!", banner, this::refreshHud));
            }
            refreshHud();
        });
    }

    @Override
    public void onExamStarted(
            int playerIndex,
            ExamDiscipline discipline,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint("Экзамен («" + disciplineLabel(discipline) + "»). Отвечает "
                + player.getName() + " — выберите вариант в диалоге.");
        runOrDeferDialog(() -> showQuestionDialog(
                "Экзамен · " + disciplineLabel(discipline),
                withLapBanner("Игрок: " + player.getName() + "\n\n" + questionText),
                answers,
                -1,
                answerIndex -> gameController.submitAnswer(answerIndex)
        ));
    }

    @Override
    public void onExamAnswered(
            int playerIndex,
            ExamDiscipline discipline,
            boolean correct,
            int pointsAfter
    ) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        boolean timedOut = lastAnswerTimedOut;
        lastAnswerTimedOut = false;

        String detail;
        if (timedOut) {
            detail = "Время вышло — ответ не засчитан.\n"
                    + player.getName() + " · «" + disciplineLabel(discipline) + "»\n"
                    + "Баллы: " + pointsAfter + "/3";
        } else if (correct) {
            detail = player.getName() + " ответил правильно!\n"
                    + "Дисциплина: «" + disciplineLabel(discipline) + "»\n"
                    + "Баллы: " + pointsAfter + "/3";
        } else {
            detail = player.getName() + " ответил неправильно.\n"
                    + "Дисциплина: «" + disciplineLabel(discipline) + "»\n"
                    + "Баллы без изменений: " + pointsAfter + "/3";
        }
        setDetailHint(detail.replace('\n', ' '));
        showAnswerResultDialog(correct && !timedOut, timedOut ? "Время вышло" : null, detail);
    }

    @Override
    public void onFinalExamStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        setDetailHint("Финальная защита! Отвечает " + player.getName() + ".");
        runOrDeferDialog(() -> showQuestionDialog(
                "Финальная защита",
                withLapBanner("Игрок: " + player.getName() + "\n\n" + questionText),
                answers,
                -1,
                answerIndex -> gameController.submitAnswer(answerIndex)
        ));
    }

    @Override
    public void onFinalExamAnswered(int playerIndex, boolean correct) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        boolean timedOut = lastAnswerTimedOut;
        lastAnswerTimedOut = false;
        if (correct) {
            setDetailHint(player.getName() + " сдал сессию!");
            // Победа покажется в onGameWon
            return;
        }
        String detail = timedOut
                ? "Время вышло. " + player.getName() + " не сдал финал (−2 клетки)."
                : player.getName() + " ответил неправильно на финале.\nШтраф: −2 клетки.";
        setDetailHint(detail.replace('\n', ' '));
        showAnswerResultDialog(false, timedOut ? "Время вышло" : "Финал не сдан", detail);
    }

    @Override
    public void onCardReceived(int playerIndex, CardType cardType) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        lastResolveMessage = player.getName() + " получил карту «" + cardLabel(cardType) + "».\n"
                + cardEffectDescription(cardType);
        setDetailHint(lastResolveMessage.replace('\n', ' '));
    }

    @Override
    public void onEventTriggered(int playerIndex, GameEventType eventType) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        lastResolveMessage = eventEffectDescription(player, eventType);
        setDetailHint(lastResolveMessage.replace('\n', ' '));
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
        Player player = gameController.getState().getPlayers().get(playerIndex);
        String kind = blitz ? "Блиц" : "Практика";
        setDetailHint(kind + ": отвечает " + player.getName()
                + " (лимит " + secondsLimit + " сек). Выберите ответ в диалоге.");
        runOrDeferDialog(() -> showQuestionDialog(
                kind + " · " + player.getName(),
                withLapBanner(questionText),
                answers,
                secondsLimit,
                answerIndex -> gameController.submitAnswer(answerIndex)
        ));
    }

    @Override
    public void onSabotagePlayed(int sourcePlayerIndex, int targetPlayerIndex, CardType cardType) {
        Player source = gameController.getState().getPlayers().get(sourcePlayerIndex);
        Player target = gameController.getState().getPlayers().get(targetPlayerIndex);
        setDetailHint(source.getName() + " играет «" + cardLabel(cardType) + "» против "
                + target.getName() + ".");
        if (gameController.hasPendingSabotage()
                || gameController.getState().getPhase() == GamePhase.CARD_PLAY) {
            showSabotageDefenseDialog(source, target, cardType);
        } else if (cardType == CardType.STOLEN_NOTES) {
            showNeutralInfoDialog(
                    "Украденный конспект",
                    target.getName() + " пропустит свой следующий бросок.\n"
                            + source.getName() + ", теперь бросайте кубик.",
                    this::refreshHud
            );
        }
    }

    @Override
    public void onSabotageCancelled(int defenderPlayerIndex) {
        Player defender = gameController.getState().getPlayers().get(defenderPlayerIndex);
        setDetailHint(defender.getName() + " отменил саботаж картой «Автомат».");
        showAnswerResultDialog(true, "Защита",
                defender.getName() + " использовал «Автомат» — саботаж отменён.");
    }

    @Override
    public void onExtraTicketStarted(
            int targetPlayerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    ) {
        Player target = gameController.getState().getPlayers().get(targetPlayerIndex);
        setDetailHint("Доп. билет: отвечает " + target.getName()
                + " (" + secondsLimit + " сек). При ошибке −2 клетки.");
        showQuestionDialog(
                "Доп. билет · " + target.getName(),
                questionText,
                answers,
                secondsLimit,
                answerIndex -> {
                    Question question = gameController.getActiveQuestion();
                    boolean correct = question != null && question.isCorrect(answerIndex);
                    gameController.submitAnswer(answerIndex);
                    String detail = correct
                            ? target.getName() + " справился с доп. билетом.\nШтрафа нет."
                            : target.getName() + " ошибся на доп. билете.\nШтраф: −2 клетки.";
                    setDetailHint(detail.replace('\n', ' '));
                    showAnswerResultDialog(correct, "Доп. билет", detail);
                }
        );
    }

    @Override
    public void onWorldQuestStarted(
            WorldQuestType type,
            int secondsLimit,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        setDetailHint(worldQuestRulesHint(type, secondsLimit));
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
        Player player = gameController.getState().getPlayers().get(playerIndex);
        boolean sharedQuestion = isSharedWorldQuestion(type);
        setDetailHint(sharedQuestion
                ? "Общий вопрос · ход " + player.getName()
                + ". Отвечает только он, экран не показывают другим (" + secondsLimit + " сек)."
                : "Квест «" + worldQuestLabel(type) + "»: ход " + player.getName()
                + " (" + secondsLimit + " сек).");

        String privacyIntro;
        if (sharedQuestion) {
            privacyIntro = "⚠ Одинаковый вопрос для всех!\n"
                    + "Передайте устройство только игроку " + player.getName() + ".\n"
                    + "Остальные — отвернитесь: не смотрите вопрос и выбранный ответ.\n\n";
        } else {
            privacyIntro = "У каждого свой вопрос.\n"
                    + "Передайте устройство игроку " + player.getName()
                    + " и не подсматривайте.\n\n";
        }

        long startMs = System.currentTimeMillis();
        runOrDeferDialog(() -> showQuestionDialog(
                worldQuestLabel(type) + " · " + player.getName(),
                privacyIntro + questionText,
                answers,
                secondsLimit,
                answerIndex -> {
                    Question questionBefore = gameController.getCurrentWorldQuestion();
                    boolean correct = questionBefore != null && questionBefore.isCorrect(answerIndex);
                    long elapsed = System.currentTimeMillis() - startMs;
                    deferDialogs = true;
                    pendingDialog = null;
                    gameController.submitWorldAnswer(playerIndex, answerIndex, elapsed);
                    Runnable next = pendingDialog;
                    deferDialogs = false;
                    pendingDialog = null;

                    if (sharedQuestion) {
                        // Не раскрываем верность — иначе следующий увидит правильный ответ
                        if (next != null) {
                            String detail = "Ответ " + player.getName() + " принят.\n"
                                    + "Не говорите другим, что выбрали.\n"
                                    + "Передайте устройство следующему игроку.";
                            setDetailHint("Ответ принят. Передайте устройство дальше.");
                            showNeutralInfoDialog("Ответ принят", detail, () ->
                                    runAfterDialogClick(next));
                        } else {
                            setDetailHint("Все ответили. Подводим итог квеста…");
                            refreshHud();
                        }
                    } else {
                        String detail = correct
                                ? player.getName() + " ответил верно (свой вопрос).\n"
                                + "Можно передать устройство дальше."
                                : player.getName() + " ответил неверно (свой вопрос).\n"
                                + "Можно передать устройство дальше.";
                        setDetailHint(detail.replace('\n', ' '));
                        showAnswerResultDialog(correct, "Ответ в квесте", detail, () ->
                                runAfterDialogClick(next));
                    }
                }
        ));
    }

    @Override
    public void onWorldQuestFinished(WorldQuestType type, List<Integer> rewardedPlayerIndexes) {
        StringBuilder names = new StringBuilder();
        for (Integer index : rewardedPlayerIndexes) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(gameController.getState().getPlayers().get(index).getName());
        }
        String reward = rewardedPlayerIndexes.isEmpty()
                ? "Никто не получил награду."
                : "Награда: " + names + ".";
        String summary = isSharedWorldQuestion(type)
                ? "Все отвечали на один и тот же вопрос.\n" + reward
                : reward;
        setDetailHint("Квест «" + worldQuestLabel(type) + "» завершён. " + reward);
        runOrDeferDialog(() -> new AlertDialog.Builder(this)
                .setTitle("Квест «" + worldQuestLabel(type) + "» завершён")
                .setMessage(summary)
                .setPositiveButton("Ок", (d, w) -> refreshHud())
                .show());
    }

    private boolean isSharedWorldQuestion(WorldQuestType type) {
        return type == WorldQuestType.LAB_SAVE || type == WorldQuestType.WHO_FASTER;
    }

    private String worldQuestRulesHint(WorldQuestType type, int secondsLimit) {
        switch (type) {
            case LAB_SAVE:
                return "Мировой квест «Спасение лаборатории»: у всех ОДИН общий вопрос. "
                        + "Отвечают по очереди, не показывая выбор другим. "
                        + "Если большинство верно — награда всем (" + secondsLimit + " сек).";
            case WHO_FASTER:
                return "Мировой квест «Кто быстрее?»: у всех ОДИН общий вопрос. "
                        + "Отвечают по очереди скрытно. Побеждает самый быстрый с верным ответом ("
                        + secondsLimit + " сек).";
            case EXTRA_SESSION:
                return "Мировой квест «Внеплановая сессия»: у каждого свой вопрос. "
                        + "Не подсматривайте чужие ответы (" + secondsLimit + " сек).";
            default:
                return "Стартовал мировой квест «" + worldQuestLabel(type) + "».";
        }
    }

    @Override
    public void onGameWon(int winnerPlayerIndex) {
        Player winner = gameController.getState().getPlayers().get(winnerPlayerIndex);
        setDetailHint("Победа: " + winner.getName() + " сдал сессию!");

        new AlertDialog.Builder(this)
                .setTitle("Победа!")
                .setMessage("Игрок " + winner.getName() + " успешно сдал сессию!")
                .setCancelable(false)
                .setPositiveButton("В главное меню", (dialog, which) -> {
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                })
                .show();
    }

    private interface AnswerCallback {
        void onAnswer(int answerIndex);
    }

    private void showAnswerResultDialog(boolean correct, String customTitle, String detail) {
        showAnswerResultDialog(correct, customTitle, detail, this::refreshHud);
    }

    private void showAnswerResultDialog(
            boolean correct,
            String customTitle,
            String detail,
            Runnable onContinue
    ) {
        dismissActiveQuestionUi();

        String title = customTitle != null
                ? customTitle
                : (correct ? "Верно!" : "Неверно");

        int pad = dp(20);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, dp(8));
        root.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView badge = new TextView(this);
        badge.setText(correct ? "✓  ВЕРНО" : "✗  НЕВЕРНО");
        badge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f);
        badge.setTypeface(badge.getTypeface(), android.graphics.Typeface.BOLD);
        badge.setTextColor(correct ? Color.parseColor("#1B7A3E") : Color.parseColor("#B71C1C"));
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(0, 0, 0, dp(12));
        root.addView(badge);

        TextView body = new TextView(this);
        body.setText(detail);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        body.setTextColor(Color.parseColor("#333333"));
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(dp(2), 1f);
        root.addView(body);

        activeQuestionDialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(root)
                .setCancelable(false)
                .setPositiveButton("Далее", (dialog, which) -> {
                    if (onContinue != null) {
                        onContinue.run();
                    }
                })
                .show();
    }

    /**
     * Показ следующего диалога после клика «Далее»: без задержки клик пробивает
     * в первую кнопку ответа нового окна (второй игрок «отвечает» сам).
     */
    private void runAfterDialogClick(Runnable next) {
        diceHandler.postDelayed(() -> {
            if (isFinishing()) {
                return;
            }
            if (next != null) {
                next.run();
            }
            refreshHud();
        }, 280);
    }

    private void showNeutralInfoDialog(String title, String detail, Runnable onContinue) {
        dismissActiveQuestionUi();
        activeQuestionDialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(detail)
                .setCancelable(false)
                .setPositiveButton("Далее", (dialog, which) -> {
                    if (onContinue != null) {
                        onContinue.run();
                    }
                })
                .show();
    }

    private String withLapBanner(String message) {
        String banner = consumeLapBanner();
        if (banner.isEmpty()) {
            return message;
        }
        return "🎉 " + banner + "\n\n" + message;
    }

    private String consumeLapBanner() {
        if (pendingLapBanner == null || pendingLapBanner.isEmpty()) {
            return "";
        }
        String banner = pendingLapBanner;
        pendingLapBanner = "";
        return banner;
    }

    private void showInfoThenComplete(String message, String buttonText) {
        dismissActiveQuestionUi();
        activeQuestionDialog = new AlertDialog.Builder(this)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(buttonText, (dialog, which) -> {
                    if (gameController.getState().getPhase() == GamePhase.RESOLVING_CELL) {
                        gameController.completeCellResolution();
                        setDetailHint("Ход передан. Нажмите кубик.");
                    }
                })
                .show();
    }

    private void showQuestionDialog(
            String title,
            String message,
            List<String> answers,
            int secondsLimit,
            AnswerCallback callback
    ) {
        // setMessage + setItems в AlertDialog прячут текст задания — собираем свой layout
        dismissActiveQuestionUi();

        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, pad);

        TextView questionView = new TextView(this);
        questionView.setText(message);
        questionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        questionView.setPadding(0, 0, 0, dp(12));
        root.addView(questionView);

        final TextView timerView = new TextView(this);
        timerView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        timerView.setPadding(0, 0, 0, dp(12));
        if (secondsLimit > 0) {
            timerView.setText("Осталось: " + secondsLimit + " сек");
            root.addView(timerView);
        }

        LinearLayout answersBlock = new LinearLayout(this);
        answersBlock.setOrientation(LinearLayout.VERTICAL);
        List<Button> answerButtons = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++) {
            final int answerIndex = i;
            Button answerButton = new Button(this);
            answerButton.setAllCaps(false);
            answerButton.setText(answers.get(i));
            // Сразу после «Далее» клик не должен попасть в ответ
            answerButton.setEnabled(false);
            answerButton.setOnClickListener(v -> {
                dismissActiveQuestionUi();
                callback.onAnswer(answerIndex);
                refreshHud();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.topMargin = dp(4);
            answersBlock.addView(answerButton, lp);
            answerButtons.add(answerButton);
        }
        root.addView(answersBlock);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);

        activeQuestionDialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(scroll)
                .setCancelable(false)
                .create();
        activeQuestionDialog.show();

        diceHandler.postDelayed(() -> {
            if (isFinishing() || activeQuestionDialog == null || !activeQuestionDialog.isShowing()) {
                return;
            }
            for (Button button : answerButtons) {
                button.setEnabled(true);
            }
        }, 320);

        if (secondsLimit > 0) {
            questionTimer = new CountDownTimer(secondsLimit * 1000L, 250L) {
                @Override
                public void onTick(long millisUntilFinished) {
                    timerView.setText("Осталось: " + ((millisUntilFinished + 999) / 1000) + " сек");
                }

                @Override
                public void onFinish() {
                    dismissActiveQuestionUi();
                    lastAnswerTimedOut = true;
                    if (gameController.isWorldQuestActive()) {
                        int responder = gameController.getWorldResponderIndex();
                        String who = gameController.getState().getPlayers().get(responder).getName();
                        WorldQuestType questType = gameController.getActiveWorldQuest();
                        boolean shared = isSharedWorldQuestion(questType);
                        deferDialogs = true;
                        pendingDialog = null;
                        gameController.timeoutWorldAnswer(responder);
                        Runnable next = pendingDialog;
                        deferDialogs = false;
                        pendingDialog = null;
                        setDetailHint("Время вышло у " + who + ".");
                        String timeoutMsg = who + " не успел ответить.\n"
                                + (shared
                                ? "Не обсуждайте вопрос вслух. Передайте устройство дальше."
                                : "Можно передать устройство дальше.");
                        showNeutralInfoDialog("Время вышло", timeoutMsg, () ->
                                runAfterDialogClick(next));
                    } else {
                        gameController.timeoutAnswer();
                        // Результат покажет onExamAnswered / onFinalExamAnswered
                    }
                }
            };
            questionTimer.start();
        }
    }

    private int dp(int value) {
        float density = getResources().getDisplayMetrics().density;
        return Math.round(value * density);
    }

    private String cellTypeLabel(String cellType) {
        switch (cellType) {
            case "EXAM":
                return "Экзамен";
            case "SABOTAGE":
                return "Саботаж";
            case "BREAK":
                return "Перерыв";
            case "EVENT":
                return "Событие";
            case "PRACTICE":
                return "Практика";
            case "BLITZ":
                return "Блиц";
            case "START":
                return "Старт";
            default:
                return cellType;
        }
    }

    private String cellTaskDescription(String cellType, Player player) {
        if (lastResolveMessage != null && !lastResolveMessage.isEmpty()
                && ("EVENT".equals(cellType) || "SABOTAGE".equals(cellType) || "BREAK".equals(cellType))) {
            String message = lastResolveMessage;
            lastResolveMessage = "";
            return message;
        }
        switch (cellType) {
            case "SABOTAGE":
                return player.getName() + " на клетке «Саботаж».\nПолучена карта — разыграйте её в свой ход из блока карт в центре.";
            case "BREAK":
                return player.getName() + " на клетке «Перерыв».\nВыдан «Автомат» — защита от чужого саботажа.";
            case "EVENT":
                return player.getName() + " на клетке «Событие», но эффект не определён.";
            case "START":
                return player.getName() + " на старте. Передайте ход.";
            default:
                return "Клетка «" + cellTypeLabel(cellType) + "».";
        }
    }

    private String eventEffectDescription(Player player, GameEventType eventType) {
        switch (eventType) {
            case MOVE_FORWARD_1:
                return "Событие: удача!\n" + player.getName() + " дополнительно проходит +1 клетку.";
            case MOVE_BACK_1:
                return "Событие: неудача.\n" + player.getName() + " отходит на −1 клетку.";
            case SKIP_NEXT_ROLL:
                return "Событие: пропуск.\n" + player.getName()
                        + " пропустит следующий бросок кубика.";
            case GAIN_AUTOMAT:
                return "Событие: бонус.\n" + player.getName()
                        + " получает карту «Автомат» (защита от саботажа).";
            case NOTHING:
                return "Событие: пусто.\nВ этот раз с " + player.getName()
                        + " ничего не произошло — просто передайте ход.";
            default:
                return "Событие: " + eventLabel(eventType) + ".";
        }
    }

    private String cardEffectDescription(CardType cardType) {
        switch (cardType) {
            case STOLEN_NOTES:
                return "«Украденный конспект» — цель пропустит бросок.";
            case EXTRA_TICKET:
                return "«Доп. билет» — цель отвечает на вопрос, ошибка = −2 клетки.";
            case AUTOMAT:
                return "«Автомат» сработает, когда на вас сыграют саботаж.";
            default:
                return "";
        }
    }

    private void dismissActiveQuestionUi() {
        if (questionTimer != null) {
            questionTimer.cancel();
            questionTimer = null;
        }
        if (activeQuestionDialog != null) {
            if (activeQuestionDialog.isShowing()) {
                activeQuestionDialog.dismiss();
            }
            activeQuestionDialog = null;
        }
    }

    private String disciplineLabel(ExamDiscipline discipline) {
        switch (discipline) {
            case IT:
                return "ИТ";
            case ENGINEERING:
                return "Инженерия";
            case NTI_LIFE:
                return "Студ. жизнь НТИ";
            default:
                return discipline.name();
        }
    }

    private String cardLabel(CardType cardType) {
        switch (cardType) {
            case STOLEN_NOTES:
                return "Украденный конспект";
            case EXTRA_TICKET:
                return "Дополнительный билет";
            case AUTOMAT:
                return "Автомат";
            default:
                return cardType.name();
        }
    }

    private String eventLabel(GameEventType eventType) {
        switch (eventType) {
            case MOVE_FORWARD_1:
                return "Шаг вперёд";
            case MOVE_BACK_1:
                return "Шаг назад";
            case SKIP_NEXT_ROLL:
                return "Пропуск следующего броска";
            case GAIN_AUTOMAT:
                return "Получен автомат";
            case NOTHING:
                return "Ничего не произошло";
            default:
                return eventType.name();
        }
    }

    private String worldQuestLabel(WorldQuestType type) {
        switch (type) {
            case LAB_SAVE:
                return "Спасение лаборатории";
            case WHO_FASTER:
                return "Кто быстрее?";
            case EXTRA_SESSION:
                return "Внеплановая сессия";
            default:
                return type.name();
        }
    }

    @Override
    protected void onDestroy() {
        dismissActiveQuestionUi();
        diceHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void showGameMenu() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.sheet_menu, null);
        bottomSheetDialog.setContentView(view);

        View parent = (View) view.getParent();
        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(parent);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        behavior.setSkipCollapsed(true);
        behavior.setDraggable(false);

        view.findViewById(R.id.btnResume).setOnClickListener(v -> bottomSheetDialog.dismiss());
        view.findViewById(R.id.btnShowRules).setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            startActivity(new Intent(this, RulesActivity.class));
        });
        view.findViewById(R.id.btnFinishGame).setOnClickListener(v -> {
            bottomSheetDialog.dismiss();
            confirmExitToMenu();
        });

        bottomSheetDialog.show();
    }

    private void confirmExitToMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Выйти в меню?")
                .setMessage("Текущая партия будет потеряна.")
                .setPositiveButton("Выйти", (d, w) -> {
                    Intent intent = new Intent(this, MainActivity.class);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showCardTargetPicker(CardType cardType) {
        if (gameController.getState().getPhase() != GamePhase.WAITING_ROLL || isRolling) {
            Toast.makeText(this, "Сейчас нельзя разыгрывать карты", Toast.LENGTH_SHORT).show();
            return;
        }

        List<Player> players = gameController.getState().getPlayers();
        int currentIndex = gameController.getState().getCurrentPlayerIndex();
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < players.size(); i++) {
            if (i != currentIndex) {
                indexes.add(i);
            }
        }
        if (indexes.isEmpty()) {
            Toast.makeText(this, "Нет цели для карты", Toast.LENGTH_SHORT).show();
            return;
        }

        // setMessage + setItems прячут список целей — свой layout
        int pad = dp(16);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(pad, pad, pad, dp(8));

        TextView info = new TextView(this);
        info.setText(cardTargetPickerMessage(cardType));
        info.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        info.setTextColor(Color.parseColor("#333333"));
        info.setPadding(0, 0, 0, dp(12));
        root.addView(info);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Цель: «" + cardLabel(cardType) + "»")
                .setView(root)
                .setNegativeButton("Отмена", null)
                .create();

        for (int targetIndex : indexes) {
            Player target = players.get(targetIndex);
            Button targetBtn = new Button(this);
            targetBtn.setAllCaps(false);
            targetBtn.setText(target.getName() + "\n" + cardTargetEffectSummary(cardType, target));
            targetBtn.setOnClickListener(v -> {
                dialog.dismiss();
                try {
                    if (cardType == CardType.STOLEN_NOTES) {
                        gameController.playStolenNotes(targetIndex);
                    } else if (cardType == CardType.EXTRA_TICKET) {
                        gameController.playExtraTicket(targetIndex);
                    } else {
                        Toast.makeText(this, "Эту карту нельзя разыграть так", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    refreshHud();
                } catch (RuntimeException e) {
                    Toast.makeText(this, "Не удалось разыграть карту", Toast.LENGTH_SHORT).show();
                    refreshHud();
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            lp.topMargin = dp(4);
            root.addView(targetBtn, lp);
        }

        dialog.show();
    }

    private String cardTargetPickerMessage(CardType cardType) {
        switch (cardType) {
            case STOLEN_NOTES:
                return "Выберите, кто пропустит следующий бросок кубика.\n"
                        + "Если у цели есть «Автомат», она сможет отменить эффект.";
            case EXTRA_TICKET:
                return "Выберите, кто получит дополнительный вопрос (15 сек).\n"
                        + "При ошибке цель отойдёт на 2 клетки назад.\n"
                        + "Если у цели есть «Автомат», она сможет отменить эффект.";
            default:
                return "Выберите цель карты.";
        }
    }

    private String cardTargetEffectSummary(CardType cardType, Player target) {
        boolean hasAutomat = target.hasCard(CardType.AUTOMAT);
        String effect;
        switch (cardType) {
            case STOLEN_NOTES:
                effect = "пропустит бросок";
                break;
            case EXTRA_TICKET:
                effect = "ответит на вопрос (−2 клетки при ошибке)";
                break;
            default:
                effect = "эффект карты";
                break;
        }
        if (hasAutomat) {
            return effect + "; есть «Автомат» — может защититься";
        }
        return effect;
    }

    private void showSabotageDefenseDialog(Player source, Player target, CardType cardType) {
        dismissActiveQuestionUi();
        setDetailHint("Саботаж против " + target.getName()
                + ". Передайте устройство — можно сыграть «Автомат».");
        activeQuestionDialog = new AlertDialog.Builder(this)
                .setTitle("Саботаж!")
                .setMessage(source.getName() + " играет «" + cardLabel(cardType) + "» против "
                        + target.getName() + ".\n\n"
                        + "У " + target.getName() + " есть «Автомат». Передайте устройство цели.")
                .setCancelable(false)
                .setPositiveButton("Защититься Автоматом", (d, w) -> {
                    try {
                        gameController.defendWithAutomat();
                        refreshHud();
                    } catch (RuntimeException e) {
                        Toast.makeText(this, "Защита недоступна", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Принять саботаж", (d, w) -> {
                    try {
                        gameController.acceptSabotage();
                        refreshHud();
                    } catch (RuntimeException e) {
                        Toast.makeText(this, "Не удалось принять саботаж", Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

}