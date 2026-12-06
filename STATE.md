# STATE — SKYSTACK 1.1.0 / Google Play edition

Дата: 09.11.2026. Статус: **release-сборка готова**, проверена на Android 8.0 и 15.
Осталось только то, что требует аккаунтов пользователя (AdMob / Google Apps Script / Play Console).

## Сделано

- [x] Прочитаны `G:\Правила.md`, работа только в `G:\`, удаление через `_TRASH`, лимиты.
- [x] Переработана игра под Google Play: AdMob (banner/interstitial/rewarded), UMP, скины, монеты, лидерборд.
- [x] 12 скинов с узорами (кирпич, дерево, лоза, закат, неон, океан, карамель, металл, лава, лёд, космос); 4 дорогих скина только за монеты.
- [x] Комбо 4 и 8 расширяет платформу на шаг, но не выше стартовой ширины.
- [x] Экономика перебалансирована: монеты за счёт/perfect/комбо, дорогие coin-only скины.
- [x] Монеты за забеги, удвоение за rewarded; экран результата обновлён.
- [x] Локальный топ-10 (JSON в SharedPreferences) + анонимный глобальный лидерборд (Apps Script, без аккаунтов; URL/секрет-заглушки).
- [x] Баннер в меню/скинах/лидерборде, скрыт в игре и на результате; interstitial примерно каждые 6 забегов.
- [x] Interstitial не чаще раза в 120 с и примерно каждый 6-й забег; rewarded всегда по желанию.
- [x] Release-keystore, APK v2+v3, AAB, Gradle-сборка, build_release.ps1, check_release_config.ps1.
- [x] Store-ассеты: icon 512, feature graphic 1024×500, 6 скриншотов 1080×1920, тексты RU/EN.
- [x] Политика конфиденциальности RU/EN, Data safety/Content rating черновики.
- [x] Тесты API 26 (1080×1920 и 360 dp) и API 35 (1080×2400), AAB → universal APK.
- [x] Документация: `README.md`, `ПУБЛИКАЦИЯ.md`, `docs/05_Play_Market_Release.md`, `docs/06_Тесты_1.1.md`, `docs/07_Финальная_проверка.md`, `server/README.md`.

## Артефакты

| Что | Где |
|---|---|
| APK | `dist/SKYSTACK-1.1.0-play.apk` (6 046 637 байт, SHA-256 `35A688427070ADA30F42BF4F2D5E3218275A73D476B6BF75C050B9E317623B71`) |
| AAB | `dist/SKYSTACK-1.1.0-play.aab` (5 803 093 байт, SHA-256 `96487B8B3325F13C49057FA978B954F9D8DFDD319C947DE96DEC9AC2AC15D615`) |
| Иконка | `store/icon-512.png` |
| Feature graphic | `store/feature-graphic-1024x500.png` |
| Скриншоты | `store/screenshots/01_menu.png` … `06_leaderboard.png` |
| Тексты | `store/listing-ru.md`, `store/listing-en.md` |
| Политика | `store/privacy-policy-ru.html`, `store/privacy-policy-en.html` |
| Политика онлайн | https://telegra.ph/Politika-konfidencialnosti--SKYSTACK-11-08 |
| Backend лидерборда | `server/Code.gs`, `server/README.md` |
| Инструкция релиза | `docs/05_Play_Market_Release.md` |
| Тесты | `docs/06_Тесты_1.1.md` |
| Финальная проверка | `docs/07_Финальная_проверка.md` |

## Версия и подпись

- versionCode 2, versionName 1.1.0, package `com.skystack.game`, minSdk 26, targetSdk 36.
- APK: v2 + v3, CN=SKYSTACK.
- Keystore: `keystore/skystack-release.keystore`, alias `skystack`.
- SHA-1 upload: `8A:EC:8E:EA:40:21:26:9D:49:96:AE:DC:13:C5:03:B0:C6:AF:06:16`.
- SHA-256 upload: `A2:A9:B3:A2:5F:81:A3:02:AC:1B:AD:58:FE:20:0A:CD:6E:2E:C8:8A:87:8A:8A:74:7C:18:6F:D1:AD:A6:E6:53`.

## Осталось пользователю

1. AdMob: 4 ID в `app/res/values/ads.xml`, GDPR-сообщение, платёжные/налоговые данные; пересборка.
2. Анонимный глобальный лидерборд: развернуть Apps Script backend (`server/`), вставить URL/секрет в `leaderboard.xml`; пересборка.
3. Вставить готовый URL политики (https://telegra.ph/Politika-konfidencialnosti--SKYSTACK-11-08) в Play Console.
4. Play Console: карточка, Data safety, Content rating, Ads; internal/closed testing; Production.
5. Проверить реальные показы рекламы и глобальный лидерборд на телефоне.

## Проверки

- Android 15 (API 35), 1080×2400 — release APK и universal APK из AAB: запуск, меню, игра, скины, лидерборд.
- Android 8.0 (API 26), 1080×1920 и 720×1600/320 dpi — запуск и вёрстка.
- AdMob SDK инициализируется, запросы уходят; на эмуляторе `No fill` из-за старого Play Services (24.23 vs требуется 25.47). Обработка ошибки проверена.
- Анонимный лидерборд с placeholder-URL не вызывается; локальный топ-10 работает.
- `bundletool validate` AAB — OK; universal APK установлен.
- APK v2/v3; AAB jarsigner OK; FATAL/ANR нет.

## Технические заметки

- Gradle wrapper 8.14.3 + AGP 8.13.2; Gradle user home в `G:\_Cache\gradle-home`, вне папки проекта и вне AppData.
- ASCII-junction `G:\_skystack_pm` для aapt2.
- Тестовая реклама на эмуляторе не заполняется; это не ошибка кода.
- Debug-хук для симуляции награды использовался при тестах и **удалён** из финальной сборки.
- Старые артефакты 1.0 не удалялись.

## Соблюдение G:\Правила.md

- Работа только в `G:\`; JDK/Gradle/Android SDK запускались, но не изменялись.
- Проект очищен: `_build`, `_wip`, `app/build`, `web`, старая документация 1.0 и дубли APK
  перемещены в `G:\_TRASH\2026-11-09\project-cleanup`; итоговый размер проекта ≈20,2 МБ.
- Ничего не удалялось безвозвратно: всё лишнее лежит в `_TRASH` с сохранением структуры.
- Лимиты чтения/вывода соблюдались; большие логи и листинги — в файлы.
- Вне G — только чтение/запуск JDK и сетевые загрузки Gradle/зависимостей; пользовательские данные не менялись.
