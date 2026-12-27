# PiCreative

[![Paper](https://img.shields.io/badge/Paper-1.21-2f6fb3?style=flat-square)](https://papermc.io/)
![Minecraft](https://img.shields.io/badge/Minecraft-1.21-3fa34d?style=flat-square)
![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)
![Version](https://img.shields.io/badge/version-1.0.0-blue?style=flat-square)

Ограниченный креатив для Paper: удаляет запрещённые предметы из инвентаря и контейнеров и блокирует слишком высокие зачарования. Списки запретов задаются глобально и отдельно для игроков.

[Скачать последний релиз](https://github.com/InkVortexOff/PiCreative/releases/latest) · [Все релизы](https://github.com/InkVortexOff/PiCreative/releases) · [Сообщить о проблеме](https://github.com/InkVortexOff/PiCreative/issues)

## Возможности

- **Запрещённые предметы** — глобальный список `global-forbidden-materials` и персональные списки `player-forbidden`.
- **Проверка контейнеров** — поиск запрещённых предметов в сундуках на заданной глубине (`container-depth`).
- **Ограничение зачарований** — запрет уровней выше `max-enchantment-level` (5).
- **Удаление курсора** — предмет в руке тоже проверяется.
- **Гибкие интервалы** — задержка проверки `check-delay-ticks` (100).
- **Сообщения и права** — настраиваемое сообщение об удалении, права `picreative.limited` и `picreative.admin`.

## Команды

| Команда | Описание |
| --- | --- |
| `/picreative` | Показать подсказку по команде |
| `/picreative reload` | Перезагрузить конфигурацию |
| `/picreative addglobal <материал\|hand>` | Добавить предмет в глобальный список запретов |
| `/picreative addplayer <игрок> <материал\|hand>` | Добавить предмет в список игрока |
| `/picreative addlocal` | Добавить предмет в локальный список |

## Права

| Право | Назначение |
| --- | --- |
| `picreative.limited` | Ограниченный креатив (по умолчанию false) |
| `picreative.admin` | Управление плагином и команда `/picreative` |

## Установка

1. Скачайте `PiCreative-1.0.0.jar` со страницы релизов.
2. Положите jar в папку `plugins/` сервера Paper 1.21+.
3. Запустите сервер и настройте `plugins/PiCreative/config.yml`.

## Конфигурация

```yaml
settings:
  check-delay-ticks: 100
  remove-cursor: true
  forbid-high-enchantments: true
  max-enchantment-level: 5
  container-check: true
  container-depth: 3

global-forbidden-materials:
  - minecraft:beacon
  - minecraft:end_crystal
  - minecraft:tnt_minecart

player-forbidden: {}
```

## Сборка из исходников

```bash
mvn clean package
```

Готовый jar появится в `target/PiCreative-1.0.0.jar`. Нужны JDK 21 и Maven; внешних библиотек нет.

## Автор

Разработано студией **InkVortexOff** — автор **f1xal**.

## Лицензия

MIT — см. файл [LICENSE](LICENSE).
