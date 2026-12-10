package com.nti.sessiongame.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.nti.sessiongame.model.CellType;

import java.util.Arrays;

/**
 * Поле «учебный маршрут»: замкнутый прямоугольный трек по периметру
 * (как семестр по кругу), клетки — карточки-билеты.
 */
public class BoardView extends View {

    private static final int CELL_COUNT = 20;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF tmpRect = new RectF();

    private float cellW;
    private float cellH;
    private float tokenRadius;
    private float trackLeft;
    private float trackTop;
    private float trackRight;
    private float trackBottom;
    private final float[] cellCenterX = new float[CELL_COUNT];
    private final float[] cellCenterY = new float[CELL_COUNT];

    private String[] playerNames = new String[0];
    private int[] playerColors = new int[0];
    private int[] playerPositions = new int[0];
    private float[] drawPositions = new float[0];
    private CellType[] cellTypes;

    private ValueAnimator moveAnimator;

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);
    }

    public void setPlayers(String[] names, int[] colors) {
        if (names == null || colors == null || names.length != colors.length) {
            throw new IllegalArgumentException("Names and colors must match");
        }
        this.playerNames = Arrays.copyOf(names, names.length);
        this.playerColors = Arrays.copyOf(colors, colors.length);
        this.playerPositions = new int[names.length];
        this.drawPositions = new float[names.length];
        Arrays.fill(playerPositions, 0);
        Arrays.fill(drawPositions, 0f);
        invalidate();
    }

    public void setCellTypes(CellType[] types) {
        if (types == null || types.length != CELL_COUNT) {
            this.cellTypes = null;
        } else {
            this.cellTypes = Arrays.copyOf(types, types.length);
        }
        invalidate();
    }

    public void setPlayerPosition(int playerIndex, int cellIndex) {
        if (playerIndex < 0 || playerIndex >= playerPositions.length) {
            return;
        }
        if (moveAnimator != null) {
            moveAnimator.cancel();
        }
        playerPositions[playerIndex] = normalize(cellIndex);
        drawPositions[playerIndex] = playerPositions[playerIndex];
        invalidate();
    }

    public void animatePlayerMove(int playerIndex, int fromCell, int toCell) {
        if (playerIndex < 0 || playerIndex >= playerPositions.length) {
            return;
        }
        if (moveAnimator != null) {
            moveAnimator.cancel();
        }

        int from = normalize(fromCell);
        int to = normalize(toCell);
        int forwardSteps = (to - from + CELL_COUNT) % CELL_COUNT;
        int backwardSteps = (from - to + CELL_COUNT) % CELL_COUNT;
        final boolean goForward = forwardSteps <= backwardSteps;
        final int steps = goForward ? forwardSteps : backwardSteps;
        if (steps == 0) {
            setPlayerPosition(playerIndex, to);
            return;
        }

        playerPositions[playerIndex] = to;
        drawPositions[playerIndex] = from;

        moveAnimator = ValueAnimator.ofFloat(0f, steps);
        moveAnimator.setDuration(Math.max(350L, steps * 160L));
        moveAnimator.setInterpolator(new DecelerateInterpolator());
        moveAnimator.addUpdateListener(animation -> {
            float progress = (Float) animation.getAnimatedValue();
            drawPositions[playerIndex] = goForward ? from + progress : from - progress;
            invalidate();
        });
        moveAnimator.start();
    }

    public void syncPositions(int[] positions) {
        if (positions == null || positions.length != playerPositions.length) {
            return;
        }
        if (moveAnimator != null) {
            moveAnimator.cancel();
        }
        for (int i = 0; i < positions.length; i++) {
            playerPositions[i] = normalize(positions[i]);
            drawPositions[i] = playerPositions[i];
        }
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        final int perSide = CELL_COUNT / 4; // 5 клеток на сторону — ровная раскладка

        float pad = Math.max(8f, Math.min(w, h) * 0.025f);
        // Сначала оцениваем трек, затем подгоняем размер карточки под шаг стороны
        float roughLeft = pad + 28f;
        float roughRight = w - pad - 28f;
        float roughTop = pad + 22f;
        float roughBottom = h - pad - 22f;
        float sideW = Math.max(1f, roughRight - roughLeft);
        float sideH = Math.max(1f, roughBottom - roughTop);
        float stepH = sideW / perSide;
        float stepV = sideH / perSide;
        float maxCell = Math.min(stepH, stepV) * 0.88f;

        cellW = Math.max(36f, Math.min(maxCell, Math.min(w, h) * 0.12f));
        cellH = cellW * 0.70f;
        tokenRadius = Math.max(10f, cellH * 0.32f);

        trackLeft = pad + cellW * 0.55f;
        trackRight = w - pad - cellW * 0.55f;
        trackTop = pad + cellH * 0.55f;
        trackBottom = h - pad - cellH * 0.55f;

        // По часовой: левая ↑, верх →, правая ↓, низ ←; углы не дублируются
        placeSideExclusive(0, perSide, trackLeft, trackBottom, trackLeft, trackTop);
        placeSideExclusive(perSide, perSide, trackLeft, trackTop, trackRight, trackTop);
        placeSideExclusive(perSide * 2, perSide, trackRight, trackTop, trackRight, trackBottom);
        placeSideExclusive(perSide * 3, perSide, trackRight, trackBottom, trackLeft, trackBottom);
    }

    /**
     * Равномерно ставит count клеток на отрезке от начала (включительно) до конца (исключая угол следующей стороны).
     */
    private void placeSideExclusive(int startIndex, int count, float x0, float y0, float x1, float y1) {
        for (int i = 0; i < count; i++) {
            float t = i / (float) count;
            int idx = startIndex + i;
            cellCenterX[idx] = x0 + (x1 - x0) * t;
            cellCenterY[idx] = y0 + (y1 - y0) * t;
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (getWidth() == 0 || getHeight() == 0) {
            return;
        }

        drawNotebookCenter(canvas);
        drawTrackGuide(canvas);

        for (int i = 0; i < CELL_COUNT; i++) {
            drawCellCard(canvas, i);
        }

        int[] stackCount = new int[CELL_COUNT];
        int[] stackIndex = new int[playerNames.length];
        for (int p = 0; p < playerNames.length; p++) {
            int cell = normalize(Math.round(drawPositions[p]));
            stackIndex[p] = stackCount[cell];
            stackCount[cell]++;
        }
        for (int p = 0; p < playerNames.length; p++) {
            drawToken(canvas, p, stackIndex[p], stackCount[normalize(Math.round(drawPositions[p]))]);
        }
    }

    private void drawNotebookCenter(Canvas canvas) {
        float inset = Math.max(cellW, cellH) * 0.85f;
        tmpRect.set(trackLeft + inset, trackTop + inset, trackRight - inset, trackBottom - inset);
        if (tmpRect.width() < 80f || tmpRect.height() < 80f) {
            return;
        }

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.parseColor("#FFFDF6"));
        canvas.drawRoundRect(tmpRect, 18f, 18f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(3f);
        paint.setColor(Color.parseColor("#C5B89A"));
        canvas.drawRoundRect(tmpRect, 18f, 18f, paint);

        // линии тетради
        paint.setStrokeWidth(1.5f);
        paint.setColor(Color.parseColor("#D7E6F5"));
        float lineY = tmpRect.top + 36f;
        while (lineY < tmpRect.bottom - 24f) {
            canvas.drawLine(tmpRect.left + 16f, lineY, tmpRect.right - 16f, lineY, paint);
            lineY += 22f;
        }
        // красная полевая линия
        paint.setColor(Color.parseColor("#E8A0A0"));
        canvas.drawLine(tmpRect.left + 40f, tmpRect.top + 12f, tmpRect.left + 40f, tmpRect.bottom - 12f, paint);

        // Центр закрыт панелью карт — лёгкий фон тетради без крупного текста
    }

    private void drawTrackGuide(Canvas canvas) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(6f);
        paint.setColor(Color.parseColor("#D6E2EC"));
        tmpRect.set(trackLeft, trackTop, trackRight, trackBottom);
        canvas.drawRoundRect(tmpRect, 12f, 12f, paint);
    }

    private void drawCellCard(Canvas canvas, int index) {
        float cx = cellCenterX[index];
        float cy = cellCenterY[index];
        float left = cx - cellW / 2f;
        float top = cy - cellH / 2f;
        tmpRect.set(left, top, left + cellW, top + cellH);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(cellFillColor(index));
        canvas.drawRoundRect(tmpRect, 10f, 10f, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(index == 0 ? 4.5f : 2.5f);
        paint.setColor(index == 0 ? Color.parseColor("#2E7D32") : Color.parseColor("#1B4F72"));
        canvas.drawRoundRect(tmpRect, 10f, 10f, paint);

        textPaint.setColor(Color.parseColor("#0E2F44"));
        textPaint.setTextSize(cellH * 0.34f);
        canvas.drawText(String.valueOf(index), cx, cy - cellH * 0.08f, textPaint);

        if (cellTypes != null) {
            textPaint.setTextSize(cellH * 0.22f);
            textPaint.setColor(Color.parseColor("#5D6D7E"));
            canvas.drawText(cellShortLabel(cellTypes[index]), cx, cy + cellH * 0.28f, textPaint);
        }
    }

    private void drawToken(Canvas canvas, int playerIndex, int indexInStack, int stackSize) {
        float[] xy = pathPoint(drawPositions[playerIndex]);
        float x = xy[0];
        float y = xy[1];

        float spread = tokenRadius * 1.2f;
        x += (indexInStack - (stackSize - 1) / 2f) * spread;
        y -= cellH * 0.42f + (indexInStack % 2) * (tokenRadius * 0.3f);

        int color = playerColors[playerIndex];

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(darken(color, 0.25f));
        canvas.drawCircle(x + 2f, y + 3f, tokenRadius, paint);

        paint.setColor(color);
        canvas.drawCircle(x, y, tokenRadius, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(x, y, tokenRadius, paint);

        textPaint.setColor(contrastText(color));
        textPaint.setTextSize(tokenRadius * 1.05f);
        canvas.drawText(
                tokenLabel(playerNames[playerIndex], playerIndex),
                x,
                y + textPaint.getTextSize() * 0.35f,
                textPaint
        );
    }

    private float[] pathPoint(float continuousIndex) {
        float t = continuousIndex;
        while (t < 0f) {
            t += CELL_COUNT;
        }
        int i0 = (int) Math.floor(t);
        float frac = t - i0;
        int a = normalize(i0);
        int b = normalize(i0 + 1);
        float x = cellCenterX[a] + (cellCenterX[b] - cellCenterX[a]) * frac;
        float y = cellCenterY[a] + (cellCenterY[b] - cellCenterY[a]) * frac;
        return new float[]{x, y};
    }

    private int cellFillColor(int index) {
        if (cellTypes == null) {
            return Color.WHITE;
        }
        switch (cellTypes[index]) {
            case START:
                return Color.parseColor("#E8F5E9");
            case EXAM:
                return Color.parseColor("#E3F2FD");
            case SABOTAGE:
                return Color.parseColor("#FFEBEE");
            case EVENT:
                return Color.parseColor("#FFF8E1");
            case BREAK:
                return Color.parseColor("#F3E5F5");
            case PRACTICE:
                return Color.parseColor("#E0F7FA");
            case BLITZ:
                return Color.parseColor("#FBE9E7");
            default:
                return Color.WHITE;
        }
    }

    private static String cellShortLabel(CellType type) {
        switch (type) {
            case START:
                return "старт";
            case EXAM:
                return "экз";
            case SABOTAGE:
                return "сабот";
            case EVENT:
                return "событ";
            case BREAK:
                return "перер";
            case PRACTICE:
                return "практ";
            case BLITZ:
                return "блиц";
            default:
                return "";
        }
    }

    private static String tokenLabel(String name, int index) {
        if (name == null || name.trim().isEmpty()) {
            return String.valueOf(index + 1);
        }
        return name.trim().substring(0, 1).toUpperCase();
    }

    private static int normalize(int index) {
        int mod = index % CELL_COUNT;
        return mod < 0 ? mod + CELL_COUNT : mod;
    }

    private static int darken(int color, float amount) {
        float ratio = 1f - amount;
        return Color.rgb(
                Math.round(Color.red(color) * ratio),
                Math.round(Color.green(color) * ratio),
                Math.round(Color.blue(color) * ratio)
        );
    }

    private static int contrastText(int color) {
        double luminance = (0.299 * Color.red(color)
                + 0.587 * Color.green(color)
                + 0.114 * Color.blue(color)) / 255.0;
        return luminance > 0.62 ? Color.BLACK : Color.WHITE;
    }
}
