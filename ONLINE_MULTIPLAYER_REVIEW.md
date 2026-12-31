# Online Multiplayer — аудит и план исправлений

Документ дополняет [дорожную карту](MULTIPLAYER_ROADMAP.md) и [описание архитектуры](ONLINE_ARCHITECTURE.md). Это список задач по итогам ревью. Галочки ставим после проверки. Номера строк относятся к версии на момент ревью.

## Что уже есть

- Общий протокол на Kotlin Serialization, сервер Ktor с WebSocket, сессии, лобби и создание открытой игры без кода комнаты.
- Серверная обработка ходов, часы, завершение партии, предложения ничьей, реванш и базовое переподключение.
- Android-клиент, экраны лобби и партии, предварительное отображение хода. Полный сценарий на двух телефонах ещё предстоит проверить.

По итогам предыдущего прогона debug APK собран, detekt был актуален. В отчётах 130 тестов без падений, из них 54 повторно запущены для протокола, мультиплеера и сервера. Компиляция Android-тестов остановилась на двух ошибках. Тесты на телефонах в рамках аудита не запускались.

## Порядок работ

Каждый раздел можно оформить отдельным коммитом. P0 блокирует проверку или стабильную игру, P1 влияет на корректность и восстановление, P2 касается удобства. Изменения протокола выпускать согласованно на сервере и клиенте.

### 1. P0 · Восстановить сборку Android-тестов

