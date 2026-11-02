# Текущая дорожная карта разработки 5D AI

 _По мере выхода новых версий мы будем обновлять задачи в этом плане развития, указывая соответствующие версии, и добавлять новые задачи._
 ***

## Мост Kotlin ↔ Julia (Q1 2027 - Q2 2027)

- [ ] Изоляция CI-раннера: Self-hosted Windows-раннер должен быть эфемерным (создается под задачу и удаляется после). Никакого доступа к внутренней сети или прод-секретам.
- [ ] Подпись артефактов: Собранный bridge.dll должен подписываться в CI (например, через signtool), чтобы гарантировать, что он не был подменен.
- [ ] ASan/UBSan: Сборка моста в режиме отладки с AddressSanitizer и UndefinedBehaviorSanitizer для отлова утечек памяти и ошибок в C++.
- [ ] Fuzzing: Использовать AFL++ или libFuzzer для фаззинга входных данных, передаваемых через мост (JNI <=> jlcxx), чтобы исключить падения из-за некорректных структур.
- [ ] Мониторинг JNI: Логирование времени вызовов JNI и размера передаваемых данных (для выявления аномалий).

## Orchestrator: MOA + MOE (Q4 2026 - Q2 2027)

- [ ] Сборка пайплайна: Соединить существующие слои MOE/MOA из AI/ML в единый цикл обработки запроса.
- [ ] Единый интерфейс: Привести все существующие модели к общему API для вызова из оркестратора.
- [ ] Сохранение/загрузка: Настроить сериализацию состояния всех слоев в BSON (через bson4k).
- [ ] GAN / DL: Интегрировать модели для генерации изображений и видео (через готовые библиотеки или локальный инференс).
- [ ] RL: Добавить RL-агента для управления маршрутизацией (выбора эксперта) на основе фидбека.
- [ ] Генерация кода: Подключить специализированные LLM для помощи с кодом и контекстом.
- [ ] Передача данных: Настроить мост (JNI <=> jlcxx), чтобы Julia могла понимать команды Kotlin ядра.
- [ ] Формат BSON: Убедиться, что структура BSON совместима с тем, что ожидает Julia (BSON.jl).
- [ ] Оркестратор: Реализовать единую точку входа (MLModels), которая решает, какую модель (GAN, LLM, RL) вызвать.
- [ ] MLflow: Настроить логирование того, какая модель/эксперт сработал, и её метрик.
- [ ] MCP+SDK+CLI: Реализовать транспортный слой для интеграции ядра с IDE и скриптами (передача команд и данных по стандартным протоколам).

## Experts (MOE body)

- [ ] Собрать модели в единую архитектуру. (Q4 2026)
- [ ] Health-check экспертов (Resilience4j `HealthIndicator`). (Q1 2027)
- [ ] `code.review` / `code.gen` эксперты. (Q2 2027)
- [ ] `vision.*` эксперты. (Q1 2027)
- [ ] `image.gen` / `video.gen` эксперты. (Q2 2027)
- [ ] `rl.agent` эксперт. (Q3 2027)
- [ ] Версионирование и переключение экспертов на лету. (Q2 2027)

## Собственный DL-движок (Kotlin, Q1 2027 - Q2 2027)

- [ ] Выбор DL-движка: Использовать KotlinDL (или аналоги) как основу для нейросетей. Не писать тензоры/слои с нуля.
- [ ] Интеграция с ядром: Связать DL-модели (классификация, регрессия) с существующим оркестратором.
- [ ] Сборка GAN: Реализовать генератор и дискриминатор на базе DL-движка (KotlinDL). Это не «ещё один DL», а архитектура поверх него.
- [ ] Обучение GAN: Настроить цикл обучения (чередование шагов генератора и дискриминатора).
- [ ] Генерация: Использовать обученный GAN для создания изображений.
- [ ] RL-агент: Реализовать агента, который обучается в процессе работы (маршрутизация запросов, выбор модели).
- [ ] Награда: Настроить функцию награды (например, качество ответа, скорость, стоимость).
- [ ] Обновление политики: Настроить обновление политики агента на основе фидбека (без перезапуска системы).

