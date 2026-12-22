package app.cardinal.mobile;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

public class CardinalService extends Service {
    static final String STATUS = "app.cardinal.mobile.STATUS";
    private static final String CHANNEL = "cardinal";
    private Thread worker;

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager manager = getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Cardinal", NotificationManager.IMPORTANCE_LOW));
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification = new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.cardinal_icon).setContentTitle("Cardinal Mobile")
            .setContentText("Процесс Cardinal запущен").setContentIntent(open).setOngoing(true).build();
        startForeground(1, notification);
        if (worker == null) {
            final String funpayKey = intent == null ? null : intent.getStringExtra("funpay");
            final String telegramToken = intent == null ? null : intent.getStringExtra("telegram");
            final String password = intent == null ? null : intent.getStringExtra("password");
            worker = new Thread(() -> {
                try {
                    File archive = new File(getFilesDir(), "cardinal-source.zip");
                    try (InputStream input = getAssets().open("cardinal-source.zip");
                         FileOutputStream output = new FileOutputStream(archive)) {
                        byte[] buffer = new byte[8192]; int n;
                        while ((n = input.read(buffer)) != -1) output.write(buffer, 0, n);
                    }
                    if (!Python.isStarted()) Python.start(new AndroidPlatform(this));
                    if (funpayKey != null && telegramToken != null && password != null) {
                        String username = Python.getInstance().getModule("android_runner").callAttr("configure",
                            getFilesDir().getAbsolutePath(), funpayKey, telegramToken, password).toJava(String.class);
                        java.nio.file.Files.write(new File(getFilesDir(), "telegram-bot.txt").toPath(),
                            username.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    }
                    Python.getInstance().getModule("android_runner").callAttr("run", getFilesDir().getAbsolutePath());
                    report("Cardinal завершил работу. Проверьте конфигурацию и журнал.");
                } catch (Throwable error) {
                    report(funpayKey != null ? "Не удалось завершить настройку. Проверьте данные и соединение."
                        : "Ошибка запуска Cardinal. Проверьте конфигурацию и журнал.");
                } finally {
                    stopForeground(STOP_FOREGROUND_REMOVE);
                    stopSelf();
                }
            }, "Cardinal");
            worker.start();
        }
        return START_NOT_STICKY;
    }

    private void report(String text) {
        sendBroadcast(new Intent(STATUS).setPackage(getPackageName()).putExtra("message", text));
    }

    @Override public void onDestroy() {
        super.onDestroy();
        // Cardinal owns long-running Python threads. This service runs in its own process.
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
