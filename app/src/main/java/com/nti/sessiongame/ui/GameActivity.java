package com.nti.sessiongame.ui;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.nti.sessiongame.MainActivity;
import com.nti.sessiongame.R;

public class GameActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        Intent intent = getIntent();
        String[] playerNames = intent.getStringArrayExtra(LobbyActivity.EXTRA_PLAYER_NAMES);
        int[] playerColors = intent.getIntArrayExtra(LobbyActivity.EXTRA_PLAYER_COLORS);

        if (playerNames != null && playerColors != null) {
            StringBuilder message = new StringBuilder("В игре: ");
            for (int i = 0; i < playerNames.length; i++) {
                message.append(playerNames[i]).append(" ");
            }
            Toast.makeText(this, message.toString(), Toast.LENGTH_LONG).show();

            // TODO: Позже передадим эти данные в BoardView для отрисовки фишек
        } else {
            Toast.makeText(this, "Ошибка: нет данных об игроках", Toast.LENGTH_SHORT).show();
        }

        // --- 2. КНОПКА НАЗАД ---
        findViewById(R.id.btnBackToMenu).setOnClickListener(v -> {
            Intent backIntent = new Intent(this, MainActivity.class);
            backIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(backIntent);
            finish();
        });
    }
}