# AGENTS.md

## Project
- NeoForge mod for Minecraft 1.21.1 using ModDevGradle (`net.neoforged.moddev`); Java 21 toolchain.
- Gradle wrapper checked in (`gradle/wrapper/gradle-wrapper.properties`, Gradle 9.2.1). Git repo (`tenebrosa-project/book-ui-api`) with `.github/workflows/build.yml`.

## Commands
- Build: `./gradlew build`
- Run client/server: `./gradlew runClient` / `./gradlew runServer` (`runServer` passes `--nogui`)
- Game tests: `./gradlew runGameTestServer` (`neoforge.enabledGameTestNamespaces=<mod_id>`)
- Data generation: `./gradlew runData` (writes `src/generated/resources`, reads `src/main/resources`)
- Refresh deps / clean: `./gradlew --refresh-dependencies`, `./gradlew clean`
- Publish local Maven: `./gradlew publish` (outputs to `file://<projectDir>/repo`)

## Key layout & wiring
- `gradle.properties` is source of truth for mod identity/versions: `mod_id`, `mod_name`, `mod_license`, `mod_version`, `mod_group_id`, `mod_authors`, `mod_description`, Minecraft/NeoForge/parchment versions.
- `build.gradle` generates `neoforge.mods.toml` from `src/main/templates/META-INF/neoforge.mods.toml` via `generateModMetadata` (ProcessResources + property expansion). Generated metadata is added to main resources and wired as `neoForge.ideSyncTask`.
- Access transformer: `src/main/resources/META-INF/accesstransformer.cfg` (currently exposes `AbstractContainerScreen.leftPos` for panel shift); enabled in `build.gradle` and declared in `neoforge.mods.toml`.
- Entry points: `src/main/java/ru/b4lmor/bookapi/BookUIAPI.java` (`@Mod`, common/client+server init) and `BookUIAPIClient.java` (`@Mod(..., dist = Dist.CLIENT)`, client config registration). Keep `BookUIAPI.MODID` aligned with `gradle.properties` `mod_id`.
- API split: client-only API under `ru.b4lmor.bookapi.api.client.*` (pages/panels/widgets); common/server-facing registration/events in `ru.b4lmor.bookapi.api` and `internal.net/server`. Do not import `api.client.*` from common code.
- Mixin config: `src/main/resources/bookuiapi.mixins.json` (package `ru.b4lmor.bookapi.mixin`, `JAVA_21`, no mixins registered yet). `neoforge.mods.toml` declares `[[mixins]] config="${mod_id}.mixins.json"`.

## Gotchas
- This mod is API-only UI infrastructure. Built-in feature pages (player statistics, no-crafting inventory page) were moved out to separate mods.
- All user and developer documentation lives in `README.md` (standard structure) and `CHANGELOG.md`; separate documentation files (`docs/*.md`, etc.) are forbidden. See root `AGENTS.md` for the workspace standard.
- When changing mod identity, update `gradle.properties` and keep consistent: `BookUIAPI.MODID`, Java package/group, resource namespaces (`assets/bookuiapi`, lang keys, textures), mixin config name/package, and template refs.
- Client config is small: `disableRecipeBook=false` and `rememberLastPage=true` by default. Existing `config/bookuiapi-client.toml` keeps old values; delete it or manually edit when defaults change.
- Project license is MIT (`LICENSE`); `mod_license` in `gradle.properties` should stay aligned.