## Генеративные модели (GAN / Diffusion / Video)

- [ ] DCGAN: Подключить готовую реализацию (из KotlinDL или аналогов). Настроить пайплайн обучения. (Q2 2027)
- [ ] Diffusion (DDPM): Подключить готовый denoiser и расписание шума. (Q2 2027)
- [ ] Условия (Conditioning): Настроить подачу mask/depth/pose как доп. каналов в готовую модель. (Q2 2027)
- [ ] Img2Img / Inpainting: Использовать готовые пайплайны для редактирования изображений. (Q2 2027)
- [ ] Сборка видео: Использовать готовую модель для генерации кадров + настроить сборку в видеофайл.
- [ ] Водяной знак: Настроить наложение водяного знака на сгенерированный контент. (Q2-Q3 2027)
- [ ] Safety-фильтр: Подключить готовые фильтры (или написать легкие правила) для проверки промптов и результатов. (Q2-Q3 2027)
- [ ] Метрики: Настроить логирование FID/IS (готовые реализации) в MLflow. (Q2-Q3 2027)
- [ ] Экспорт: Сохранять веса обученных моделей в MLflow artifact store. (Q2-Q3 2027)

## Vision — свой движок (Q1 2027 - Q2 2027)

- [ ] Выбор библиотеки: Использовать skiko (Kotlin Multiplatform, Skia) или BoofCV (JVM, OpenCV-совместимый) для декодирования и базовых операций.
- [ ] Контракт изображений: Описать формат передачи изображений (bytes + mime + dimensions + лимиты) в ContextFrame.
- [ ] Безопасность: Защита от decompression-bomb (лимиты на размер и разрешение при декодировании).
- [ ] Аугментации: Поворот/масштаб/кроп на базе выбранной библиотеки.
- [ ] Свой CNN-классификатор: Собрать слои (Conv2D/MaxPool) на базе DL-движка (KotlinDL/Neureka), не писать с нуля.
- [ ] Свой OCR: Использовать сегментацию символов + собственный классификатор для распознавания текста.
- [ ] Эмбеддинги: Извлекать векторы изображений (contrastive-энкодер) для поиска по базе.
- [ ] Attention heatmaps: Реализовать Grad-CAM для визуализации "внимания" модели.
- [ ] Fine-tuning: Дообучить модель на целевом домене.
- [ ] Интеграция с GAN: Подключить генератор изображений (из GAN) к Vision-движку.
- [ ] Передача в Julia: Отправлять готовые изображения или их эмбеддинги в Julia для рендеринга (3D-визуализация, тепловые карты).

## Reinforcement Learning (Q3 2027)

> Реализация агента, награды и обновления политики описана в блоке «Собственный DL-движок (Kotlin)» — здесь выбрана библиотека и среда, там — как именно агент строится.

- [ ] Выбор библиотеки: Использовать готовый движок (например, RL4J от DeepLearning4J или PyTorch Java через биндинги).
- [ ] Контракт среды: Описать интерфейс reset/step/reward для взаимодействия готового движка с твоим кодом.
- [ ] Среда RouterPolicyEnv: Настроить среду, где RL-агент учится выбирать эксперта (модель) для конкретного запроса на основе награды (качество/скорость).
- [ ] RewardModel: Настроить функцию награды на базе твоего верификатора (какой ответ лучше).
- [ ] Подключение агента: Подключить обученного RL-агента как «эксперта» в архитектуру MOA/MOE (он выбирает, какого другого эксперта вызвать).
- [ ] Offline-оценка: Использовать готовые метрики из библиотеки для оценки политики перед деплоем.

## Визуализация 5D модели (Julia) — Part 3