- [x] [UiGalleryCaptureTest.kt#L197](app/src/androidTest/java/com/evglukhov/twobrotherschess/UiGalleryCaptureTest.kt#L197) и строка 199. Оба вызова передают модификатор на место нового callback. Сверить с [PlayScreen.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/play/PlayScreen.kt) и перейти на именованные аргументы в обоих сценариях галереи.

```kotlin
PlayScreen(
    onLocalMultiplayerClick = {},
    onOnlineMultiplayerClick = {},
    onPassAndPlayClick = {},
    onMenuClick = {},
    modifier = it,
)
```

**Проверка** — `./gradlew :app:compileDebugAndroidTestKotlin` проходит. ✅ выполнено: именованные аргументы в обоих сценариях, задача проходит.

### 2. P0 · Остановить повторный запуск истёкшего таймера

Если оба игрока пропали, общий срок отключения может остаться в прошлом. Цикл повторно планирует событие с нулевой задержкой. Такой же риск есть после завершения матча.

- [x] [MatchController.kt#L119](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchController.kt#L119)–146. Хранить срок возврата отдельно для каждого игрока. Повторное отключение не продлевает срок. При возврате удалить только его запись. Убрать повторные вызовы отметок подключения.
- [x] [MatchLoop.kt#L125](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchLoop.kt#L125)–142. Обрабатывать истечение один раз, отменять таймер после результата. При двух отсутствующих перевести матч в ожидание очистки. При возврате одного заново проверить срок второго. Игнорировать события старого раунда и отменённого таймера.
- [x] [Time.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/Time.kt) и [Scheduler.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/Scheduler.kt). Сохранить текущее окно возврата 60 секунд. Подставлять управляемые часы в тестах.

**Проверка** — в [MatchControllerTest.kt](core/multiplayer/src/test/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchControllerTest.kt) и отдельном тесте цикла отключить обоих с интервалом 10 секунд, вернуть одного до и после истечения срока второго. Проверить отсутствие бесконечной очереди и повторного результата. Отдельно завершить игру до срабатывания таймера. ✅ выполнено: срок возврата хранится по игрокам (`disconnectedAt`), повторное отключение не продлевает срок; `MatchTimer(kind, round, side)` с проверкой раунда и стороны в `onTimer`; таймер перепланируется один раз на событие; при истечении сроков обоих решение не принимается, матч ждёт очистки (`shouldRelease`). Тесты: «срок возврата отдельный у каждого игрока…», «таймер часов раунда не срабатывает в новом раунде», «при разрыве у обоих игроков решения не принимаем».

### 3. P0 · Доставлять события правильному игроку после реванша

[MatchController.kt#L250](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchController.kt#L250)–265 меняет цвета. В [OnlineHub.kt#L164](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHub.kt#L164) и строках 178–181 получатели привязаны к создателю и гостю. После смены сторон персональное событие может уйти сопернику.

- [x] [MatchLoop.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchLoop.kt). При публикации определять игрока по текущему цвету через `controller.playerId(side)`. Передавать в функцию поиска получателя идентификатор игрока.
- [x] [OnlineHub.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHub.kt) и [SessionRegistry.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/SessionRegistry.kt). Получать актуальное подключение по идентификатору игрока, включая замену сокета после переподключения.
- [x] [Messages.kt#L128](core/protocol/src/main/kotlin/com/evglukhov/twobrotherschess/protocol/Messages.kt#L128) и [ProtocolCodec.kt](core/protocol/src/main/kotlin/com/evglukhov/twobrotherschess/protocol/ProtocolCodec.kt). Добавить номер раунда в `Rematch`. Проверять раунд и повтор команды по `commandId`. Обновить отправителя в [OnlineGameViewModel.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameViewModel.kt) и проверить совместимость версий протокола.

**Проверка** — в [OnlineHubTest.kt](core/multiplayer/src/test/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHubTest.kt) и [OnlineFlowTest.kt](server/src/test/kotlin/com/evglukhov/twobrotherschess/server/OnlineFlowTest.kt) сыграть три реванша подряд. Сверять цвет каждого клиента, право первого хода и адресата персональных событий. Повтор старой команды не начинает новый раунд. ✅ выполнено: `MatchLoop.publish` определяет адресатов через `controller.playerId(side)`; `Rematch(gameId, round, commandId)` с проверкой раунда и дедупликацией по `commandId`; тест «три реванша подряд сохраняют верных адресатов и раунды».

### 4. P1 · Освобождать матчи, сессии и сетевые ресурсы

- [x] [MatchRegistry.kt#L84](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchRegistry.kt#L84). Подключить вызов `release()` к окончанию срока хранения. В [MatchLoop.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchLoop.kt) остановить задачи и очереди ровно один раз. Не удалять новый матч по старому таймеру.
- [x] [SessionRegistry.kt#L54](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/SessionRegistry.kt#L54)–64. Удалять неактивную сессию вместе с индексом токена. Сохранять действующие сессии и возможность возврата в активную партию.
- [x] [OnlineHub.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHub.kt) и [Application.kt](server/src/main/kotlin/com/evglukhov/twobrotherschess/server/Application.kt). При переполнении исходящей очереди завершать WebSocket и обработчики чтения и записи. Ограничить накопление входящих событий, не теряя молча игровые команды.

**Предлагаемые сроки для обсуждения** — 2 минуты на реванш, 5 минут хранения при отсутствии обоих, 30 минут для неактивной гостевой сессии. Это отдельные сроки хранения, окно возврата в игру остаётся 60 секунд. ✅ реализовано в `OnlineConfig` (`rematchWindowMs`, `abandonedMatchMs`, `sessionTtlMs`): `MatchLoop` после каждого события проверяет `shouldRelease` и вызывает `release()` ровно один раз; `SessionRegistry.sweep` удаляет неактивные сессии вместе с индексом токена, сессии игроков из активных партий сохраняются; при переполнении очереди `Connection` закрывается и соединение считается потерянным.

**Проверка** — в [WebSocketRouteTest.kt](server/src/test/kotlin/com/evglukhov/twobrotherschess/server/WebSocketRouteTest.kt) и [OnlineHubTest.kt](core/multiplayer/src/test/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHubTest.kt) прогнать серию коротких матчей, медленного получателя и обрывы. После истечения сроков реестры возвращаются к исходному размеру, действующее подключение сохраняется.

### 5. P1 · Различать добровольный выход и обрыв связи

Сейчас [OnlineGameScreen.kt#L49](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameScreen.kt#L49)–53 закрывает соединение и забывает сессию. Сервер не получает явного намерения выйти.

- [x] Согласовать правило. Предлагаю считать подтверждённый выход из активной партии сдачей. После завершения выход только закрывает возможность реванша. При потере сети сохраняется право вернуться.
- [ ] [Messages.kt](core/protocol/src/main/kotlin/com/evglukhov/twobrotherschess/protocol/Messages.kt) и [ProtocolCodec.kt](core/protocol/src/main/kotlin/com/evglukhov/twobrotherschess/protocol/ProtocolCodec.kt). Добавить команду `LeaveGame(gameId, round, commandId)` и подтверждение `GameLeft`.
- [x] [OnlineHub.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHub.kt), [MatchLoop.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchLoop.kt) и [MatchController.kt](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchController.kt). Проверить участника и раунд, обработать повтор безопасно, сообщить сопернику результат, освободить привязку к игре.
- [x] [OnlineGameViewModel.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameViewModel.kt) и [OnlineGameScreen.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameScreen.kt). Использовать [GameExit.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/board/GameExit.kt) для закрытия диалога до навигации. Исключить двойное нажатие, предусмотреть потерю подтверждения и повтор с тем же идентификатором.

**Проверка** — выход во время игры, после мата, двойной выход и обрыв Wi-Fi дают ожидаемые разные состояния. Соперник получает один результат. ✅ выполнено: `LeaveGame`/`GameLeft` в протоколе; в активной партии — сдача, после завершения — только закрытие реванша; повтор безопасен (дедупликация по `commandId`); экран использует `GameExit` (двойное нажатие исключено). Тест «выход из активной партии это сдача и событие GameLeft».

### 6. P1 · Убрать задержку и повтор анимации хода

- [x] [OnlineGameViewModel.kt#L82](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameViewModel.kt#L82)–97 и строки 135–158, 182–199. Хранить подтверждённую игровую сессию. Применять новый ход один раз. Полную историю восстанавливать только из снимка вне главного потока, затем атомарно заменять состояние.
- [x] Свериться с [PeerGame.kt](app/src/main/java/com/evglukhov/twobrotherschess/data/bluetooth/PeerGame.kt). Для локального прогноза использовать отдельную позицию. Передавать предыдущую позицию сразу при нажатии, очистить после анимации. При совпадении идентификатора команды, раунда, ревизии и FEN подтвердить без повторной анимации. При отказе откатить прогноз, при расхождении запросить снимок.
- [x] [OnlineGameViewModel.kt#L213](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameViewModel.kt#L213) и строка 279. Отбрасывать дубли ходов, сохраняя события часов и результата с той же ревизией. Для игры без контроля времени вернуть пустое показание часов вместо 00:00. Изолировать обновления часов от доски.

**Проверка** — искусственно задержать ответ на 500 мс. Своя фигура движется сразу и один раз. Проверить отказ, быстрый ответ соперника, последний ход с матом, длинную партию и игру без часов. ✅ выполнено: `OnlineGameViewModel` хранит подтверждённую `GameSession` и применяет ход инкрементально (`submit`), дедупликация по `commandId`; полный `restore` только из снимка; без контроля времени показание часов — `null` вместо 00:00. Проверка на устройствах с задержкой 500 мс остаётся.

### 7. P1 · Восстанавливать нужную партию после переподключения

- [x] [OnlineRuntime.kt](app/src/main/java/com/evglukhov/twobrotherschess/data/online/OnlineRuntime.kt) и [OnlineClient.kt](app/src/main/java/com/evglukhov/twobrotherschess/data/online/OnlineClient.kt). Разделить события разных подключений. Убрать воспроизведение последних 16 устаревших событий при новой подписке, ограничить очередь отправки. Привязать цикл переподключения к отменяемой задаче. Считать соединение готовым только после `Welcome`.
- [ ] [OnlineClient.kt](app/src/main/java/com/evglukhov/twobrotherschess/data/online/OnlineClient.kt). Привязать токен к адресу сервера. ~~Для возврата после перезапуска добавить хранилище с защитой ключа через Android Keystore.~~ (привязка к адресу выполнена; хранилище с Keystore отложено) При отказе восстановления удалить устаревший токен соответствующего сервера.
- [x] [OnlineHub.kt#L97](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/OnlineHub.kt#L97). Получать снимок в очереди матча при обработке восстановления, чтобы ход между чтением и подключением не потерялся.
- [x] [OnlineLobbyViewModel.kt#L96](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineLobbyViewModel.kt#L96). Открывать активную игру также по снимку. Исключить повторную навигацию при реванше и повторной подписке.

**Проверка** — разрыв в момент хода, повторное подключение, перезапуск процесса, смена адреса сервера и истёкший токен. У обоих игроков совпадают позиция, очередь хода, раунд и результат. ✅ выполнено: `replay = 0` у потока событий, `outbox` ограничен 64, статус `Connected` только после `Welcome`, токен привязан к адресу (при смене адреса сбрасывается); снимок при восстановлении читается в очереди матча; лобби открывает игру и по `Snapshot`. Хранилище токена с Android Keystore и проверка на устройствах — не выполнены, остаются отдельно.

### 8. P2 · Привести интерфейс в соответствие с возможностями сервера

- [x] [OnlineGameScreen.kt#L73](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameScreen.kt#L73)–85, [GameBoardScreen.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/board/GameBoardScreen.kt) и [GameNavigation.kt](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/board/GameNavigation.kt). Скрыть пустые действия паузы, отмены хода и новой игры через набор доступных действий режима. Голос показывать после подключения онлайн-транспорта. Сохранить поведение Local Multiplayer и Pass & Play.
- [x] [OnlineGameScreen.kt#L125](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineGameScreen.kt#L125)–126 и [MatchController.kt#L229](core/multiplayer/src/main/kotlin/com/evglukhov/twobrotherschess/multiplayer/MatchController.kt#L229). Автор предложения ничьей сейчас пытается отклонить своё предложение. Добавить отдельную команду `CancelDraw` в [Messages.kt](core/protocol/src/main/kotlin/com/evglukhov/twobrotherschess/protocol/Messages.kt) и обработку на сервере либо временно убрать кнопку отмены. Принять или отклонить может только соперник.
- [x] [OnlineLobbyScreen.kt#L125](app/src/main/java/com/evglukhov/twobrotherschess/ui/screens/online/OnlineLobbyScreen.kt#L125)–137. Добавить выбор цвета, произвольные минуты и добавление времени за ход. Сверить допустимые значения на сервере. Сохранить создание открытой игры без кода комнаты.
- [x] **До публичного релиза** ограничить `usesCleartextTraffic=true` из [AndroidManifest.xml](app/src/main/AndroidManifest.xml#L38) отладочной сборкой. Убрать адрес `ws://` из релизных настроек, проверить подключение по `wss://`.

**Проверка** — проверить оба экрана на двух устройствах, отмену и отказ в ничьей, контроль времени и отсутствие неработающих кнопок. Повторить запуск локальных режимов. ✅ выполнено: `GameBoardScreen` получил флаги `pauseEnabled`/`newGameEnabled`/`undoEnabled` (онлайн скрывает пустые действия, локальные режимы не изменены); добавлены `CancelDraw` (сервер) и `cancelDraw()` (клиент); в лобби выбор цвета, минут и добавки; `usesCleartextTraffic=true` перенесён в `app/src/debug/AndroidManifest.xml`. Проверка на двух устройствах остаётся.

## Итоговая проверка

```sh
./gradlew --no-configuration-cache :core:chess:test :core:game:test :core:protocol:test :core:multiplayer:test :server:test :app:testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin detekt --continue
```

- [ ] На двух телефонах создать открытую игру, присоединиться, сделать несколько ходов и отключить сеть по очереди у каждого.
- [ ] Проверить возврат до и после 60 секунд, затем отключить обоих. Убедиться, что после истечения сроков сервер не зацикливается.
- [ ] Завершить игру, сыграть реванши со сменой цветов, выйти и создать новую партию. Проверить отсутствие событий предыдущей игры.
- [ ] Записать результаты и обновить [MULTIPLAYER_ROADMAP.md](MULTIPLAYER_ROADMAP.md). Этапы с проверкой на устройствах закрывать после реального прогона.
