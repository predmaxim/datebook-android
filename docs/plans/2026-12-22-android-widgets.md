# Виджеты календаря — план

> **Для агентов:** выполнять по superpowers:executing-plans, задача за задачей. Шаги отмечать `- [x]`.

**Цель:** приложение для Android с двумя виджетами, «Неделя» и «Месяц», в стиле TickTick.

**Устройство:** чистая логика (даты, события, ссылки) отделена от Android и покрыта тестами JVM. Виджет рисует один неизменяемый `Screen`: выбранный день, «сейчас» и события собираются вместе, поэтому круг и список не расходятся. Всё, что меняет картинку, увеличивает счётчик в состоянии виджета, и Glance собирает `Screen` заново.

**Инструменты:** Kotlin 2.5.0, AGP 9.5.3, Glance 1.2.0, WorkManager, JUnit 4. Экран настроек — обычные View, без Material.

**Спека:** [2026-12-22-android-widgets-design.md](../specs/2026-12-22-android-widgets-design.md)

## Общие ограничения

- `applicationId` и `namespace` — `io.github.predmaxim.datebook`, имя «Datebook», язык русский (`Locale("ru")`).
- `minSdk 31`, `compileSdk 36`, `targetSdk 36`, Java 21 из mise.
- Без `INTERNET` и `WRITE_CALENDAR`. Библиотека может добавить лишнее разрешение — проверять собранный манифест.
- Gradle — только так: `systemd-run --user --scope -q -p MemoryMax=8G -p MemorySwapMax=0 -- mise exec -- ./gradlew …`.
- В коммитах только автор, без ИИ-атрибуции.
- Ключ подписи — `~/.local/share/datebook-android/signing/`, вне репозитория.

## На что смотреть в ревью

1. Доступ отозвали, пока виджет стоит: «Нет доступа к календарю», а не падение и не «Нет событий». — задача 2
2. Событие на весь день при поясе западнее и восточнее UTC: остаётся на своей дате. — задача 1
3. Событие кончается ровно в полночь: на следующем дне его нет; событие нулевой длины видно. — задача 1
4. Быстрые нажатия `›` подряд: каждое считается, шаг берётся от сохранённого дня. — задача 1 (`step`), 3
5. Выбор сделан вчера: сегодня виджет показывает сегодня, даже если будильник не пришёл. — задача 1

## Файлы

Код — `app/src/main/java/io/github/predmaxim/datebook/`, тесты — `app/src/test/java/…`.

| Файл | За что отвечает |
|---|---|
| `Dates.kt` | сетка, неделя, шаги, названия |
| `Event.kt` | событие, дни, порядок, ближайшая граница |
| `Join.kt` | ссылка на встречу |
| `CalendarStore.kt` | чтение хранилища Android, выбор календарей |
| `Screen.kt` | состояние виджета и сборка `Screen` |
| `Widgets.kt` | два виджета, приёмники, нажатия |
| `Ui.kt` | шапка, дни, список |
| `Updates.kt` | обновление, будильник, слежение за календарём |
| `MainActivity.kt` | настройки |

---

### Задача 1: логика

**Создать:** сборку (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `.mise.toml`, wrapper 9.6.1), `Dates.kt`, `Event.kt`, `Join.kt` и `DatesTest`, `EventTest`, `JoinTest`.

**Даёт:**
- `weekOf(day: LocalDate): List<LocalDate>`; `monthGrid(month: YearMonth): List<List<LocalDate>>`
- `enum class Step { WEEK, MONTH }`; `step(day: LocalDate, by: Step, delta: Int, today: LocalDate): LocalDate`
- `selectedDay(epochDay: Long?, setOn: Long?, today: LocalDate): LocalDate`
- `monthTitle(day, today): String`; `dayTitle(day, today): String`
- `data class Event(id: Long, title: String, begin: Long, end: Long, allDay: Boolean, color: Int, calendar: String, declined: Boolean, join: String?)`
- `Event.isOn(day, zone)`, `Event.isPast(now: Long, zone)`, `Event.time(zone): String`, `List<Event>.ofDay(day, zone)`, `nextBoundary(events, now: Long, zone): Long`
- `findJoin(vararg texts: String?): String?`

