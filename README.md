# tv-home

**Make a slow, ad-filled Android TV fast and clean again.** Debloat it over Wi-Fi and give it a
tiny Apple TV-style home screen with rotating nature wallpapers. You can hand the whole thing to
Claude Code with one prompt, or do it by hand with the scripts here.

![Before: Google TV home with a sponsored hero. After: clean dock over a Lake Louise wallpaper](before-after.png)

On a 2 GB TCL Google TV this disabled 25 bloat apps and cut the home screen's memory use from
192 MB to 83 MB. Everything is reversible: packages are disabled, never uninstalled.

## Эта версия (Chromecast with Google TV, TCL, планшеты, Windows, по-русски)

Форк [mihirgupta0900/tv-home](https://github.com/mihirgupta0900/tv-home), доработанный для
Chromecast with Google TV 2020 и телевизора TCL Smart TV Pro G08 (оба на Android 14 / Google TV),
планшетов на Android 9 и новее (проверено на Amazon Fire HD 10 2019 с Fire OS 7) и сборки на
Windows. Одна и та же сборка работает везде.

- **Русский интерфейс**: «Доброе утро», «Все приложения», «Настройки», дата по-русски.
- **Погода под датой**: «Иркутск ❄️ −15°». Город определяется по местоположению приставки
  (включите: Настройки → Конфиденциальность → Местоположение), погода с Open-Meteo, а если он недоступен — с met.no; ключи не нужны.
  Обновляется раз в 30 минут, пока открыт главный экран.
- **Долгое нажатие OK на приложении** открывает меню:
  - **Переместить**: стрелками по всему экрану, включая нижний ряд; OK — готово. Порядок сохраняется.
  - **Скрыть**: убирает с главного экрана; вернуть через кнопку «Скрытые» наверху.
  - **Удалить**: системное окно удаления.
  - **О приложении**: страница приложения в настройках Android.
- **Кнопка «Источники»** показывается только там, где есть входы: на TCL это HDMI 1–4, подписанные
  устройства и «Эфирное ТВ»; на Chromecast её нет.
- **Приложения для телефона**, поставленные из APK (у них нет значка «для ТВ»), тоже появляются в
  «Все приложения» и открываются с плитки.
- **Плавная прокрутка** на слабом железе: фон рисуется в один слой, без тяжёлых теней.
- **Заставка** после 15 минут простоя (во время фильма не включается) или сразу по кнопке «Назад» на
  главном экране: нарисованный пейзаж в тёплых приглушённых тонах. Каждые 20 минут он сменяется
  другим — горы, озеро с отражением (зимой замёрзшее), морской берег с солнечной или лунной дорожкой,
  поля, густой лес. Он меняется по времени года, по настоящей высоте солнца над
  вашим городом (рассвет, день, закат, ночь с луной в нужной фазе) и по погоде: облака, туман, идущий
  снег или дождь. Поверх — часы, погода с ветром и влажностью, прогноз на 4 дня и календарь месяца
  с выходными и праздниками. Текст понемногу сдвигается, чтобы не выжигать экран.
  Под календарём — все оставшиеся в этом месяце праздники, каждый своей строкой.
  Кнопка **«Настройки»** наверху главного экрана открывает меню: настройки ТВ, время до заставки
  (5, 10, 15, 30 минут или 1 час) и «Показать заставку». Менять время лаунчер может с разрешением, которое выдаётся по ADB
  (`adb shell appops set com.mihir.tvhome WRITE_SETTINGS allow`, `install-launcher.ps1` делает это сам).
  У телевизоров TCL есть свой «сон» через ~19 минут простоя: если заставка назначена позже, она не
  успеет появиться, лаунчер об этом предупредит.
  `install-launcher.ps1` включает её сам (`-ScreensaverMinutes 0` — не трогать заставку). Посмотреть
  пейзаж для любой погоды без ожидания:
  `adb shell am start -n com.mihir.tvhome/.ScenePreview --ei code 71 --ei season 0 --ef elev -20`
  (параметры описаны в [ScenePreview.java](launcher/src/com/mihir/tvhome/ScenePreview.java),
  `--ei view 0..4` выбирает пейзаж).
- **Планшеты.** На устройстве с сенсорным экраном и без режима ТВ лаунчер сам переходит на касания:
  приложение открывается касанием плитки, меню — долгим нажатием, «Переместить» — касанием плитки,
  на место которой поставить. Подписи видны под всеми плитками, кнопки и меню крупнее, экран
  листается пальцем. Строка состояния и кнопки навигации остаются на месте, в «Все приложения» —
  все приложения планшета, включая встроенные. «Назад» из сетки прокручивает наверх, заставка
  закрывается касанием. Экран всегда горизонтальный (в обе стороны). Установка по USB:

  ```
  adb install tvhome.apk
  adb shell pm grant com.mihir.tvhome android.permission.ACCESS_FINE_LOCATION
  adb shell appops set com.mihir.tvhome WRITE_SETTINGS allow
  adb shell cmd package set-home-activity com.mihir.tvhome/.MainActivity
  ```

  На проверенном Fire HD 10 родной лаунчер Amazon был отключён заранее
  (`adb shell pm disable-user --user 0 com.amazon.firelauncher`).
- **Сборка и установка на Windows** без Gradle: [launcher/build.ps1](launcher/build.ps1),
  [tools/windows/](tools/windows/) и списки отключаемых приложений для
  [Chromecast](examples/chromecast-google-tv-2020/) и [TCL G08](examples/tcl-google-tv-g08/).
  У телевизора TCL отладка работает через обычный порт: `adb connect <ip>:5555`, без кода.
- На Chromecast была включена настройка «Не выключать экран при зарядке» — с ней система никогда не
  считает приставку простаивающей и заставка не запускается. Установка её выключает.

Нужны JDK 17, Android SDK (build-tools 34.0.0, platform android-34) и
[Platform Tools](https://developer.android.com/tools/releases/platform-tools) с `adb`.

```powershell
# 1. Включить на приставке «Для разработчиков» → «Беспроводная отладка», затем:
adb pair 192.168.1.X:ПОРТ_СОПРЯЖЕНИЯ      # код из «Подключить устройство с помощью кода»
adb connect 192.168.1.X:ПОРТ_ПОДКЛЮЧЕНИЯ
# 2. Отключить мусор (обратимо) и поставить лаунчер:
powershell -ExecutionPolicy Bypass -File tools\windows\disable.ps1 examples\chromecast-google-tv-2020\debloat.txt
powershell -ExecutionPolicy Bypass -File tools\windows\install-launcher.ps1
# Вернуть всё как было:
powershell -ExecutionPolicy Bypass -File tools\windows\restore.ps1 examples\chromecast-google-tv-2020\debloat.txt
```

Приложения нижнего ряда при первом запуске задаются в
[launcher/res/values/config.xml](launcher/res/values/config.xml), дальше их можно двигать прямо на ТВ.
На Windows aapt2 записывает пути ассетов с `\`, поэтому `build.ps1` добавляет обои в APK сам.

## Do it with Claude Code (easiest)

1. On the TV: Settings → System → About → press OK on **Build** 7 times → back → Developer options
   → turn on **USB debugging**. Keep the TV on, on the same Wi-Fi as your computer.
2. Clone this repo, open Claude Code inside it (so it can reuse the launcher and scripts), and paste:

   ```text
   My Android TV is slow and full of ads. Find it on my Wi-Fi, connect over ADB, and debloat it:
   disable the manufacturer's ads, telemetry and junk (reversibly, never uninstall), asking me first
   about apps and features I might use. Then build and install a fast, minimal Apple TV-style home
   screen with a dock of my favourite apps and rotating nature wallpapers. Back up before changing
   anything, check every step with screenshots from the TV, and give me a restore script.

   Heads-up from people who've done this: use the adb-shell Python package if macOS blocks adb; on
   Google TV also disable com.google.android.tungsten.setupwraith or it hijacks the Home button; and
   test the Home button from inside an app.
   ```

3. Accept "Allow USB debugging?" on the TV when asked, then answer a few questions: which apps you
   use, which go in the dock, whether you want wallpapers.

The prompt is short on purpose; Claude works out the details. The gotchas below are there in case it gets stuck.

## Do it by hand (macOS)

```bash
./setup.sh                                                  # Python ADB client, JDK 17, Android SDK
tools/find-tv.sh                                            # finds the TV, saves its IP
tools/venv/bin/python -I tools/tv.py --probe                # model, Android version
tools/disable.sh examples/tcl-google-tv-g07/debloat.txt     # or your own list, see examples/
launcher/build-and-install.sh                               # build + install the launcher
```

Undo everything with `tools/restore.sh <the same list>`.

## What's here

| Path | What it is |
|---|---|
| [PROMPT.md](PROMPT.md) | The prompt for Claude Code / any coding agent |
| [launcher/](launcher/) | The home screen and its screensaver. 11 MB including the wallpapers; plain Android, no background services; network only for the weather |
| [launcher/build.ps1](launcher/build.ps1) | Windows build of the APK (no Gradle) |
| [tools/windows/](tools/windows/) | Windows scripts: disable / restore a debloat list, build + install the launcher |
| [launcher/res/values/config.xml](launcher/res/values/config.xml) | Dock apps, hidden apps, Live TV app, grid columns |
| [tools/tv.py](tools/tv.py) | Pure-Python ADB client: shell, batch, screenshots, chunked APK push |
| [tools/find-tv.sh](tools/find-tv.sh) | Finds Android TVs on your Wi-Fi |
| [tools/type.sh](tools/type.sh) | Type into the TV's on-screen keyboard from your laptop (`tools/type.sh` alone prompts hidden, for passwords) |
| [tools/disable.sh](tools/disable.sh), [tools/restore.sh](tools/restore.sh) | Apply / undo a debloat list |
| [examples/](examples/) | Debloat lists per TV model |

## The launcher

- Clock, greeting and date top-left. Frosted pills top-right for **Inputs** (HDMI/AV/Live TV
  dropdown; the remote's Menu key opens it too), **Wi-Fi** (shows the network name) and **Settings**.
- A dock of your favourite apps. The focused app's name appears above it over a glow coloured from
  its banner. Press Down for every other app in a grid.
- 24 nature photos crossfade every 10 minutes, with a scrim so text stays readable. Swap them in
  `launcher/assets/wallpapers/` (1920×1080 JPEGs, credits in `launcher/WALLPAPER-CREDITS.md`).
- Deterministic D-pad focus, remembers the last tile, picks up newly installed apps on return.

Change the dock: edit `config.xml`, then run `launcher/build-and-install.sh`.

## Gotchas we hit

- **macOS blocks the `adb` binary** on the local network ("No route to host"). `tools/tv.py` uses
  the `adb-shell` Python package instead.
- **Google TV hijacks the Home button.** With the stock launcher disabled, the setup app
  (`com.google.android.tungsten.setupwraith`) has a higher HOME priority than any third-party
  launcher. The install script disables it; `restore.sh` re-enables it.
- **Home opened the launcher behind the current app**, because of a stale home task from switching
  launchers. Force-stopping the launcher and `com.android.tv.settings` and pressing Home fixes it.
  The install script does this.
- **Chained `pm` commands** (`pm disable a; pm disable b`) can silently stop after the first. The
  scripts run one per shell call.
- **Apps installed from the Play Store didn't appear**, because the package broadcast was missed
  while another app was in front. The launcher re-checks with `getChangedPackages` on every return.
- **Unsplash blocks scripted downloads** with a bot check. The wallpapers come from Wikimedia
  Commons Featured Pictures instead.

## Supported TVs

Android TV and Google TV: TCL, Xiaomi/Redmi, Hisense, Sony, OnePlus, Realme, Nvidia Shield,
Chromecast with Google TV and most others. Not Samsung (Tizen), LG (webOS) or Fire TV.
Tested on: TCL Google TV (Android 11), Chromecast with Google TV 2020 (Android 14). The same APK also runs
on Android 9+ tablets in a touch mode (tested on an Amazon Fire HD 10 2019). Add yours to `examples/`.

## Credits

Inspired by [Gathin23/tv-vibehack](https://github.com/Gathin23/tv-vibehack). Wallpaper photos are
from Wikimedia Commons under their own licences, see
[launcher/WALLPAPER-CREDITS.md](launcher/WALLPAPER-CREDITS.md). Code is MIT, see [LICENSE](LICENSE).
