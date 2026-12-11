# Design: LOE Outages — віджет графіка ГПВ

**Дата:** 2026-12-11  
**Джерело:** `SPEC.md` (Downloads) + узгоджені рішення нижче.

## Рішення

- Один модуль `app`, пакети `data` / `domain` / `ui` / `widget` / `work`.
- Retrofit + OkHttp + kotlinx.serialization; два base URL (address / schedule).
- Віджет Glance: **без іконки ↻** — весь віджет один тап → деталі першої адреси. Оновлення лише WorkManager + ручне в застосунку.
- Мова UI: українська. TZ: `Europe/Kyiv`.

## Кольори (додано до дизайну)

Не фіолетовий / не cream-serif. Спокійна «енергетична» палітра + чіткі стани світла.

| Роль | Світла тема | Темна тема | Примітка |
|------|-------------|------------|----------|
| Primary | `#0B6E4F` (глибокий зелений) | `#3DDC97` | бренд / «світло є» |
| Secondary | `#1B4F72` (синьо-сланець) | `#5DADE2` | група, мета |
| Outage | `#C0392B` | `#E74C3C` | немає світла (червоний) |
| Outage soft | `#E67E22` | `#F39C12` | попередження / «скоро вимкнуть» |
| Surface | `#F4F7F5` | `#121816` | фон екранів (легкий зеленуватий tint) |
| Timeline on | `#C5D5CC` | `#2A3B34` | сегмент «є» |
| Timeline off | `#C0392B` @ 85% | `#E74C3C` @ 80% | сегмент «немає» |
| Now marker | `#1B4F72` | `#5DADE2` | риска «зараз» |
| Stale / error | `#6C7A73` текст + жовтий бейдж `#F1C40F` | аналог | застарілі дані — явно, не як «Є» |

Віджет: dynamic Material You, якщо доступно; інакше primary/outage з таблиці. Червоний/помаранчевий — **лише** для outage.

## Архітектура

```
UI → AddressRepository / ScheduleRepository → APIs + ScheduleParser → DataStore
RefreshWorker → parse → cache → GlanceAppWidget.updateAll()
WidgetTick (локально) → перемальовування на межу інтервалу
```

Анти-ціль: невалідний/старий графік → явний стан, ніколи хибне «Є світло».

## Екрани / віджет / DoD

Як у SPEC §6–§10. Відхилення: немає кнопки refresh на віджеті.

## Self-review

- Без TBD. Кольори й тапи зафіксовані.
- Scope = v1 SPEC (без push, без аварій, без Play).