- [x] Тесты, сначала красные:
  - сетка: февраль 2027 — 4 строки, декабрь 2026 — 5 (30.11–3.01), август 2026 — 6; строка начинается с понедельника;
  - `step`: неделя от 31.12.2026 вперёд — 7.01.2027; месяц от 22.12 вперёд — 1.01, назад из января — сегодня 22.12;
  - `selectedDay`: выбор вчерашнего дня, сделанный сегодня, действует; сделанный вчера — уже нет;
  - названия: «Декабрь», «Январь 2027», «Сегодня, 22 декабря», «24 декабря»;
  - события: весь день 25.12 (UTC 25–26) в `America/New_York` и `Asia/Yekaterinburg` — только 25-го; 23:00–01:00 — в обоих днях; конец ровно в 00:00 — только первый день; нулевая длина видна; порядок «весь день, потом по началу»;
  - `isPast`: конец равен «сейчас» — прошло; весь день — прошло только назавтра;
  - `nextBoundary`: ближайший конец; если концов нет — полночь, в том числе в день перевода часов;
  - ссылки: случаи из `omcal_test.py` — Teams в `href`, Zoom с точкой в конце, Meet, Телемост и `telemost.360`; отказ для http, `evil.example/zoom.us` и `telemost.yandex.ru.evil.example`.
- [x] `./gradlew testDebugUnitTest` — падает: функций нет.
- [x] Написать код, прогнать снова — всё зелёное. Коммит.

### Задача 2: чтение календаря

**Создать:** `CalendarStore.kt`, `Screen.kt`.

**Даёт:**
- `data class Cal(id: Long, name: String, account: String, color: Int, shown: Boolean)`
- `CalendarStore(context)`: `allowed(): Boolean`, `calendars(): List<Cal>`, `setShown(id, shown)`, `events(from: LocalDate, to: LocalDate, zone): List<Event>`
- `sealed interface Agenda { NoAccess; NoCalendars; data class Day(events: List<Event>) }`
- `data class Screen(today: LocalDate, now: Long, zone: ZoneId, selected: LocalDate, agenda: Agenda)`; `loadScreen(context, prefs: Preferences): Screen`

- [x] `Instances.CONTENT_URI`, запас в сутки с обеих сторон (весь день хранится в UTC), затем `ofDay`. Отменённые отбросить. `SecurityException` и `null` вместо курсора — `NoAccess`.
- [x] Переключатели — только отличия от `VISIBLE` в `SharedPreferences`.
- [x] Сборка `assembleDebug` проходит. Коммит. Поведение проверяет задача 5: без устройства хранилища нет.

### Задача 3: виджеты

**Создать:** `Ui.kt`, `Widgets.kt`, `res/xml/{week,month}_widget.xml`, значки, манифест.

**Даёт:** `WeekWidget`, `MonthWidget: GlanceAppWidget`; `WeekReceiver`, `MonthReceiver`; `SelectDay`, `StepBy: ActionCallback`; `suspend fun bump(context)` — счётчик и `update` каждому виджету.

- [x] Цвета и размеры — из таблицы спеки, отступы — из CSS макета 3.
- [x] «Месяц»: `SizeMode.Responsive`, раскладка со списком от 480 dp. Не больше 10 детей в `Row`/`Column` — ограничение Glance.
- [x] `StepBy` берёт день из сохранённого состояния, не из картинки.
- [x] Сборка проходит. Коммит.

### Задача 4: обновление

**Создать:** `Updates.kt`.

**Даёт:** `object Updates { suspend fun refresh(context) }` — перерисовать, поставить будильник, следить за календарём; если виджетов нет — снять оба. `class SystemReceiver`, `class CalendarChangedWorker`.

- [x] Будильник `setExact(RTC, nextBoundary)`, без права на точный — `set`.
- [x] Слежение: `addContentUriTrigger(CalendarContract.CONTENT_URI, true)`, только если доступ есть.
- [x] Сборка проходит. Коммит.

### Задача 5: настройки, проверка, выпуск

**Создать:** `MainActivity.kt`, `README.md`, картинки предпросмотра, подпись.

- [x] Экран: кнопка доступа (после отказа навсегда — системные настройки приложения), список календарей по учётным записям, переключатели.
- [x] Эмулятор, русский язык, выдуманные события через `adb shell content insert`. Проверить: оба виджета против макета; растянуть и сжать месяц; нажатия на день, `‹ ›`, значок, `+`, `⋮`, событие, камеру; пустой день; нет доступа; календари выключены; новое событие появляется само; переход через полночь; перезагрузка.
- [x] Собранный манифест: нет `INTERNET` и `WRITE_CALENDAR`.
- [x] Подписанный APK. README: что это, снимки, установка, Яндекс через DAVx⁵, сборка.
- [x] Ревью всей ветки свежим агентом, исправления.
- [x] Репозиторий `predmaxim/datebook-android` на GitHub, публичный.
