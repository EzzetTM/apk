package app.cardinal.mobile;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.EditText;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipFile;

public class MainActivity extends Activity {
    private static final int PICK_BACKUP = 41;
    private LinearLayout layout;
    private TextView status;
    private Button setup, start, stop, importButton;
    private boolean running;
    private String lastMessage;
    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            lastMessage = intent.getStringExtra("message");
            running = false;
            refresh();
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16, 17, 23));
        getWindow().setNavigationBarColor(Color.rgb(16, 17, 23));
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.rgb(16, 17, 23));
        layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(24), dp(28), dp(24), dp(28));
        scroll.addView(layout);
        setContentView(scroll);
        label("CARDINAL  /  ANDROID", 12, 0xffab97ff);
        TextView title = label("Cardinal Mobile", 30, 0xfff0eff7);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        label("Запуск существующего Cardinal на устройстве", 15, 0xffa5a4b8);
        status = label("Проверка состояния…", 16, 0xffd5c9ff);
        status.setPadding(dp(16), dp(18), dp(16), dp(18));
        status.setBackgroundColor(0xff242231);
        setup = button("Первичная настройка", () -> startActivity(new Intent(this, SetupActivity.class)));
        start = button("Запустить Cardinal", () -> {
            try {
                lastMessage = null;
                startForegroundService(new Intent(this, CardinalService.class));
                running = true; refresh();
            } catch (Exception e) { lastMessage = "Не удалось запустить службу."; refresh(); }
        });
        stop = button("Остановить", () -> {
            stopService(new Intent(this, CardinalService.class));
            running = false; lastMessage = null; refresh();
        });
        importButton = button("Импорт конфигурации ZIP", () -> {
            Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            picker.addCategory(Intent.CATEGORY_OPENABLE);
            picker.setType("application/zip");
            startActivityForResult(picker, PICK_BACKUP);
        });
        button("Открыть Telegram", this::openTelegram);
        button("Журнал запуска", this::showLog);
        label("Настройте свой аккаунт при первом запуске. Дальнейшие настройки Cardinal доступны в вашем Telegram-боте.", 13, 0xffa5a4b8);
        refresh();
        if (state == null && !new File(getFilesDir(), "cardinal/configs/_main.cfg").isFile()
                && !new File(getFilesDir(), "pending-backup.zip").isFile()) {
            startActivity(new Intent(this, SetupActivity.class));
        }
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(CardinalService.STATUS);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(receiver, filter);
    }
    @Override protected void onStop() { unregisterReceiver(receiver); super.onStop(); }
    @Override protected void onResume() {
        super.onResume();
        ActivityManager manager = getSystemService(ActivityManager.class);
        running = false;
        for (ActivityManager.RunningServiceInfo info : manager.getRunningServices(Integer.MAX_VALUE)) {
            if (info.service.getClassName().equals(CardinalService.class.getName())) { running = true; break; }
        }
        refresh();
    }
    private void refresh() {
        if (status == null) return;
        boolean configured = new File(getFilesDir(), "cardinal/configs/_main.cfg").isFile();
        boolean pending = new File(getFilesDir(), "pending-backup.zip").isFile();
        status.setText(running ? "●  Служба Cardinal запущена" :
            lastMessage != null ? lastMessage :
            pending ? "Архив готов к импорту при запуске" :
            configured ? "●  Cardinal остановлен" : "Требуется первичная настройка");
        setup.setVisibility(!configured && !pending && !running ? View.VISIBLE : View.GONE);
        start.setEnabled(!running && (configured || pending));
        stop.setEnabled(running);
        importButton.setEnabled(!running);
    }
    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_BACKUP || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        new AlertDialog.Builder(this).setTitle("Импорт конфигурации")
            .setMessage("При запуске архив заменит совпадающие файлы конфигурации Cardinal.")
            .setNegativeButton("Отмена", null).setPositiveButton("Импортировать", (dialog, which) -> importFile(uri)).show();
    }
    private void importFile(Uri uri) {
        File temp = new File(getFilesDir(), "import.tmp");
        try {
            try (InputStream input = getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(temp)) {
                if (input == null) throw new Exception();
                byte[] buffer = new byte[8192]; int n;
                while ((n = input.read(buffer)) != -1) output.write(buffer, 0, n);
            }
            try (ZipFile zip = new ZipFile(temp)) {
                if (zip.getEntry("configs/_main.cfg") == null) throw new Exception();
            }
            Files.move(temp.toPath(), new File(getFilesDir(), "pending-backup.zip").toPath(), StandardCopyOption.REPLACE_EXISTING);
            lastMessage = null; refresh();
        } catch (Exception e) {
            temp.delete();
            Toast.makeText(this, "Нужен ZIP с configs/_main.cfg в корне", Toast.LENGTH_LONG).show();
        }
    }
    private void openTelegram() {
        File bot = new File(getFilesDir(), "telegram-bot.txt");
        if (bot.isFile()) {
            try {
                String name = new String(Files.readAllBytes(bot.toPath()), StandardCharsets.UTF_8).trim();
                if (name.matches("[A-Za-z0-9_]{5,32}")) {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + name)));
                    return;
                }
            } catch (Exception ignored) {}
        }
        EditText name = new EditText(this);
        name.setSingleLine(true);
        name.setHint("Имя вашего бота без @");
        new AlertDialog.Builder(this).setTitle("Открыть бота Cardinal")
            .setMessage("Укажите имя Telegram-бота вашей установки Cardinal.")
            .setView(name).setNegativeButton("Отмена", null).setPositiveButton("Открыть", (d, w) -> {
                String value = name.getText().toString().trim().replaceFirst("^@", "");
                if (!value.matches("[A-Za-z0-9_]{5,32}")) {
                    Toast.makeText(this, "Проверьте имя бота", Toast.LENGTH_SHORT).show(); return;
                }
                try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/" + value))); }
                catch (Exception e) { Toast.makeText(this, "Telegram не найден", Toast.LENGTH_SHORT).show(); }
            }).show();
    }
    private void showLog() {
        File file = new File(getFilesDir(), "cardinal/logs/android-console.log");
        String text = "Журнал пока отсутствует.";
        if (file.isFile()) {
            try (RandomAccessFile input = new RandomAccessFile(file, "r")) {
                int size = (int)Math.min(input.length(), 16000);
                input.seek(input.length() - size);
                byte[] bytes = new byte[size]; input.readFully(bytes);
                text = new String(bytes, StandardCharsets.UTF_8);
            } catch (Exception e) { text = "Не удалось прочитать журнал."; }
        }
        TextView log = new TextView(this);
        log.setText(text); log.setTextIsSelectable(true); log.setPadding(dp(16), dp(12), dp(16), dp(12));
        ScrollView scroll = new ScrollView(this); scroll.addView(log);
        new AlertDialog.Builder(this).setTitle("Журнал запуска").setView(scroll).setPositiveButton("Закрыть", null).show();
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private TextView label(String text, int size, int color) {
        TextView view = new TextView(this); view.setText(text); view.setTextSize(size); view.setTextColor(color);
        view.setPadding(0, dp(7), 0, dp(7)); layout.addView(view); return view;
    }
    private Button button(String text, Runnable action) {
        Button button = new Button(this); button.setText(text); button.setAllCaps(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(52));
        params.topMargin = dp(8); layout.addView(button, params);
        button.setOnClickListener(v -> action.run()); return button;
    }
}
