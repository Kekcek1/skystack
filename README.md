# SKYSTACK 1.1.0 — one-tap tower для Google Play

Нативная Android-игра на Java + Canvas, без Unity/Godot. AdMob, 12 скинов, монеты,
локальный топ-10 и анонимный глобальный лидерборд.

| | |
|---|---|
| APK (тест) | `dist/SKYSTACK-1.1.0-play.apk` |
| AAB (Play) | `dist/SKYSTACK-1.1.0-play.aab` |
| Package | `com.skystack.game` |
| Версия | 1.1.0 (versionCode 2) |
| Android | 8.0+, targetSdk 36 |
| Подпись | v2 + v3, ключ в `keystore/` |

**Публикация:** [`ПУБЛИКАЦИЯ.md`](ПУБЛИКАЦИЯ.md) — единственный пошаговый план (аккаунты, AdMob, сборка, Play Console).

APK/AAB в `dist/` — демо-сборка с тестовыми ID AdMob: играбельна, но без дохода и глобального топа.

## Установка APK

```powershell
adb install -r "G:\games\Google_Play\SKYSTACK\dist\SKYSTACK-1.1.0-play.apk"
```

Если стояла debug-версия 1.0 — сначала удалить: подписи не совпадают.

## Сборка

Требования: JDK 17+, Android SDK build-tools 35, platform android-36. SDK в `local.properties`.

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools\check_release_config.ps1
powershell -NoProfile -ExecutionPolicy Bypass -File tools\build_release.ps1
```

## Документы

| Файл | Что внутри |
|---|---|
| [`ПУБЛИКАЦИЯ.md`](ПУБЛИКАЦИЯ.md) | Пошаговый план выкладки |
| [`STATE.md`](STATE.md) | Статус, хэши, что проверено |
| [`store/listing-ru.md`](store/listing-ru.md) | Тексты карточки, Data safety, рейтинг |
| [`store/README.md`](store/README.md) | Ассеты и перегенерация |
| [`server/README.md`](server/README.md) | Backend лидерборда |

Веб-версия — отдельная папка `G:\games\Google_Play\SKYSTACK_WEB`.

## Структура

```
SKYSTACK/
├── app/                  Java-исходники, манифест, ресурсы
├── dist/                 APK и AAB
├── docs/                 evidence
├── gradle/               wrapper
├── keystore/             release-keystore
├── server/               Code.gs
├── store/                иконка, скриншоты, тексты, политика
├── tools/                скрипты сборки
├── README.md
├── STATE.md
└── ПУБЛИКАЦИЯ.md
```

## Подпись

Keystore `keystore/skystack-release.keystore`, alias `skystack`, пароль — в `keystore.properties`.
SHA-1: `8A:EC:8E:EA:40:21:26:9D:49:96:AE:DC:13:C5:03:B0:C6:AF:06:16`.
Для Play включите Play App Signing и загружайте AAB, не APK.

## Лицензии

Код, иконки и звуки созданы в рамках проекта. Сторонние: Google Mobile Ads, UMP, Google Apps Script. Шрифты системные.
