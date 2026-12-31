# Безопасность и проверка zyfe

`zyfe` — открытый (open-source) Android-клиент для электронного дневника `sgo.volganet.ru`. Весь исходный код лежит в этом репозитории, сторонней телеметрии, рекламы и скрытых серверов нет.

## Проверка VirusTotal
- **Актуальный скан APK (`v0.2-alpha`):** [Открыть отчёт VirusTotal](https://www.virustotal.com/gui/file-analysis/NDAyNDBjMWYzNDIyNDhkMGYwMzVjMThhYjRmODE3YzY6MTc5ODcxMDc0Mg==)
- **SHA-256 (`v0.2-alpha`):** `b84f49e95523675e04c544560b057746653891602631ff9ff1bd66b3ca2b4162`
- **Предыдущий скан (`v0.1-alpha`):** [Открыть отчёт VirusTotal](https://www.virustotal.com/gui/file/67dca678619b40cf92aacd5426bb87c6719ab41146c09b72b3b6232cea54f346?nocache=1) (`67dca678619b40cf92aacd5426bb87c6719ab41146c09b72b3b6232cea54f346`)

## Что именно делает приложение
1. **Авторизация**
   - Через **Госуслуги (ЕСИА)** в системном `WebView` с официальными корневыми сертификатами Минцифры (`Russian Trusted Root CA` и `Russian Trusted Sub CA` из `res/raw/`).
   - Либо напрямую через API СГО (`POST /webapi/auth/getdata` → `POST /webapi/login` с salted MD5). Пароль нигде не сохраняется.
2. **Хранение сессии**
   - Cookie и токен `at` шифруются локально на устройстве ключом из `AndroidKeyStore` (`AES/GCM/NoPadding`, 256 бит).
   - `android:allowBackup="false"` запрещает выгрузку этих данных в облачный бэкап.
3. **Сетевые запросы (только эти домены)**
   - `sgo.volganet.ru` — дневник, оценки, объявления, пинг сессии.
   - `esia.gosuslugi.ru`, `login.gosuslugi.ru`, `gu-st.ru` — только во время входа через Госуслуги.
   - `api.github.com` / `github.com` — проверка и загрузка обновлений из репозитория `suspect2xx/zyfe`.
4. **Фоновая работа**
   - `KeepAliveWorker` (`WorkManager`) раз в 15/30/60 минут (можно отключить в настройках) делает лёгкий запрос `GET /webapi/context`, чтобы продлить сессию.

## Зачем нужны разрешения в `AndroidManifest.xml`
- `INTERNET` — загрузка дневника, оценок, вход и проверка обновлений.
- `ACCESS_NETWORK_STATE` — запуск фонового Keep-Alive только при наличии сети.
- `REQUEST_INSTALL_PACKAGES` — установка скачанного обновления `.apk` из GitHub Releases после подтверждения пользователем.

## Как убедиться самостоятельно
- Сверьте SHA-256 скачанного APK с указанным выше.
- Или соберите проект из исходников командой `gradle assembleDebug` / `gradle assembleRelease`.
