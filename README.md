# Playit.gg Minecraft Plugin

This is the official Minecraft Java Plugin for https://playit.gg. Download the latest version [here](https://github.com/playit-cloud/playit-minecraft-plugin/releases/latest/download/playit-minecraft-plugin.jar).

Not sure how to use the playit plugin? Watch our [YouTube video](https://youtu.be/QQYRdgBL-4o).

## Compatibility Matrix
Contributions welcome!

❌ = not planned

🚧 = planned

✔️ = implemented

### Server Types
| Server Type  | Playit works | Real IP works | Plugin Download                                                                                                                         |
|--------------| ------------ |---------------|-----------------------------------------------------------------------------------------------------------------------------------|
| [Spigot 1.19](https://getbukkit.org/download/spigot)  | ✔️ | ✔️ | [0.1.4](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin.jar) |
| [Spigot 1.16.5](https://getbukkit.org/download/spigot) | ✔️ | ✔️ | [0.1.4-mc1.16](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin-1.16.jar) |
| [Paper 1.19](https://papermc.io/)   | ✔️ | ✔️ | [0.1.4](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin.jar) |
| [Paper 1.8 - 1.18](https://papermc.io/legacy) | ✔️ | ❌ | [0.1.4](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin.jar) & [0.1.4-mc1.16](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin-1.16.jar)|
| [Magma 1.18](https://magmafoundation.org/) | ✔️ | ❌ | [0.1.4](https://github.com/playit-cloud/playit-minecraft-plugin/releases/download/v0.1.4/playit-minecraft-plugin.jar)
| [BungeeCord](https://www.spigotmc.org/wiki/bungeecord/) | 🚧 |   |


### Setup

1. On playit.gg, open [Link Application](https://playit.gg/account/agents/link) to get a link code. A code works once and expires after 30 minutes.
2. In the server console, or in game as an operator, run `/playit agent link <code>`.
3. Approve the agent on playit.gg within 24 hours, at the link the plugin shows.
4. Approve each tunnel on playit.gg to give it an address. The plugin shows the link for the Minecraft Java tunnel, and `/playit tunnel list` shows it for the others.

A server set up with an earlier version of the plugin stays connected. It needs no code.

### Plugins

The playit plugin detects these plugins and makes them public.

| Plugin | Tunnel | Setup |
| ------ | ------ | ----- |
| [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) | Simple Voice Chat | Automatic. Players are sent the tunnel address. Skipped when `voice_host` is set. |
| [Geyser](https://geysermc.org/) | Minecraft Bedrock (NetherNet), Playit Premium | Automatic. Geyser's `config.yml` is updated and Geyser is reloaded once no Bedrock players are online. |
| [Dynmap](https://www.spigotmc.org/resources/dynmap%C2%AE.274/) | HTTPS, Playit Premium | Create the tunnel on the website, see below. |
| [BlueMap](https://modrinth.com/plugin/bluemap) | HTTPS, Playit Premium | Create the tunnel on the website, see below. |
| [NuVotifier](https://github.com/NuVotifier/NuVotifier), [AzuVotifier](https://modrinth.com/plugin/azuvotifier) | TCP, Playit Premium | Create the tunnel on the website and select `votifier`. |
| [VotifierPlus](https://github.com/BenCodez/VotifierPlus) | TCP, Playit Premium | Create the tunnel on the website and select `votifierplus`. |
| [VoteSpeed](https://modrinth.com/plugin/votespeed) | TCP, Playit Premium | Create the tunnel on the website and select `votespeed`. |
| [JExVote](https://modrinth.com/plugin/jexvote) | TCP, Playit Premium | Create the tunnel on the website and select `jexvote`. |
| [Nova Modding Framwork](https://www.spigotmc.org/resources/nova-modding-framework-1-19-1-1-19-2.93648/) | ❌ | |

The plugin creates the Minecraft Java, Simple Voice Chat and Geyser tunnels itself, so playit.gg does not let you create tunnels of these types for its agent. If you delete one, the plugin creates a new one.

HTTPS tunnels are created on the website. [Create one](https://playit.gg/account/setup/new-tunnel) for the plugin's agent and select the plugin it is for under **Website**. A tunnel without a website selected is not used. Let's Encrypt certificates are requested and renewed by the plugin.

For voting, create a custom TCP tunnel with one port for the agent and select the plugin. Enter the tunnel's address and port on the voting sites.

### Player addresses

Plugins see the real address of players and visitors:

| Service | How |
| ------- | --- |
| Minecraft Java | Set on the connection by the plugin |
| Simple Voice Chat | Tunnel traffic is handed to its socket directly |
| Geyser, Floodgate | Set on the Geyser session before the player logs in |
| Dynmap | `X-Forwarded-For`, trusted because `127.0.0.1` is in `trusted-proxies` by default |
| VotifierPlus | PROXY protocol, once it was restarted with the `TrustedProxyIps` entry that playit adds |
| Other voting plugins | Not supported by them, each voting site has its own `127.x.x.x` address |
| BlueMap | `X-Forwarded-For`, use `%2$s` in the `format` of `webserver.conf` to log it |

Headers like `X-Forwarded-For` that visitors send themselves are removed.

### Turning tunnels off

| Command | Effect |
| ------- | ------ |
| `/playit tunnel list` | Shows the status and address of every tunnel |
| `/playit tunnel disable all` | Turns off the tunnels of all other plugins |
| `/playit tunnel disable <service>` | Turns off one: `simple-voice-chat`, `geyser`, `dynmap`, `bluemap`, `votifier`, `votifierplus`, `votespeed` or `jexvote` |
| `/playit tunnel enable <all or service>` | Turns them back on |

The same settings are in `config.yml` under `service-tunnels`. Disabling stops traffic, the tunnel itself can be deleted on playit.gg.

## Developer

### Building the plugin

Requires Java 17+ and [Gradle](https://gradle.org/).

```bash
./gradlew build
```

The Minecraft plugin jar is written to `build/libs/playit-minecraft-plugin-$VERSION.jar` (e.g. `playit-minecraft-plugin-1.1.0.jar`). This fat jar includes all dependencies and is ready to drop into your server's `plugins` folder. Only this JAR is produced; use it for deployment.

### Releasing a version

Every version has to be registered with playit.gg, with the tunnel types it supports (`build-scripts/agent-schema.json`):

```bash
PLAYIT_API_KEY=... build-scripts/submit-release.sh
```

### Other links
* https://www.spigotmc.org/resources/playit-gg.105566/
