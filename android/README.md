# Cardinal Mobile

Android 10+ оболочка для запуска FunPay Cardinal. Настройки остаются в Telegram-боте.

## Сборка

GitHub Actions → Build Android APK → Run workflow. APK доступен в артефакте `cardinal-mobile-debug` после успешной сборки.

Локально нужны JDK 17/21, Python 3.11, Gradle 8.9 и Android SDK API 35. Выполните `./android/prepare-source.ps1`, затем `gradle -p android :app:assembleDebug`.

## Использование

Импортируйте ZIP настроенной установки Cardinal с `configs/_main.cfg` в корне архива. Затем запустите службу. Совпадающие файлы конфигурации будут заменены при запуске. Совместимость с устройством требует проверки.