- [ ] `Project.toml`: `Plots`/`Makie`/`GraphRecipes`/`NetworkLayout`/`ProgressMeter` объявлены, но визуализация ещё не включена — подключить. (Q1 2027)
- [ ] Подключить `Makie`/`GraphRecipes`/`NetworkLayout` для интерактивного 3D-рендера 5D-графа. (Q1 2027)
- [ ] `LearningVisualizer`: путь по умолчанию `joinpath(pwd(),"AI","ML")` → конфигурируемый (`DATA_DIR`). (Q4 2026)
- [ ] Живая трансляция: связка `AnimationController` (Julia) ↔ WebSocket-канал (Kotlin). (Q1 2027)
- [ ] Рендер крупных графов через `Makie` + `GraphRecipes`/`NetworkLayout`. (Q2 2027)
- [ ] Проекция 5D→3D для UI + кластеризация (`DimensionalData`). (Q2 2027)
- [ ] Живое обучение в реальном времени (обновление ≤1 c). (Q3 2027)
- [ ] ≥30 fps при ≤5000 узлов (LOD, потоки `RenderUtils`). (Q3 2027)
- [ ] Экспорт: PNG, GIF-анимация (`render_5d_animation`), timelapse. (Q4 2027)

## Neural server (Julia)

- [ ] Гибкая конфигурация слоев: Заменить фиксированное число нейронов (1000) в эндпоинте /neural/add на параметр, передаваемый в запросе. (Q1 2027)
- [ ] Обучение (развитие) нейронов: Подключить Training Loop к весам нейронов для обновления на основе реального фидбека (градиенты, ошибка, reward). Инициализацию весов (Xavier/He) не трогать — она статична на старте.  (Q1 2027)
- [ ] Аутентификация и rate-limit. (Q2 2027)

## MCP server

- [ ] Tool `chat` / `analyze`. (Q4 2026)
- [ ] Tool `learn` (пишет в эксперты). (Q4 2026)
- [ ] Tool `vision.caption`. (Q1 2027)
- [ ] Tool `code.review`. (Q2 2027)
- [ ] Tool `image.generate` / `video.generate`. (Q2 2027)
- [ ] Tool `context.resolve`. (Q2 2027)
- [ ] Tool `rl.train`. (Q3 2027)
- [ ] Tool `viz.*` (session/state/fps). (Q1 2027)
- [ ] Tool `registry.list` / `registry.promote`. (Q1 2027)
- [ ] Resources: `mammoe://experts`, `//registry`, `//viz/{session}`, `//traces/{id}`. (Q2 2027)
- [ ] Транспорт HTTP+SSE / Streamable HTTP (сейчас только STDIO). (Q4 2027)
- [ ] Per-tool scopes + deny-by-default + audit JSONL на вызов. (Q1 2027)

## IDE: agent host + ACP (граница с MCP)

