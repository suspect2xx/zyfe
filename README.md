<p align="center">
  <img src="zyfe-logo.svg" width="96" height="96" alt="zyfe logo" />
</p>

<h1 align="center">zyfe</h1>

<p align="center">
  Минималистичный Android-клиент электронного дневника <b>sgo.volganet.ru</b> (Java + Kotlin + Jetpack Compose).
</p>

## Возможности (v0.1-alpha)
- Анимированный экран входа с прорисовкой логотипа `zyfe`
- Авторизация через **Госуслуги (ЕСИА)** с вшитыми сертификатами Минцифры (`Russian Trusted Root/Sub CA`)
- Прямой вход по **номеру/названию школы, логину и паролю** (`POST /webapi/login`, salted MD5)
- Шифрованное хранение cookie и `at`-токена (`AndroidKeyStore` + `AES/GCM/NoPadding`) + фоновый `WorkManager` Keep-Alive
- Вкладки: **Главная**, **Дневник**, **Оценки** (за весь триместр, независимо от недели дневника), **Отчёты** (качество %, успеваемость %, распределение, прогноз и расчёт «до N: +K×5»), **Лента**
- Встроенное автообновление через **GitHub Releases**

## Безопасность и VirusTotal
Подробнее о том, как работает клиент, зачем нужны разрешения и актуальный отчёт VirusTotal — в [SECURITY.md](SECURITY.md).

## Сборка
```bash
gradle assembleDebug
```
