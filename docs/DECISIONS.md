# Принятые решения и допущения

## Архитектура
- **Клиентский API отделён от общего.** `InventoryPage`/`PagePanel` ссылаются на клиентские классы, поэтому лежат в `api.client` и
  регистрируются только на клиенте. Серверу нужно лишь «id страницы -> MenuProvider» (`RegisterPageMenusEvent`). Это отличие от
  предложенного единого интерфейса: иначе common-код тянул бы клиентские типы.
- `supports(screen)` оставлен как предложено. Для «своих» экранов SCREEN-страниц список страниц считается на пробном
  `InventoryScreen` (создаётся один раз, не инициализируется и не рисуется).
- События регистрации (страницы, статы, меню) вызываются **лениво** при первом использовании через `ModLoader.postEvent`.
- Один постоянный `PanelHost` на экран делегирует текущей панели: слушателей экрана можно добавлять только в `Init.Post`, а панель
  меняется при переключении.
- Ванильная кнопка: `ImageButton` 20x18 (предпочтительно точный класс), удаляется из слушателей, но ей вызывается `onPress()`;
  позиция нашей кнопки каждый кадр = `guiLeft + dx` и `y` ванильной. Приоритет `Init.Post` = LOW. Определение по спрайту отвергнуто
  (нужен AT на приватное поле, которое не проверить).
- Клавиатура: `ScreenEvent.KeyPressed.Pre/CharacterTyped.Pre` с отменой, пока панель забирает ввод (не зависит от фокуса экрана).
- Состояние (`PageState`): активная страница, «открыто», запомненная SCREEN-страница; сбрасывается при выходе из мира.
  Между запусками игры **не сохраняется** (опция из ТЗ пропущена как необязательная).
- Открытое состояние переносится при ПКМ-переключении (открытая панель остаётся открытой на новой странице). Для «Рецептов»
  источник истины - ванильная книга; её сохранённая настройка меняется при переключениях (ваниль сама шлёт пакет настроек).
- Режим `Recipes` + `kind()==PANEL`: страница «Рецепты» - особый случай ядра (панели нет, переключается ванильная книга).

## Смена меню (SCREEN)
Сервер: снять `carried` -> `doCloseContainer()` без пакета закрытия (иначе клиент делает `setScreen(null)` и курсор прыгает в центр) ->
`inventoryMenu.removed()` (возвращает предметы сетки крафта игроку) -> `openMenu` с обёрткой, кладущей `carried` в новое меню до
`initMenu` -> `inventoryMenu.sendAllDataToRemote()` (клиентский `inventoryMenu` с id 0 не должен остаться со старой сеткой).
Назад в инвентарь: клиент сам ставит `containerMenu = inventoryMenu`, переносит курсор и делает `setScreen(new InventoryScreen)` без
промежуточного null; сервер синхронно возвращает курсор в `inventoryMenu`.
Валидация: игрок жив, не креатив/спектатор, текущее меню - `inventoryMenu` или меню страницы, открытое нами; страница известна;
фабрика не вернула null. Закрытие меню страницы клавишей E/Esc работает по-ванильному (курсор возвращается в инвентарь).
- **E и «последняя страница»**: открывается обычный инвентарь, затем отправляется запрос; кадр инвентаря скрывается до 1.5 с.
  Отказ сервера оставляет игрока в обычном инвентаре (не залипает). Так надёжнее, чем отменять открытие экрана.
- Встроенных feature-страниц, кроме "Recipes", в этом моде нет. Статистика игрока и экран "Инвентарь без крафта" вынесены в отдельные моды, использующие API.

# Не проверено без запуска игры
Проверь **в первую очередь**:
1. Компиляция вообще (нет jar'ов): имена методов ниже писались по памяти.
2. Gradle: версия `net.neoforged.moddev` (2.0.78), `neo_version` (21.1.172), `accessTransformers.from(...)` vs `.add(...)`.
3. `ModLoader.postEvent` (статический, для кастомных событий шины мода); `@EventBusSubscriber` (MOD bus определяется автоматически для IModBusEvent);
   `@Mod(dist = Dist.CLIENT)` второй точкой входа; `PacketDistributor.sendToServer`; `registrar("1").playToServer`.
4. `ServerPlayer.doCloseContainer()` публичный; `MenuProvider.shouldTriggerClientSideContainerClosingOnOpen()` (метод без @Override,
   компилируется в любом случае, но эффект зависит от версии); `AbstractContainerMenu.removed/sendAllDataToRemote/setCarried`.
5. Поведение: клиент обрабатывает `ClientboundContainerSetContentPacket` с id 0 даже когда открыт другой экран (на этом держится
   синхронизация сетки крафта); курсор не прыгает при `setScreen` экран->экран; ванильная `removed()` инвентаря возвращает сетку крафта.
6. Ванильные имена: спрайты `recipe_book/button(_highlighted)`, `recipe_book/slot_craftable`, `recipe_book/page_*`, `hud/heart/container|full|absorbing_full`,
   `hud/armor_full|half`, `textures/entity/experience_orb.png` (область 0,0,16,16 в 64x64), `textures/gui/recipe_book.png` (x=1,y=1,147x166),
   `textures/gui/container/inventory.png`; `RecipeBookComponent.RECIPE_BUTTON_SPRITES` намеренно НЕ используется.
7. Методы: `Screen.getTooltipFromItem`, `ScreenEvent.Init.Post#addListener/removeListener/getListenersList`, `Button.onPress()`,
   `AbstractWidget#clicked/playDownSound`, `GuiGraphics.blit(...)` с 9 и 11 аргументами, `enableScissor`, `renderComponentTooltip`,
   `InventoryScreen.renderEntityInInventoryFollowsMouse` (сигнатура как в прототипе), `EquipmentSlot.Type.HUMANOID_ARMOR`,
   `Player.getEquipmentSlotForItem`, `ItemStack.canEquip`, `EnchantmentHelper.has(..., PREVENT_ARMOR_CHANGE)`,
   `PlayerEvent.PlayerLoggedOutEvent`, `ScreenEvent.CharacterTyped.Pre#getCodePoint`, `StreamCodec.composite`.
8. Поведение с чужими модами, переставляющими ванильную кнопку; narrow-режим (<379) с открытой панелью и кнопкой поверх неё.
9. Иконки страниц сторонних модов — ответственность самих модов; API только отображает их.
Не использовалась (и не нужна): `Button.onPress` по `instanceof` для идентификации спрайта; `DictionaryHooks`-подход с `ImageButton.class::isInstance` для первого попавшегося.
Исправлено относительно прототипа: сдвиг применяется после каждого init; тултипы отложены; список детей заменяется;
фокус проверяется; общий код не импортирует клиентские классы.
