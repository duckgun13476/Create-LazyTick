<p align="center">
  <img src="logo.png" width="240" alt="Create: LazyTick logo">
</p>

<p align="center">
  English | <a href="README_zh.md">简体中文</a>
</p>

<p align="center">
  <a href="https://modrinth.com/mod/createlazytick"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/available/modrinth_vector.svg" alt="Download on Modrinth"></a>
  <a href="https://www.curseforge.com/minecraft/mc-mods/create-lazytick"><img src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3.2.0/assets/cozy/available/curseforge_vector.svg" alt="Download on CurseForge"></a>
</p>

# Create: LazyTick

Create: LazyTick (CLT) is a performance addon for
[Create](https://github.com/Creators-of-Create/Create). It reduces repeated,
unproductive ticking in Create automation while retaining normal processing,
event-driven wakeups, and bounded retry paths for machines that still need to
make progress.

CLT is intended for Create-heavy modpacks and servers where many machines are
idle, waiting for inputs, waiting for output capacity, or repeatedly searching
large recipe sets. It is not a replacement for profiling, sensible factory
design, or a server with enough CPU for the workload.

## What It Optimizes

CLT combines two approaches:

- **Lazy scheduling** reduces polling while an eligible machine is idle or in a
  bounded retry state.
- **Recipe and state caches** avoid repeating expensive recipe and capability
  searches when the relevant machine state has not changed.

The active optimization surface includes:

| Area | Optimized Create components |
| --- | --- |
| Logistics | Belts, funnels, chutes, depots, and item drains. |
| Processing | Basins, mechanical crafters, saws, deployers, spouts, and recipe lookup paths. |
| Interaction | Mechanical arms and selected block-entity interaction checks. |
| Fluids | Configurable global fluid-transfer scheduling. |
| Factory monitoring *(Create 6.0.x)* | Factory gauges back off only after repeated, unchanged observations of an isolated and satisfied display panel. |
| Wireless redstone | Redstone links skip network propagation only when their transmitted signal is unchanged. |

The benchmarks published on the project's [MC百科 page](https://www.mcmod.cn/class/23850.html)
show the intended type of savings: idle belts, funnels, chutes, depots, and
basins can avoid most unnecessary work, while recipe-heavy machines benefit
more as recipe count grows. Exact results depend on Create version, addons,
factory topology, configuration, and the distinction between idle and active
time; they are examples, not performance guarantees.

## Benchmark Overview

The published comparison below summarizes the average running work of the
sample production lines before and after CLT; lower green bars are better.

![Create: LazyTick optimization overview](assets/optimization-overview-en.png)


## Supported Versions

Choose a jar that matches *both* Minecraft and Create.

| Loader | Minecraft | Create target |
| --- | --- | --- |
| Forge | 1.19.2 | 0.5.1.i |
| Forge | 1.20.1 | 0.5.1.j |
| Forge | 1.20.1 | 6.0.x |
| NeoForge | 1.21.1 | 6.0.x |

Create is required. CLT is a client-and-server mod: install the matching CLT
build on the server and on every connecting client.

## Installation

1. Install the matching Create build and its normal loader dependencies.
2. Download the CLT jar for the same Minecraft, loader, and Create generation.
3. Put CLT in the `mods` folder on both server and clients.
4. Start once to generate the configuration files, then test representative
   automation before rolling it out to a production world.

Back up worlds before updating a modpack. CLT does not deliberately rewrite
world data, but automation timing is gameplay behavior and must be verified in
the actual pack.

## Lazy Clock

CLT adds a **Lazy Clock** for per-machine control. Its settings board has two
rows, each using the configured percentage cycle (by default `0`, `25`, `50`,
`75`, and `100`):

- **Dynamic control** sets the ceiling for adaptive backoff, as a percentage of
  that machine family's configured maximum delay. The interval may vary below
  that ceiling as the machine's state changes. For funnels, the default
  `funnel_delay_min = 0` keeps Create's extraction cooldown as the minimum.
  A lower dynamic ceiling removes extra waiting without speeding up extraction.
- **Forced control** sets one fixed interval, also as a percentage of the
  configured maximum. It overrides dynamic backoff while selected.
- **Forced `0%`** keeps the machine at full speed and disables CLT optimization
  for that machine.

The two controls are alternatives, not cumulative limits. The server
configuration chooses which row ordinary clock right-clicks cycle by default;
the settings board can select either row directly. The client overlay and
Create-goggle information can show the current state for supported machines.

## Configuration

The generated server configuration contains independent switches and limits for
each optimization family. Typical files are:

```text
config/createlazytick-server.toml
config/createlazytick-client.toml
```

Important groups include:

| Group | Examples |
| --- | --- |
| `general` | Global enable switch, logging, and recipe-cache recording delay. |
| `fluids` | Global fluid scheduling and its maximum delay. |
| `logistics` | Funnel, chute, and belt lazy-tick switches and maximum delays. |
| `processing` | Depot, saw, basin, item drain, deployer, and spout controls. |
| `crafter` | Mechanical-crafter recipe cache and redstone scheduling controls. |
| `factory-gauge` *(Create 6.0.x)* | Enable stable-monitor backoff and set its maximum refresh interval. |
| `arm` | Mechanical-arm delay, full-speed exclusions, and weak-lazy targets. |
| `lazytick-clock` | Percentage cycle for both control rows and the row ordinary clock right-clicks select by default. |

Start with the defaults. Increase a limit only after testing the corresponding
machine, rather than applying one aggressive value to every factory.

## Compatibility and Timing

CLT deliberately keeps several safety boundaries at normal or bounded cadence.
For example, a funnel adjacent to a portable storage interface stays on Create's
normal funnel cadence, and a saw with blocked output uses a retrying wait rather
than sleeping permanently. These paths protect short interaction windows and
eventual output progress.

Factory-gauge backoff is similarly narrow: it applies only to an active,
filtered, satisfied display panel with no requester, restocker, redstone input,
unloaded link, pending promise, or incoming panel/link connection. A changed
state resets the backoff and returns the panel to normal monitoring. Wireless
redstone optimization never delays a changed strength: every actual signal
change still propagates through Create's normal network path.

Nevertheless, any optimization that reduces polling can add visible delay to
machine animations or to contraptions designed around one-game-tick timing. In
particular:

- Do not assume a redstone pulse shorter than a configured lazy interval will
  wake an inactive machine.
- Test addon machines and custom recipes, especially when they subclass or
  extend Create processing block entities.
- Use the Lazy Clock to keep timing-critical machines at full speed instead of
  disabling CLT globally.
- Report a compatibility issue with the Minecraft/Create/CLT versions, loader,
  full logs, relevant addon list, configuration, and a minimal reproduction.

## Reporting Issues

Please report bugs and compatibility problems through
[GitHub Issues](https://github.com/duckgun13476/Create-LazyTick/issues). Include
the affected versions, logs from both sides when applicable, the relevant CLT
configuration, and steps that reproduce the behavior.

## Building

Run `build.cmd` (Windows) or `./build.sh` to package all supported versions. Final
release jars are collected in `output/<CLT version>/`; publishing uses these same files.
The stock `./gradlew packageAllVersions` entry remains supported.

The build entry uses official repositories unless the optional, machine-local
`~/.gradle/nexus-build.properties` contains `baseUrl=https://nexus.example.org/repository`.
With that configuration it prefers Nexus and retries an eligible build once against
official repositories only after a dependency transport failure. Compilation errors
and ordinary missing artifacts are not retried. `--offline` never falls back online.
No private URL or credentials are needed to build a fresh checkout. Nested Gradle
processes require an owner-local init bridge to inherit Nexus routing; without it
they retain their official repositories. On Unix without PowerShell, `build.sh`
uses the stock wrapper directly. Run publishing, game and test tasks through the
stock wrapper; the retry launcher deliberately rejects those task names.

## License

Create: LazyTick is licensed under [GNU GPLv3](LICENSE) (`GPL-3.0-only`).
