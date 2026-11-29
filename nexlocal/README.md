# nexlocal

A Wii U game server for the local network, for Wii U Local Online: a game's own online mode (Mario Kart 8's
Worldwide, Regional and Friends) between NX Redux devices on the same Wi-Fi, with no account and no internet.
Plain Kotlin on the JVM (java.net only).

- **In the app** (`androidApp/.../runner/WiiuLocalOnline.kt`): with Local Online on, nothing runs until the game goes
  online; then the devices on the Wi-Fi elect the one that serves (`LocalOnline`) and the others play on it. Cemu
  (`cores/patches/cemu/0007-local-online.patch`) reaches it through `nx_local_online.txt` in its folder.
- **On a computer**, for testing without the app's election:
  `./gradlew :nexlocal:run --args="<this machine's LAN address>"`, then put
  `host=<that address>`, `port=60000` and `pid=<a number unique per device>` in each phone's
  `files/system/Cemu/nx_local_online.txt` (through `run-as`).

What it answers:

| Part | Where |
| --- | --- |
| Login (authentication and secure servers, PRUDP V1, NEX 3.5), matchmaking, NAT traversal, rankings accepted | `GameServer`, `Matchmaking` |
| The NAT check (nncs1, nncs2 at a second, made-up address Cemu translates) | `NatCheck` |
| The friends server (PRUDP V0): everyone online is everyone's friend, presence, joining a friend's room | `FriendsServer` |
| Which device serves: announcements on UDP 60098, the election, a server stopping unused | `LocalOnline` |

Only Mario Kart 8 is answered for now (`GameServerConfig.forTitle`): another game gets "no server". A game needs its
game server's access key, and any calls of its own this server does not answer yet.

Tests: `./gradlew :nexlocal:test`. Device test: `tools/device-tests/wiiu_local_online.sh`.