- [ ] Agent host: MAMMOE как отдельный долгоживущий процесс-хост (`mammoe acp`); сессия и её состояние — в хосте, не в редакторе. (Q2 2027)
- [ ] ACP-транспорт: JSON-RPC по stdio, версия — `initialize.protocolVersion` (ACP v1), capabilities (fs/terminal/loadSession/prompt). (Q2 2027)
- [ ] Взять официальный JVM SDK: `acp-kotlin` (`agentclientprotocol/kotlin-sdk`) как каркас agent-рантайма. (Q2 2027)
- [ ] `authenticate` + свои методы аутентификации. (Q3 2027)
- [ ] Сессии: `session/new` (`cwd`, `mcpServers`), `session/load`, `session/list`, `session/resume`, `session/close`, `session/delete`. (Q2 2027)
- [ ] `session/prompt` + стрим `session/update`: `user_message_chunk`, `agent_message_chunk`, `agent_thought_chunk`. (Q2 2027)
- [ ] `session/update`: `tool_call` / `tool_call_update` (статус каждого инструмента), `plan`, `session_info_update`. (Q2 2027)
- [ ] Режимы и команды: `session/set_mode` + `current_mode_update`, `session/set_config_option`, `available_commands_update`. (Q3 2027)
- [ ] Запросы от агента к редактору: `fs/read_text_file`, `fs/write_text_file` — правки идут через редактор. (Q2 2027)
- [ ] Терминал редактора: `terminal/create`, `terminal/output`, `terminal/wait_for_exit`, `terminal/kill`, `terminal/release`. (Q3 2027)
- [ ] `session/request_permission` (подтверждения) и `session/cancel` (отмена). (Q2 2027)
- [ ] Хосты: **OpenCode**, **Zed** (External Agents + ACP Registry), **JetBrains** — все IDE на платформе (IntelliJ, PyCharm, WebStorm, GoLand, Rider, CLion; плагин `jetbrains-acp`), **Neovim** (плагины `agentic.nvim`, `hermes.nvim`, `emeth.nvim`, `acp.nvim`). (Q2 2027)
- [ ] Производные и форковые клиенты: Obsidian (`obsidian-agent-client`), десктоп `acp-ui`, headless `acpx` — тот же ACP. (Q3 2027)
- [ ] Регистрация в `agentclientprotocol/registry` — установка в один клик. (Q3 2027)
- [ ] Рецепт `agent_servers`: `{ "moa-moe": { "type": "custom", "command": "moa-moe", "args": ["acp"] } }`. (Q2 2027)
- [ ] Отладка и приёмка: разбор `dev: open acp logs` + интеграционные тесты ACP-сессии. (Q3 2027)
- [ ] Не дублировать MCP: MCP-серверы хоста отдаются агенту через `session/new.mcpServers`. (Q3 2027)
- [ ] Второй фронт — MCP, где ACP нет: **Claude Code, Cursor, VS Code Copilot, Windsurf** и MCP-агрегаторы (JSON-RPC: stdio + Streamable HTTP/SSE). (Q1 2027)
- [ ] Зафиксировать границу: через MCP доступны только `tools`/`resources`/`prompts` — сессий, плана, diff-ревью, терминала, подтверждений, режимов и resume там нет, это закрывает только ACP. (Q2 2027)
- [ ] Матрица лимитов MCP-клиентов (sampling/elicitation, размер ответа, таймауты, auth) в `docs/contracts`. (Q3 2027)

## SDK

- [ ] Создать типизированный клиент для работы с ядром. (Q2 2027)
- [ ] Добавить обработку ошибок и повторные попытки при сбоях. (Q2 2027)
- [ ] Заменить временные заглушки в API на официальный SDK. (Q2 2027)
- [ ] Выпустить стабильную версию SDK (1.0) с примерами. (Q4 2027)

## CLI

- [ ] Разработать интерфейс командной строки для управления ядром. (Q3 2027)
- [ ] Добавить команды для работы с моделями (запуск, анализ, обучение). (Q3 2027)
- [ ] Добавить команды для управления сессиями и визуализацией. (Q3 2027)
- [ ] Добавить команды для управления реестром моделей. (Q3 2027)
- [ ] Реализовать поддержку MCP (как транспорт для инструментов). (Q4 2027)
- [ ] Реализовать поддержку ACP (для глубокой интеграции в IDE). (Q2 2027)
- [ ] Стандартизировать коды возврата (успех, ошибка проверки, недоступность сервера). (Q3 2027)

## Реестр моделей и экспериментов (MLflow, Kotlin/JVM)

- [ ] Подключить `org.mlflow:mlflow-client` (смотреть если измениться пакет в будушем, 3.1.1, Apache-2.0) — tracking из Kotlin/JVM. (Q4 2026)
- [ ] Прогон: `MlflowContext.setExperimentName(...)` + `startRun()` → run. (Q4 2026)
- [ ] Параметры: `logParam` / `logBatch`. (Q4 2026)
- [ ] Метрики: `logMetric(runId, key, value, ts, step)`, история — `getMetricHistory`. (Q4 2026)
- [ ] Артефакты: `logArtifact(s)` → веса `MammoeCheckpoint` в artifact store. (Q4 2026)
- [ ] Теги прогона: `setTag` / `setExperimentTag` (`git_commit`, `dataset_hash`, `seed`, `base_model`). (Q4 2026)
- [ ] Tracking URI и auth (`org.mlflow.tracking.creds`), конфиг `MAMMOE_MLFLOW_URI`. (Q4 2026)
- [ ] Julia-сторона пишет прогоны в тот же tracking через REST (`HTTP.jl` + `JSON3.jl`). (Q1 2027)
- [ ] Регистрация модели (Ops): `registered-models/create` + `model-versions/create` — в Java-клиенте этих методов нет, зовём REST (OkHttp/Jackson). (Q1 2027)
- [ ] Ops: стадии версии `None|Staging|Production|Archived` — `model-versions/transition-stage`. (Q1 2027)
- [ ] Ops: алиасы версий (`champion`/`challenger`) — `registered-models/set-alias`. (Q1 2027)
- [ ] Чтение реестра клиентом: `getRegisteredModel`, `getModelVersion`, `getLatestVersions(name, stages)`, `searchModelVersions`. (Q1 2027)
- [ ] Доставка весов: `getModelVersionDownloadUri`, `downloadModelVersion`, `downloadLatestModelVersion(name, stage)`. (Q1 2027)
- [ ] Lineage: run → model version → окружение. (Q3 2027)

