# Documentation

| Document | Purpose |
|---|---|
| [Windows.md](Windows.md) | Install with Prism and test in game |
| [test-plan.md](test-plan.md) | Results for the current version and pending acceptance |
| [reuse.md](reuse.md) | What to look for before building, what Cobblemon has, and licenses |
| [roadmap.md](roadmap.md) | Product idea, status and next tasks |
| [M1.md](M1.md) | M1 report |
| [agents.md](agents.md) | How to split work between agents, and why there is no custom control plane |
| [ai-tooling.md](ai-tooling.md) | Optional MCP integrations (`minecraft-dev-mcp`, hybrid Blender MCP) & binary hygiene |
| [autonomous-prompt.md](autonomous-prompt.md) | Prompt for an agent that chooses its own task |
| [experiments/](experiments/) | Evidence, one folder per version |
| [GDD](../reference/GDD-Cobblemon-Companions-M0.md) | Product vision, research and milestones |
| [ADRs](../reference/adr/) | Execution, presentation and intent decisions |
| [Pinned versions](../reference/versions.lock.json) | Minecraft, Fabric, Cobblemon and comparators |

## Download a test build without compiling

Open the PR on GitHub, go to **Checks → Verify Companions → Summary** and download `companions-packages`. It contains the JAR, profiles A, C1 and C2, the B kit and `SHA256SUMS`. It is available for 14 days. `companions-client` has screenshots of the game running.
