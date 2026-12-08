package com.nti.sessiongame.ui;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.nti.sessiongame.MainActivity;
import com.nti.sessiongame.R;
import com.nti.sessiongame.controller.GameController;
import com.nti.sessiongame.controller.GameEventListener;
import com.nti.sessiongame.model.Card;
import com.nti.sessiongame.model.CardType;
import com.nti.sessiongame.model.ExamDiscipline;
import com.nti.sessiongame.model.GameEventType;
import com.nti.sessiongame.model.GamePhase;
import com.nti.sessiongame.model.Player;
import com.nti.sessiongame.model.WorldQuestType;

import java.util.List;

public class GameActivity extends AppCompatActivity implements GameEventListener {

    private GameController gameController;
    private ImageButton btnDice;
    private boolean isRolling = false;
    private final int[] diceImages = {
            R.drawable.dice_1, R.drawable.dice_2, R.drawable.dice_3,
            R.drawable.dice_4, R.drawable.dice_5, R.drawable.dice_6
    };
    private final Handler diceHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        Intent intent = getIntent();
        String[] playerNames = intent.getStringArrayExtra(LobbyActivity.EXTRA_PLAYER_NAMES);
        int[] playerColors = intent.getIntArrayExtra(LobbyActivity.EXTRA_PLAYER_COLORS);

