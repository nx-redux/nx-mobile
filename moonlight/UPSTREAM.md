# Upstream

Vendored from [moonlight-stream/moonlight-android](https://github.com/moonlight-stream/moonlight-android) at
`b48494cb96bff23d8886c4775cc4f39a1075495d` (version 12.2), GPL-3.0 (`LICENSE.txt`). Its `moonlight-common-c` submodule
(with `enet` and `nanors`) is checked in at `874ac9548f1bd6f095ef2b435c42cdde460e7821`.

What differs from upstream:

- Its screens are removed: `PcView`, `AppView`, `StreamSettings`, `AddComputerManually`, the grid adapters and asset
  loaders, the preference widgets, the launcher shortcuts and the Android TV channel. NX Redux's menu is the interface
  (`androidApp/.../moonlight`); `Game`, the stream, is the one activity kept.
- Built for `arm64-v8a` only, as NX Redux Mobile is. The rooted `evdev_reader` flavor is not built.
- `ServerHelper` no longer builds shortcut intents.
