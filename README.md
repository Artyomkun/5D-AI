# AI — персональная 5D AI-система

Персональная 5D AI для многомерной обработки данных: ядро на Kotlin/JVM, нейросеть на Julia, JNI-мост между ними, MCP-сервер для агентных клиентов и автообновление.

Статус: активная разработка (v1.0.0). Дорожная карта — в [`PLAN.md`](PLAN.md).

## Возможности

- **Универсальное ядро** (`AI.Core`) — запуск приложения, обработка сообщений, обучение моделям, интеграция всего контура.
- **ML-конвейер** (`AI.ML`) — анализ текста, NER, sentiment-модель, менеджер AI-моделей (`GptModule`, `ModelManager`), сбор, чистка, анализ и валидация обучающих данных, набор абстракций ML-подсистем (BML/CML/MML/PML/PsyML).
- **5D-нейросеть на Julia** (`AI.FiveD`) — Neural server (HTTP), нейронные сети и модели, мост обучения (MLBridge), визуализация пятиизмерных нейронов и процесса обучения.
- **JNI-мост Kotlin ↔ Julia** (`Core/bridge`) — `bridge.dll`, собственный код (`bridge.cpp`, `Makefile`), автодискавери и инициализация Julia-стороны.
- **MCP-сервер** (`AI.Utils`) — протокол Model Context Server по STDIO через официальный SDK (`io.modelcontextprotocol.sdk`); доступ к возможностям системы из агентных клиентов (nvim-плагины и др.).
- **Автообновление** (`AppUpdater`, `UpdateServer`) — фоновая проверка и установка обновлений.

## Архитектура

```
Kotlin/JVM (ядро, ML, MCP, автообновление)
        │  JNI (bridge.dll)
Julia 1.12 (5D-нейросеть, Neural server, визуализация)
```

| Компонент   |                    Технологии                                  |
| ------------| ---------------------------------------------------------------|
| Ядро и ML   | Kotlin 2.4, coroutines, kotlinx-serialization, Koin, Jackson 3 |
| MCP-сервер  | io.modelcontextprotocol.sdk, Reactor (STDIO)                   |
| Нейросеть   | Julia 1.12.7, HTTP.jl, Makie/JSON                              |
| Мост        | C++ (JNI), libcxxwrap-julia (сторонняя зависимость)            |
| Логирование | SLF4J + Logback                                                |

## Требования

- **JDK 25** (закреплён в toolchain; более старые не поддерживаются)
- **Julia 1.12.7** (закреплена в `Project.toml`) — только для стороны FiveD
- **MSVC (Windows 11)** — только для пересборки моста `Core/bridge`
- Gradle Wrapper — включён в репозиторий (`./gradlew`)

## Быстрый старт

```bash
./gradlew run       # сборка и запуск ядра (MCP-сервер + автообновление)
./gradlew build     # только сборка
./gradlew check     # все проверки, включая тесты
./gradlew shadowJar # fat JAR (AI-<version>.jar)
```

Для запуска нейросервера отдельно:

```bash
./start_neural_server.sh   # Julia Neural server
./start_ai_system.sh       # ядро + нейросервер
./start_all_systems.sh     # весь контур
```

Docker/Kubernetes: `Dockerfile`, `docker-compose.yml`, манифесты в `k8s/` (сейчас в разработке — см. PLAN.md).

## Структура репозитория

```
app/src/main/kotlin/AI/
├── Core/           # ядро: App.kt, JNI-мост (bridge.cpp, Makefile, bridge.dll)
│   └── bridge/
├── ML/             # ML-конвейер, менеджер моделей, подготовка данных
├── Utils/          # MCP-сервер, автообновление, update-сервер
└── FiveD/          # Julia: NeuralServer, нейросети, визуализация, Project.toml
utils/              # вспомогательная библиотека (Utilities.kt)
k8s/                # манифесты Kubernetes
gradle/             # Gradle Wrapper
```

## Тесты

Тесты — JUnit 5 (`kotlin-test`, `mockk`, `kotlinx-coroutines-test`), каталоги `app/src/test/kotlin` и `utils/src/test/kotlin`:

```bash
./gradlew check
```

CI-пайплайны (секреты, SAST, SCA) добавляются постепенно — см. [`PLAN.md`](PLAN.md).

## Документация

- [`PLAN.md`](PLAN.md) — дорожная карта: DL-движок, мост, MLflow, MCP/ACP-агенты, безопасность, HPC-инфраструктура
- [`SECURITY.md`](SECURITY.md) — политика безопасности: модель доверия, приватный disclosure, градация риска, сканирование
- [`CONTRIBUTING.md`](CONTRIBUTING.md) — как участвовать: маршрутизация issue/PR, требования перед PR
- [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md) — кодекс поведения

## Участие

Участие приветствуется! Начните с [`CONTRIBUTING.md`](CONTRIBUTING.md): баги и мелкие исправления — сразу PR, новые фичи — сначала issue. Уязвимости — только через приватный disclosure ([`SECURITY.md`](SECURITY.md)). AI-generated PR приветствуются наравне с ручными.

## Граница компонентов

`app/src/main/kotlin/AI/Core/bridge/libcxxwrap-julia/` — сторонняя зависимость (JuliaInterop/libcxxwrap-julia), синхронизируемая с GitHub и исключённая из репозитория через `.gitignore`. Отчёты о её устаревании или уязвимостях направляйте upstream-проекту.