        if (playerNames != null && playerColors != null) {
            gameController = GameController.create(playerNames, playerColors);
            gameController.setListener(this);

            updateTopPanel();

            // TODO: Передать игроков в BoardView
            // BoardView boardView = findViewById(R.id.boardView);
            // boardView.setPlayers(playerNames, playerColors);

        } else {
            Toast.makeText(this, "Нет данных об игроках", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ImageButton btnMenu = findViewById(R.id.btnMenu);
        btnMenu.setOnClickListener(v -> showInfoMenu());
        btnMenu.setOnLongClickListener(v -> {
            showPauseDialog();
            return true;
        });

        btnDice = findViewById(R.id.btnDice);
        btnDice.setImageResource(R.drawable.dice_1);
        btnDice.setOnClickListener(v -> {
            if (!isRolling) {
                int result = gameController.rollAndMove();

                if (result > 0) {
                    animateDice(result);
                }
            }
        });
    }

    private void updateTopPanel() {
        Player current = gameController.getCurrentPlayer();
        TextView tvTurn = findViewById(R.id.tvCurrentPlayer);
        tvTurn.setText("Ход: " + current.getName());
        //tvTurn.setTextColor(current.getColorArgb());
    }

    private void updateScores() {
        Player current = gameController.getCurrentPlayer();

        int itPoints = current.getExamPoints(ExamDiscipline.IT);
        int engPoints = current.getExamPoints(ExamDiscipline.ENGINEERING);
        int studentPoints = current.getExamPoints(ExamDiscipline.NTI_LIFE);

        TextView tvScores = findViewById(R.id.tvScores);

        tvScores.setText(String.format("Баллы: %d / %d / %d", itPoints, engPoints, studentPoints));
    }

    private void animateDice(final int finalResult) {
        isRolling = true;
        final int[] count = {0};

        Runnable diceRunnable = new Runnable() {
            @Override
            public void run() {
                if (count[0] < 15) {
                    int randomIndex = (int) (Math.random() * diceImages.length);
                    btnDice.setImageResource(diceImages[randomIndex]);
                    count[0]++;
                    diceHandler.postDelayed(this, 60);
                } else {
                    isRolling = false;
                    btnDice.setImageResource(diceImages[finalResult - 1]);
                }
            }
        };
        diceHandler.post(diceRunnable);
    }


    @Override
    public void onTurnChanged(int playerIndex) {
        updateTopPanel();
    }

    @Override
    public void onDiceRolled(int playerIndex, int value) {
    }

    @Override
    public void onTurnSkipped(int playerIndex) {
        Player player = gameController.getState().getPlayers().get(playerIndex);
        Toast.makeText(this, player.getName() + " пропускает ход!", Toast.LENGTH_SHORT).show();
        updateTopPanel();
    }

    @Override
    public void onMoved(int playerIndex, int fromCell, int toCell) {
        // TODO: Обновить фишку на поле
        // BoardView boardView = findViewById(R.id.boardView);
        // boardView.updatePlayerPosition(playerIndex, toCell);
        Toast.makeText(this, "Перемещение на клетку " + toCell, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCellEntered(int playerIndex, String cellType) {
        Toast.makeText(this, "Клетка: " + cellType, Toast.LENGTH_SHORT).show();
        if (gameController.getState().getPhase() == GamePhase.RESOLVING_CELL) {
            gameController.completeCellResolution();
        }
    }

    @Override
    public void onExamStarted(
            int playerIndex,
            ExamDiscipline discipline,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        Toast.makeText(this, "Экзамен: " + discipline.name(), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onExamAnswered(
            int playerIndex,
            ExamDiscipline discipline,
            boolean correct,
            int pointsAfter
    ) {
        updateScores();
        Toast.makeText(this, correct ? "Верно!" : "Неверно", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onFinalExamStarted(
            int playerIndex,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        Toast.makeText(this, "Финальная защита!", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onFinalExamAnswered(int playerIndex, boolean correct) {
        Toast.makeText(this, correct ? "Сессия сдана!" : "Финал не сдан", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onCardReceived(int playerIndex, CardType cardType) {
        Toast.makeText(this, "Получена карта: " + cardType.name(), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onEventTriggered(int playerIndex, GameEventType eventType) {
        Toast.makeText(this, "Событие: " + eventType.name(), Toast.LENGTH_SHORT).show();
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
        Toast.makeText(
                this,
                (blitz ? "Блиц" : "Практика") + " (" + secondsLimit + " сек)",
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    public void onSabotagePlayed(int sourcePlayerIndex, int targetPlayerIndex, CardType cardType) {
        Toast.makeText(this, "Саботаж: " + cardType.name(), Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onSabotageCancelled(int defenderPlayerIndex) {
        Toast.makeText(this, "Саботаж отменён автоматом", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onExtraTicketStarted(
            int targetPlayerIndex,
            String questionId,
            String questionText,
            List<String> answers,
            int secondsLimit
    ) {
        Toast.makeText(this, "Доп. билет (" + secondsLimit + " сек)", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onWorldQuestStarted(
            WorldQuestType type,
            int secondsLimit,
            String questionId,
            String questionText,
            List<String> answers
    ) {
        Toast.makeText(this, "Мировой квест: " + type.name(), Toast.LENGTH_SHORT).show();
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
        Toast.makeText(
                this,
                "Квест, ход: " + player.getName() + " (" + secondsLimit + " сек)",
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    public void onWorldQuestFinished(WorldQuestType type, List<Integer> rewardedPlayerIndexes) {
        updateScores();
        Toast.makeText(
                this,
                "Квест завершён, наград: " + rewardedPlayerIndexes.size(),
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    public void onGameWon(int winnerPlayerIndex) {
        Player winner = gameController.getState().getPlayers().get(winnerPlayerIndex);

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

    private void showInfoMenu() {
        BottomSheetDialog bottomSheetDialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.sheet_menu, null);
        bottomSheetDialog.setContentView(view);

        View parent = (View) view.getParent();
        BottomSheetBehavior<View> behavior = BottomSheetBehavior.from(parent);
        behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        behavior.setSkipCollapsed(true);
        behavior.setDraggable(false);

        Player current = gameController.getCurrentPlayer();

        TextView Current = view.findViewById(R.id.menuCurrentPlayer);
        Current.setText("Ход: " + current.getName());

        TextView tvProgress = view.findViewById(R.id.examProgress);
        int itPoints = current.getExamPoints(ExamDiscipline.IT);
        int engPoints = current.getExamPoints(ExamDiscipline.ENGINEERING);
        int studentPoints = current.getExamPoints(ExamDiscipline.NTI_LIFE);

        tvProgress.setText(String.format("ИТ: %d/3 | Инженерия: %d/3 | Студ.жизнь: %d/3",
                itPoints, engPoints, studentPoints));

        TextView tvCards = view.findViewById(R.id.playerCards);
        List<Card> hand = current.getHand();
        if (hand.isEmpty()) {
            tvCards.setText("Нет карт");
        } else {
            StringBuilder sb = new StringBuilder();
            for (Card card : hand) {
                sb.append("• ").append(card.getType().name()).append("\n");
            }
            tvCards.setText(sb.toString().trim());
        }

        view.findViewById(R.id.btnResume).setOnClickListener(v -> bottomSheetDialog.dismiss());

        bottomSheetDialog.show();
    }

    private void showPauseDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_pause, null);
        builder.setView(view);

        AlertDialog dialog = builder.create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        view.findViewById(R.id.btnResume).setOnClickListener(v -> dialog.dismiss());

        view.findViewById(R.id.btnShowRules).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, RulesActivity.class));
        });

        view.findViewById(R.id.btnExcludePlayer).setOnClickListener(v -> {
            dialog.dismiss();
            showExcludePlayerDialog();
        });

        view.findViewById(R.id.btnFinishGame).setOnClickListener(v -> {
            dialog.dismiss();
            finishGame();
        });

        dialog.show();
    }

    private void showExcludePlayerDialog() {
        Toast.makeText(this, "Исключение игрока", Toast.LENGTH_SHORT).show();
    }

    private void finishGame() {
        Toast.makeText(this, "Завершение игры", Toast.LENGTH_SHORT).show();
    }
}