"""Runs the existing Cardinal distribution inside the Android application."""
import hashlib
import os
from pathlib import Path, PurePosixPath
import runpy
import shutil
import traceback
import zipfile


def unpack_source(archive, runtime):
    digest = hashlib.sha256(archive.read_bytes()).hexdigest()
    marker = runtime / ".source-revision"
    if marker.exists() and marker.read_text() == digest:
        return
    with zipfile.ZipFile(archive) as source:
        for item in source.infolist():
            path = PurePosixPath(item.filename)
            if item.is_dir() or path.is_absolute() or ".." in path.parts:
                continue
            if path.parts[0] in {"configs", "storage", "logs", "plugins", ".github"}:
                continue
            destination = runtime.joinpath(*path.parts)
            destination.parent.mkdir(parents=True, exist_ok=True)
            with source.open(item) as src, destination.open("wb") as dst:
                shutil.copyfileobj(src, dst)
    # Dependencies are already included in the APK. Avoid running desktop pip.
    main = runtime / "main.py"
    text = main.read_text(encoding="utf-8-sig")
    start = text.index("import time")
    end = text.index("import Utils.cardinal_tools")
    main.write_text(text[:start] + "import time\n" + text[end:], encoding="utf-8")
    marker.write_text(digest)


def import_backup(backup, runtime):
    if not backup.exists():
        return
    with zipfile.ZipFile(backup) as source:
        entries = source.infolist()
        names = {item.filename.replace("\\", "/") for item in entries}
        if "configs/_main.cfg" not in names:
            raise ValueError("В архиве отсутствует configs/_main.cfg")
        for item in entries:
            path = PurePosixPath(item.filename.replace("\\", "/"))
            if item.is_dir() or path.is_absolute() or ".." in path.parts:
                continue
            if not path.parts or path.parts[0] not in {"configs", "storage", "plugins"}:
                continue
            destination = runtime.joinpath(*path.parts)
            destination.parent.mkdir(parents=True, exist_ok=True)
            with source.open(item) as src, destination.open("wb") as dst:
                shutil.copyfileobj(src, dst)
    backup.unlink()


def configure(files_directory, funpay_key, telegram_token, password):
    """Create the initial configuration using Cardinal's own defaults."""
    base = Path(files_directory)
    runtime = base / "cardinal"
    runtime.mkdir(parents=True, exist_ok=True)
    unpack_source(base / "cardinal-source.zip", runtime)
    os.chdir(runtime)
    import sys
    sys.path.insert(0, str(runtime))
    from first_setup import default_config, create_config_obj, create_configs
    from Utils.cardinal_tools import hash_password
    import telebot

    configs = runtime / "configs"
    configs.mkdir(exist_ok=True)
    target = configs / "_main.cfg"
    if target.exists():
        raise RuntimeError("Конфигурация уже существует")
    bot_username = telebot.TeleBot(telegram_token).get_me().username
    config = create_config_obj(default_config)
    config.set("FunPay", "golden_key", funpay_key)
    config.set("Telegram", "enabled", "1")
    config.set("Telegram", "token", telegram_token)
    config.set("Telegram", "secretKeyHash", hash_password(password))
    create_configs()
    with target.open("w", encoding="utf-8") as output:
        config.write(output)
    return bot_username


def run(files_directory):
    base = Path(files_directory)
    runtime = base / "cardinal"
    runtime.mkdir(parents=True, exist_ok=True)
    unpack_source(base / "cardinal-source.zip", runtime)
    import_backup(base / "pending-backup.zip", runtime)
    if not (runtime / "configs" / "_main.cfg").exists():
        raise RuntimeError("Сначала импортируйте конфигурацию Cardinal")
    os.chdir(runtime)
    import sys
    sys.path.insert(0, str(runtime))
    logs = runtime / "logs"
    logs.mkdir(exist_ok=True)
    with (logs / "android-console.log").open("a", encoding="utf-8", buffering=1) as output:
        from contextlib import redirect_stdout, redirect_stderr
        with redirect_stdout(output), redirect_stderr(output):
            try:
                runpy.run_path(str(runtime / "main.py"), run_name="__main__")
            except BaseException:
                traceback.print_exc(file=output)
                raise
