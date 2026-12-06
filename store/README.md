# Store-ассеты SKYSTACK

| Файл | Назначение | Требование Google Play |
|---|---|---|
| `icon-512.png` | Иконка приложения | 512×512, PNG 32-bit |
| `feature-graphic-1024x500.png` | Баннер в карточке | 1024×500, PNG/JPEG |
| `screenshots/01_menu.png` | Меню | 1080×1920, 9:16 |
| `screenshots/02_gameplay.png` | Геймплей | 1080×1920 |
| `screenshots/03_gameover.png` | Результат | 1080×1920 |
| `screenshots/04_skins.png` | Скины, страница 1 | 1080×1920 |
| `screenshots/05_skins2.png` | Скины, страница 2 | 1080×1920 |
| `screenshots/06_leaderboard.png` | Глобальный лидерборд | 1080×1920 |
| `listing-ru.md` | Тексты карточки RU | — |
| `listing-en.md` | Тексты карточки EN | — |
| `privacy-policy-ru.html` | Политика конфиденциальности RU | опубликовать по URL |
| `privacy-policy-en.html` | Политика конфиденциальности EN | опубликовать по URL |

Скриншоты сняты на Android 8.0 (API 26), 1080×1920, русский язык. Это валидный формат 9:16.
Если будете переснимать на телефоне 20:9, обрежьте/добавьте поля до 9:16 — Google Play не принимает
слишком вытянутые изображения.

## Перегенерация

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File tools\gen_store_assets.ps1
```

Скрипт пересобирает иконку и feature graphic. Скриншоты снимаются с эмулятора/телефона вручную
(`adb exec-out screencap -p > file.png`).