## Context & Code understanding

- [ ] `ContextEngine` — чанкинг репозитория (Kotlin). (Q2 2027)
- [ ] `RepoIndex` — AST (JavaParser/tree-sitter), символы, граф зависимостей. (Q2 2027)
- [ ] RAG по репозиторию с цитированием файлов/строк. (Q2 2027)
- [ ] Универсальный QA «любой контекст» (код+документы+изображения). (Q2 2027)
- [ ] Гибридный поиск: свой BM25 + свой векторный индекс (HNSW, свой код). (Q2 2027)
- [ ] RU/EN: свой токенизатор/лемматизатор + правила (без `opennlp`). (Q2 2027)

## Memory & Retrieval

- [ ] Working memory: `ContextFrame` в рамках запроса. (Q4 2026)
- [ ] Episodic memory: Redis (`Lettuce`/`Jedis`). (Q1 2027)
- [ ] Semantic memory: свой HNSW-индекс (своя реализация). (Q1 2027)
- [ ] TTL/ретенция + PII-скраб (`NER.kt`). (Q1 2027)
- [ ] Кэш инференса: `Caffeine`. (Q1 2027)
- [ ] Миграция на Qdrant при росте. (Q3 2027)

## Безопасность

- [ ] Секреты вне git (`External Secrets`/`Vault`). (Q4 2026)
- [ ] Sandbox для исполнения недоверенного кода (3 уровня). (Q1 2027)
- [ ] Подпись артефактов (cosign/Ed25519), проверка хэшей весов. (Q1 2027)
- [ ] SBOM (CycloneDX/Syft) в релизном пайплайне. (Q1 2027)
- [ ] `dependencyCheck.failBuildOnCVSS` 8.0 → 7.0. (Q4 2026)
- [ ] Scopes + RBAC-маппинг + audit-лог. (Q1 2027)
- [ ] SLSA уровень 3. (Q3 2027)

## Build, Release & Infra

- [ ] `buildBridge` Exec-таск → `bridge.dll` в артефакт. (Q1 2027)
- [ ] CI: build + test + dependency-check + сборка моста. (Q4 2026)
- [ ] CI: прогон Julia-тестов (`Trainer.jl`, `Trainer`/GAN smoke). (Q1 2027)
- [ ] Dockerfile (Windows-контейнер): Julia runtime + JVM + `bridge.dll` + ROCm/HIP SDK. (Q1 2027)
- [ ] IaC: Terraform/OpenTofu. (Q2 2027)
- [ ] GitOps: Argo CD + Helm. (Q2 2027)
- [ ] Prometheus + Grafana + Loki. (Q2 2027)
- [ ] Автообновление на подписанный манифест (переписать `AppUpdater.kt`). (Q4 2027)
- [ ] `gradle/libs.versions.toml` — единый каталог версий. (Q4 2026)

## Documentation

- [ ] `docs/contracts/`: expert-v1, moa-v1, mcp-tools-v1, viz-protocol-v1. (Q1 2027)
- [ ] Model cards на каждого эксперта. (Q2 2027)
- [ ] Runbook: инциденты, откат модели, ротация ключей. (Q2 2027)
- [ ] README SDK/CLI с примерами. (Q4 2027)

## Infrastructure & GPU

