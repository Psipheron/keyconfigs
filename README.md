# KeyConfigs

A Fabric mod for Minecraft that does two related jobs: it manages your keybinds (search, conflict
detection, rebinding) and it lets you save multiple keybind layouts — PvP, building, survival,
whatever — and switch between them on the fly. Everything works through the game's `Options`
KeyMapping registry, so it covers vanilla keys and every other mod's keybinds too, not just its own.

## Features

### Keybind Manager (default key: **K**)

- **Fuzzy search bar** over every registered action
  - Matches action names, categories, and the key each action is bound to
  - Type `k` and you get every action currently bound to K (one or many)
  - Type `tilde` or `backtick` and you get whatever is bound to `` ` ``
  - Type `esc` for Escape, `lshift` for Left Shift, `lmb` for left mouse, and so on
  - Typo-tolerant: `sprnt` still finds "Sprint" — matching falls back through exact →
    prefix → word-prefix → substring → subsequence → Levenshtein distance
- **Conflict display** — a "Conflicts" section at the top groups every key that is bound to more than
  one action, lists the actions under each key, highlights them in red, and shows a live count in the
  header. A **Conflicts only** checkbox filters the whole list down to just those.
- **Rebind in place** — left-click a key box to capture a new key or mouse button, right-click to
  reset that action to its default. Changes write straight to `options.txt`.

### Profiles

- Save your current keybinds as a named profile
- Switch profiles instantly from the profile screen (reachable from the Keybind Manager footer)
- Rename, duplicate-capture, or delete profiles (deleting asks for confirmation first)
- An optional "cycle to next profile" keybind (unbound by default — set it in Controls)
- Profiles are stored as plain JSON under `config/keyconfigs/profiles/`, so they're easy to back up
  or share
- Applying a profile writes straight to `options.txt`, so the vanilla Controls screen always
  reflects the active profile

## Requirements

- Minecraft 26.3 (Fabric)
- Fabric Loader ≥ 0.19.3
- Fabric API
- Java ≥ 25

## Usage

1. Drop the jar into your `mods` folder alongside Fabric API.
2. Launch the game and join a world.
3. Press **K** to open the Keybind Manager.
4. Type in the search box to find an action or everything bound to a key.
5. Left-click a key box to rebind it, right-click to reset it to default.
6. Click **Profiles...** to snapshot or switch keybind layouts.

Rebinding also works the normal way through the vanilla Controls screen; the manager just makes it
faster to find what you're looking for and to spot collisions.

## Building from source

```
./gradlew build
```

The output jar is written to `build/libs/`.

## License

MIT — see [LICENSE](LICENSE).
