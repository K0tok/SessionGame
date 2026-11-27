package com.nti.sessiongame.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

public class BoardView extends View {

    private Paint paint;
    private int cellsCount = 20;
    private float cellRadius = 40f;
    private float centerX, centerY;
    private float circleRadius;

    public BoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        paint = new Paint();
        paint.setAntiAlias(true);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        centerX = w / 2f;
        centerY = h / 2f;
        circleRadius = Math.min(w, h) / 2f - cellRadius - 50f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        for (int i = 0; i < cellsCount; i++) {
            double angle = Math.toRadians(i * (360.0 / cellsCount));
            float x = (float) (centerX + circleRadius * Math.cos(angle));
            float y = (float) (centerY + circleRadius * Math.sin(angle));

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(x, y, cellRadius, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(4f);
            paint.setColor(Color.parseColor("#1B4F72"));
            canvas.drawCircle(x, y, cellRadius, paint);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.BLACK);
            paint.setTextSize(30f);
            paint.setTextAlign(Paint.Align.CENTER);
            canvas.drawText(String.valueOf(i), x, y + 10f, paint);
        }
    }
}