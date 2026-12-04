package com.nti.sessiongame.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.view.animation.Animation;
import android.view.animation.Transformation;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.nti.sessiongame.R;

public class RulesActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rules);

        setupAccord(R.id.layoutHeaderGoal, R.id.contentGoal, R.id.iconGoal);
        setupAccord(R.id.layoutHeaderExams, R.id.contentExams, R.id.iconExams);
        setupAccord(R.id.layoutHeaderCells, R.id.contentCells, R.id.iconCells);
        setupAccord(R.id.layoutHeaderCards, R.id.contentCards, R.id.iconCards);
        setupAccord(R.id.layoutHeaderQuests, R.id.contentQuests, R.id.iconQuests);
        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    private void setupAccord(int headerLayoutId, int contentId, int iconId) {
        View headerLayout = findViewById(headerLayoutId);
        TextView content = findViewById(contentId);
        ImageView icon = findViewById(iconId);

        headerLayout.setOnClickListener(v -> {
            if (content.getVisibility() == View.VISIBLE) {
                collapse(content);
                icon.animate().rotation(0f).setDuration(200).start();
            } else {
                expand(content);
                icon.animate().rotation(180f).setDuration(200).start();
            }
        });
    }

    private void expand(final View v) {
        v.measure(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        final int targetHeight = v.getMeasuredHeight();

        v.getLayoutParams().height = 0;
        v.setVisibility(View.VISIBLE);

        Animation a = new Animation() {
            @Override
            protected void applyTransformation(float interpolatedTime, Transformation t) {
                v.getLayoutParams().height = interpolatedTime == 1
                        ? android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                        : (int) (targetHeight * interpolatedTime);
                v.requestLayout();
            }

            @Override
            public boolean willChangeBounds() {
                return true;
            }
        };

        a.setDuration((int) (targetHeight / v.getContext().getResources().getDisplayMetrics().density));
        v.startAnimation(a);
    }

    private void collapse(final View v) {
        final int initialHeight = v.getMeasuredHeight();

        Animation a = new Animation() {
            @Override
            protected void applyTransformation(float interpolatedTime, Transformation t) {
                if (interpolatedTime == 1) {
                    v.setVisibility(View.GONE);
                } else {
                    v.getLayoutParams().height = initialHeight - (int) (initialHeight * interpolatedTime);
                    v.requestLayout();
                }
            }

            @Override
            public boolean willChangeBounds() {
                return true;
            }
        };

        a.setDuration((int) (initialHeight / v.getContext().getResources().getDisplayMetrics().density));
        v.startAnimation(a);
    }
}