package app.cardinal.mobile;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class SetupActivity extends Activity {
    private LinearLayout layout;
    private EditText funpay, telegram, password;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xff101117);
        getWindow().setNavigationBarColor(0xff101117);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xff101117);
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(24), dp(24), dp(24));
        scroll.addView(layout);
        setContentView(scroll);
        TextView title = label("Первичная настройка", 28, 0xfff0eff7);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label("Подключите Cardinal к вашему аккаунту и вашему Telegram-боту. ZIP для новой установки не нужен.", 15, 0xffb7b6c8);
        label("1. FunPay", 18, 0xffb9a8ff);
        funpay = field("Ключ аккаунта FunPay (golden_key)", true);
        label("2. Telegram", 18, 0xffb9a8ff);
        label("Укажите токен вашего бота Cardinal. Если бота ещё нет, его создают в Telegram через @BotFather.", 14, 0xffb7b6c8);
        telegram = field("Токен Telegram-бота", true);
        label("3. Доступ к управлению", 18, 0xffb9a8ff);
        label("Этот пароль использует Telegram-бот Cardinal.", 14, 0xffb7b6c8);
        password = field("Пароль управления", true);
        Button save = new Button(this);
        save.setText("Сохранить и запустить");
        save.setAllCaps(false);
        layout.addView(save);
        save.setOnClickListener(v -> submit());
    }

    private void submit() {
        String key = funpay.getText().toString().trim();
        String token = telegram.getText().toString().trim();
        String pass = password.getText().toString();
        if (key.length() != 32) { funpay.setError("Проверьте ключ FunPay"); return; }
        if (token.isEmpty()) { telegram.setError("Введите токен бота"); return; }
        if (pass.length() < 8 || pass.equals(pass.toLowerCase(java.util.Locale.ROOT))
                || pass.equals(pass.toUpperCase(java.util.Locale.ROOT)) || !pass.matches(".*[0-9].*")) {
            password.setError("Не менее 8 символов, строчные и заглавные буквы, цифра"); return;
        }
        Intent service = new Intent(this, CardinalService.class);
        service.putExtra("funpay", key);
        service.putExtra("telegram", token);
        service.putExtra("password", pass);
        try {
            startForegroundService(service);
            finish();
        } catch (Exception e) { password.setError("Не удалось запустить службу"); }
    }

    private EditText field(String hint, boolean secret) {
        EditText view = new EditText(this);
        view.setSingleLine(true);
        view.setHint(hint);
        if (secret) view.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        view.setSaveEnabled(false);
        layout.addView(view);
        return view;
    }
    private TextView label(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text); view.setTextSize(size); view.setTextColor(color);
        view.setPadding(0, dp(10), 0, dp(6)); layout.addView(view);
        return view;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
