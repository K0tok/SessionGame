package com.nti.sessiongame.ui;

import java.util.List;
import java.util.ArrayList;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.nti.sessiongame.R;

public class LobbyActivity extends AppCompatActivity {
    private LinearLayout layoutPlayerInputs;
    private RadioGroup radioGroupPlayers;
    private java.util.List<String> playerNamesList = new java.util.ArrayList<>();
    private java.util.List<Integer> playerColorsList = new java.util.ArrayList<>();
    private final int[] playerColors = {
            Color.parseColor("#f71622"),
            Color.parseColor("#ff8426"),
            Color.parseColor("#2196F3"),
            Color.parseColor("#25d8f7"),
            Color.parseColor("#aa21ff"),
            Color.parseColor("#edff26"),
            Color.parseColor("#99f725"),
            Color.parseColor("#f05bf5"),
    };
    private boolean[] usedColors = new boolean[playerColors.length];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_lobby);

        layoutPlayerInputs = findViewById(R.id.layoutPlayerInputs);
        radioGroupPlayers = findViewById(R.id.radioGroupPlayers);

        updatePlayerInputs(2);

        // слушатель
        radioGroupPlayers.setOnCheckedChangeListener((group, checkedId) -> {
            int playerCount = 2;
            if (checkedId == R.id.rb3Players) playerCount = 3;
            else if (checkedId == R.id.rb4Players) playerCount = 4;
            for (int i = 0; i < usedColors.length; i++) usedColors[i] = false;
            updatePlayerInputs(playerCount);
        });

        // сбор данных по кнопке начать
        findViewById(R.id.btnStartGame).setOnClickListener(v -> {
            if (playerNamesList.isEmpty() || playerColorsList.size() < playerNamesList.size()) {
                android.widget.Toast.makeText(this, "Выберите цвет для каждого игрока!", android.widget.Toast.LENGTH_SHORT).show();
                return;
            }

            String[] namesArray = playerNamesList.toArray(new String[0]);
            int[] colorsArray = new int[playerColorsList.size()];
            for (int i = 0; i < playerColorsList.size(); i++) {
                colorsArray[i] = playerColorsList.get(i);
            }

            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra("EXTRA_PLAYER_NAMES", namesArray); //массив с именами
            intent.putExtra("EXTRA_PLAYER_COLORS", colorsArray); //массив с цветами
            startActivity(intent);
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
    }

    //метод создания интерфейса
    private void updatePlayerInputs(int count) {
        layoutPlayerInputs.removeAllViews();
        playerNamesList.clear();
        playerColorsList.clear();

        for (int i = 0; i < usedColors.length; i++) usedColors[i] = false;

        for (int i = 0; i < count; i++) {
            LinearLayout playerBlock = new LinearLayout(this);
            playerBlock.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams blockParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            blockParams.setMargins(0, 0, 0, 24);
            playerBlock.setLayoutParams(blockParams);

            android.graphics.drawable.GradientDrawable defaultBorder = new android.graphics.drawable.GradientDrawable();
            defaultBorder.setColor(Color.TRANSPARENT);
            defaultBorder.setStroke(0, Color.TRANSPARENT);
            defaultBorder.setCornerRadius(16f);
            playerBlock.setBackground(defaultBorder);
            playerBlock.setPadding(16, 16, 16, 16);
            final int playerIndex = i;

            TextInputLayout textInputLayout = new TextInputLayout(this);
            textInputLayout.setHint("Имя игрока " + (i + 1));
            textInputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);

            TextInputEditText editText = new TextInputEditText(textInputLayout.getContext());
            editText.setInputType(InputType.TYPE_CLASS_TEXT);
            editText.setText("Игрок" + (i + 1));

            playerNamesList.add(editText.getText().toString());
            editText.addTextChangedListener(new android.text.TextWatcher() {
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    playerNamesList.set(playerIndex, s.toString());
                }
                public void afterTextChanged(android.text.Editable s) {}
            });

            textInputLayout.addView(editText);
            playerBlock.addView(textInputLayout);

            TextView colorLabel = new TextView(this);
            colorLabel.setText("Цвет фишки:");
            colorLabel.setTextSize(14);
            colorLabel.setTextColor(getResources().getColor(R.color.text_secondary, getTheme()));
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
            );
            labelParams.setMargins(0, 8, 0, 8);
            colorLabel.setLayoutParams(labelParams);
            playerBlock.addView(colorLabel);

            LinearLayout colorContainer = new LinearLayout(this);
            colorContainer.setOrientation(LinearLayout.HORIZONTAL);

            for (int c = 0; c < playerColors.length; c++) {
                MaterialButton colorBtn = new MaterialButton(this);
                colorBtn.setBackgroundTintList(android.content.res.ColorStateList.valueOf(playerColors[c]));
                colorBtn.setText("");
                colorBtn.setWidth(80);
                colorBtn.setHeight(70);
                colorBtn.setStrokeWidth(4);
                colorBtn.setStrokeColor(android.content.res.ColorStateList.valueOf(Color.parseColor("#555555")));
                colorBtn.setShapeAppearanceModel(
                        colorBtn.getShapeAppearanceModel().toBuilder()
                                .setAllCornerSizes(1000f)
                                .build()
                );

                if (usedColors[c]) {
                    colorBtn.setVisibility(android.view.View.GONE);
                }

                int finalC = c;
                colorBtn.setOnClickListener(v -> {
                    if (playerColorsList.size() > playerIndex) {
                        playerColorsList.set(playerIndex, playerColors[finalC]);
                    } else {
                        playerColorsList.add(playerColors[finalC]);
                    }

                    android.graphics.drawable.GradientDrawable border = new android.graphics.drawable.GradientDrawable();
                    border.setColor(Color.TRANSPARENT);
                    border.setStroke(8, playerColors[finalC]);
                    border.setCornerRadius(16f);
                    playerBlock.setBackground(border);
                    usedColors[finalC] = true;

                    for (int p = 0; p < count; p++) {
                        if (p == playerIndex) continue;
                        LinearLayout otherBlock = (LinearLayout) layoutPlayerInputs.getChildAt(p);
                        LinearLayout otherColorContainer = (LinearLayout) otherBlock.getChildAt(2);
                        MaterialButton otherColorBtn = (MaterialButton) otherColorContainer.getChildAt(finalC);
                        otherColorBtn.setVisibility(android.view.View.GONE);
                    }
                });

                LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(80, 80);
                btnParams.setMargins(0, 0, 16, 0);
                colorBtn.setLayoutParams(btnParams);
                colorContainer.addView(colorBtn);
            }
            playerBlock.addView(colorContainer);
            layoutPlayerInputs.addView(playerBlock);
        }
    }
}