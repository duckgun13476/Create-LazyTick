#### v2.7.38-release

- Strengthen server-side validation for Lazy Tick Clock settings across all supported versions.
- Fix belt passenger throttling still running when the global LazyTick switch is off.

---

#### v2.7.36-release

- Add configurable minimum delays for dynamic funnels and blocked saw outputs, and a configurable failed-pull retry interval for chutes (#51).
- Fix slow mechanical saws getting stuck when their output is blocked.

---

#### v2.7.35-release

- Add Fabric 1.19.2 support.
- Fix incorrect cached Spout fill amounts on Fabric (#50), and validate Lazy Tick Clock settings on the server.
- Reduce chute polling of empty chests, barrels, and placed Sophisticated Backpacks without slowing continuous transfers.

---

#### v2.7.34-release

- Fix Create Phantom couriers dropping as items instead of taking off from belts on NeoForge 1.21.1.
- Reduce unnecessary state allocations in saw adaptive scheduling without changing its timing.

---

#### v2.7.33-release

- Fix Deployer caching accepting incorrect sequenced assembly ingredients (#47). Thanks to @osyrisrblx for the fix (#48).
- Remove funnel neighbor scans while preserving Portable Storage Interface transfers and Deployer output speed.
- Reduce unnecessary saw diagnostic work and duplicate spout cache lookups.

---

#### v2.7.32-release

- Fix Fabric release startup failures caused by development-environment mappings (#46).
- Improve code stability.

---

#### v2.7.31-release

- Fix Lazy Tick Clock mode changes on dedicated servers by keeping feedback independent of client-only tooltip settings.

---

#### v2.7.30-release

- Add Fabric 1.20.1 support for Create Fabric 6.0.8.1.
- Restore bounded Redstone Link refreshes for unchanged signals without intercepting explicit transmissions.

---

#### v2.7.29-release

- Fix Basin machines missing a second fluid input when evaluating recipes (#41).
- Reduce passive Factory Gauge monitoring overhead on Create 6.x.
- Fix saw recipe caching with Central Kitchen and sequenced Deployer cache progress.
- Fix NeoForge Mixin loading and restore the Lazy Tick Clock recipe on 1.21.1.
- Fix funnels resuming after redstone pauses, including belt funnels.
- Add optional funnel redstone overclocking; disabled by default because it can increase lag.
- Reduce stalled living-entity passenger overhead on belts across all supported versions.

---

#### v2.6.25

- Fix Create Big Cannons ammo containers disappearing or failing to refill when a Mechanical Arm reuses a cached Deployer recipe (#37).
- Fix Basin-operated machines failing to resume after a full-stack output extraction (#38).
- Keep Mechanical Arm compatibility rules current after a resource reload, and reduce Lazy Clock network-sync queue overhead.

---

#### v2.5.21

- Fix Create Big Cannons autocannon ammo containers not filling on a Depot when Deployer recipe caching is enabled (#37).
- Optimize Create wireless redstone links by skipping redundant propagation when the transmitted signal is unchanged.
- Fix shared Create depot behavior, unloaded Chute/Funnel guards, and stale fluid-network source caches.
- Add Curios-equipped goggle support for the Lazy Tick overlay.
- Target Create 6.0.10 for NeoForge 1.21.1.

---

### 2.5.15
#### Feature
1. Add adaptive Mechanical Saw idle scheduling.

#### Fix
1. Fix Mechanical Saw idle/output retry behavior and unpacked processing stalls.
2. Fix Vintage Improvements Vacuum Chamber compatibility.
3. Fix Create Big Cannons ammo-container Mechanical Arms and expected Create shared-owner warnings.

#### Build
1. Repair the multi-version Gradle build and per-target client run tasks.

---

### 2.4.9-beta
#### Fix
1. Fix console error spam (#19, #20): incompatible Depot/Funnel block entities no longer flood the log every tick. CLT now prints a one-time compatibility warning and falls back to vanilla logic for unsupported cases.(Fugit-5414)
2. Fix Item Drain crash in chained emptying recipes (#21): added defensive null checks for `heldItem` during lazy drain processing to prevent NPE when the current item is consumed or replaced mid-process.(Fugit-5414)
3. Fix Item Drain double-drain edge case (#21): threshold-crossing lazy updates now short-circuit correctly so the same drain step cannot be applied twice in one catch-up frame.(Fugit-5414)

### 2.4.8-beta
#### Feature
1. Add support for NeoForge 1.21.x (Create 6.0.x migration branch).

#### Fix
1. Fix basin/mixer crash path (#18): cached `getMatchingRecipes()` result now returns a mutable list to avoid `UnsupportedOperationException` when mixer appends potion recipes.
2. Fix basin not waking up when newly powered (#17) by clearing the basin cache state when speed changes from 0 to non-zero.
3. Fix mode switching edge case: dynamic mode with value `0%` no longer shows `[Unknown Mode]`.


---
### 2.4.7-beta
#### Fix
1. Fix basin recipe cache key mismatch by making basin cache matching quantity-sensitive for items and fluids.
2. Fix multiplayer basin getting stuck after temporary recipe invalidation by adding a short retry window before falling back to lazy skip.


---
### 2.4.6-beta
#### Fix
1. Add server support Fix class leak.


---
### 2.4.5-beta
#### Fix
1. Fix a Create crash related to scroll option behavior handling.

---
### 2.4.4-hotfix-beta
#### Fix
1. Fix the basin recipe processing issue.
2. Fix UI config adjustment becoming unavailable when tick time is greater than 50ms.

---
### 2.4.3-beta
#### Emergency Fix
1. Fix external launcher crash caused by `use` method mixins not remapping correctly in production jars.
2. Fix loading failure on Create interaction blocks such as Depot, Arm, Item Drain, Funnel, Saw, Chute and Mechanical Crafter.

---
### 2.4.2-beta
#### Feature
1. New scroller UI with slide interaction for LazyTick adjustment.
2. Added a new modified menu/screen pipeline with simpler menu definition.
3. Added synced UI state flow and auto-close behavior for the new config screen.
4. Improved UI presentation with animated background, percent render and JEI-friendly layout.

#### Optimize
1. Completely rewrote basin optimization logic and fixed a hidden deadlock issue. (PR #14)
2. Added a new NutUI menu library foundation and improved automatic channel/data flow.

#### Fix
1. Fix global UI/menu problems for the new screen flow.
2. Fix portable storage interface extraction issue on funnel-related transfer.
3. Fix client-only class loading on dedicated server.
4. Fix general loading issues on the 1.20.1-6.0.x-forge branch.
5. Fix Gradle/build configuration issues for current development branch.

---
### 2.3.2-beta
1. Fix funnel sync problem.
2. Fix mixer stuck when only process once.(#12/1000mb)
3. Fix belt cache problem
---
### 2.4-beta (Big Update)
#### Feature
1. New item, lazy clock, allows for BlockEntity control using the clock.
2. Now you can use clock to use scroller to set tick particular.
3. New Command system: You can use /createlazytick [command] to search which entity is controlled by user(Avoid abuse)
4. New UI: When you have CLT clock in main hand and with Create Glass, you can see a better UI to know Entity symptom.

#### Fix
1. Fix belt delay problem(Contributor: miiiiiint #5)
2. Fix saw problem(now saw won't lock recipe.)
3. Fix fluid system Opt problem to improve compat for other mod's inject(destroy,mek)
4. Fix funnel problem, now funnel can be over tick by redstone,even if author advise use clock to control.
5. Fix clock model.
6. Fix mechanical arm match problem(some mechanical arm is malfunction on belt)
7. Fix funnel deadlock which cause moving structures can't transfer item with interface.

---
### 1.3-beta
1. Fix config problem.
2. Add Spout recipes cache
---
### 1.2-beta
1. Fix a crush bug.
---
### 1.1-beta
1. Added LazyTick for Arm, Crafter, Deployer, Item drain and Saw.
2. Further optimization of the work basin has been made, but it may still not be fully optimized.
3. The format of the config has been rewritten to allow better control over formatting.
4. Fixed all potential issues that were not correctly labeled (remap = false).
---
### 1.1-alpha
1. Add all LazyTick to config.(为所有的Mixin添加了配置项)
---
### 1.0-alpha
1. Add chute and funnel lazy tick.
2. Plant lazytick for create6.0.
3. Add depot lazytick.
4. fix chute delay problem.
5. Fix animal problem.
6. fix multi input problem.