### Dev / test (Windows)

- [ ] Dev: 1–2× AMD Radeon 7700S, Windows 11 + ROCm/HIP SDK — сборка `bridge.dll` (MSVC), обучение и инференс на GPU. (Q4 2026)
- [ ] Тулчейн: Windows 11 + JDK 25 + Julia 1.12.7 + MSVC + ROCm/HIP SDK (скрипт setup). (Q4 2026)
- [ ] Прогон моста и Julia-тестов на Windows (self-hosted runner). (Q1 2027)

### Prod (Kubernetes, Windows-узлы)

- [ ] k8s-кластер с Windows worker-нодами (Windows-контейнеры) + ROCm/HIP SDK в образе. (Q1 2027)
- [ ] Node-pool инференса: AMD Radeon Pro W7900 (48 ГБ) / Instinct MI210 (64 ГБ HBM2e). (Q1 2027)
- [ ] Node-pool обучения: AMD Instinct MI250X (128 ГБ) / MI300X (192 ГБ HBM3). (Q2 2027)
- [ ] Хранилище артефактов: MLflow artifact store + MinIO/S3. (Q1 2027)
- [ ] Отказоустойчивость GPU-пула: реплики на GPU-нодах, без CPU-деградации в prod. (Q1 2027)

## Differentiation

- [ ] **Единая архитектура MOA+MOE** вместо набора разрозненных моделей.
- [ ] **MLflow (JVM)**: официальный `org.mlflow:mlflow-client` + REST для регистрации моделей/переходов стадий (стадии/алиасы `champion/challenger`, lineage).
- [ ] **5D-модель + живая визуализация** (Plots) как часть продукта, а не отдельный инструмент.
- [ ] SDK (с первого дня): Создать ядро (Kotlin/TS), которое поддерживает оба протокола. Это позволит IDE подключаться к нашему движку без переписывания логики.
- [ ] ACP (Agent Client Protocol): Реализовать нативный Agent Host (через JSON-RPC по stdio). Это даст глубокую, «родную» интеграцию с Zed, OpenCode и JetBrains (там, где ACP поддерживается на уровне ядра).
- [ ] MCP (Model Context Protocol): Реализовать MCP-сервер для тех IDE, где нет нативного ACP-хоста. Это закроет интеграцию с Claude Code, Cursor, VS Code Copilot и Windsurf.

## Budget & unit economics (ориентир)

| Статья / мес         | Q4'26   | Q1'27   | Q2'27    | Q3'27    | Q4'27    |
| ---------------------| --------| --------| ---------| ---------| ---------|
| Команда              | 35k     | 65k     | 95k      | 115k     | 115k     |
| GPU-облако           | 2k      | 5k      | 12k      | 20k      | 20k      |
| Инфра (k8s, БД, S3)  | 1k      | 2k      | 4k       | 6k       | 6k       |
| Данные и синтетика   | 1k      | 2k      | 3k       | 3k       | 3k       |
| Инструменты/лицензии | 1k      | 2k      | 2k       | 3k       | 3k       |
| **Итого**            | **40k** | **76k** | **116k** | **147k** | **147k** |

## KPIs

| Метрика             | Q1'27 | Q2'27 | Q3'27 | Q4'27 |
| --------------------| ------| ------| ------| ------|
| Routing accuracy    | 0.75  | 0.85  | 0.90  | 0.92  |
| Latency p95 (текст) | 4 c   | 2.5 c | 2 c   | 1.5 c |
| Экспертов в prod    | 8     | 12    | 15    | 17    |
| Vision F1           | 0.85  | 0.90  | 0.92  | 0.93  |
| cost / 1k запросов  | $1.5  | $1.0  | $0.8  | $0.6  |
| WAU                 | 100   | 500   | 2000  | 5000  |
| uptime              | 99.0% | 99.5% | 99.9% | 99.9% |

## Use of funds (12 мес, примерно)

- R&D (ядро + мост + модели) — 55%.
- Инфраструктура и GPU — 20%.
- Security/Compliance — 10%.
- GTM (SDK/CLI/IDE, демо, документация) — 15%.
