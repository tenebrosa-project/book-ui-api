# Book UI API

NeoForge 1.21.1 library mod that turns the vanilla recipe book button into a page switcher.  
LMB toggles the active page, RMB/Shift+RMB cycles pages. The vanilla recipe book remains available by default; other mods can add pages through the API.

Project vision: [`docs/VISION.md`](docs/VISION.md). User stories and acceptance criteria: [`docs/USER_STORIES.md`](docs/USER_STORIES.md).

## Features

- **Panel pages**: render custom UI in the inventory recipe-book area.
- **Screen pages**: replace the inventory with a custom menu/screen; server registers menu providers, client registers pages/screens.
- **Extension point**: other mods register pages with `RegisterInventoryPagesEvent` (client) and `RegisterPageMenusEvent` (common/server).

## Client config

`config/bookuiapi-client.toml` (created in the game; defaults below):

```toml
disableRecipeBook = false
rememberLastPage = true
```

`disableRecipeBook` hides the vanilla recipe book page/button. `rememberLastPage` opens the last SCREEN page when E is pressed in inventory. If the config file already exists from an older version, delete it or set the new values manually — defaults are not applied over an existing file.

## Development

Requires Java 21. Gradle wrapper is included.

```bash
./gradlew build
./gradlew runClient
./gradlew runServer      # passes --nogui
./gradlew runGameTestServer
./gradlew runData         # writes src/generated/resources
./gradlew publish         # local Maven: file://<projectDir>/repo
```

## Project layout

- `gradle.properties` - source of truth for mod identity/versions (`mod_id`, versions, Maven coordinates, authors, description).
- `build.gradle` - ModDevGradle/NeoForge config; generates `neoforge.mods.toml` from `src/main/templates/META-INF/neoforge.mods.toml`.
- `src/main/java/ru/b4lmor/bookapi/` - mod code.
  - `api/client/*` - client-only page/panel/widget API.
  - `api/*`, `internal/net`, `internal/server` - common/server-facing registration and networking.
  - `internal/client/*` - client implementation.
- `src/main/resources/META-INF/accesstransformer.cfg` - AT for `AbstractContainerScreen.leftPos` (panel shift).
- `docs/DECISIONS.md`, `docs/TEST_CHECKLIST.md` - notes; verify against current code before relying on them.

## API usage (overview)

Register panel pages on the client MOD bus:

```java
@EventBusSubscriber(modid = "mymod", value = Dist.CLIENT)
public final class MyPages {
    @SubscribeEvent
    static void onRegister(RegisterInventoryPagesEvent e) {
        e.register(new MyPage());
    }
}
```

Screen pages also need a server/common menu registration via `RegisterPageMenusEvent`, and normal `RegisterMenuScreensEvent` on the client.

Full usage guide: [`docs/API.md`](docs/API.md). Design notes and gotchas: `docs/DECISIONS.md`.

## License

[MIT](LICENSE). Mojang mapping names have their own license; see [NeoForm Mojang.md](https://github.com/NeoForged/NeoForm/blob/main/Mojang.md).
