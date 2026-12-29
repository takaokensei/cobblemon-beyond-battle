# AI-Assisted Tooling & MCP Guide

This repository uses AI coding agents to build a **deterministic** Fabric/Cobblemon mod — it does **not** run LLMs inside Minecraft at runtime. Keep the distinction clear: local Vosk + closed grammar handles player orders safely and offline; MCP servers and DCC tools are strictly **dev-time** aids.

## Quick Setup (`.mcp.json`)

Copy [`.mcp.json.example`](../.mcp.json.example) to `.mcp.json` locally (do not commit machine-specific paths or tokens):

```sh
cp .mcp.json.example .mcp.json
```

The default example configures **`MCDxAI/minecraft-dev-mcp`**, which decompiles, remaps, and indexes Minecraft `1.21.1` and mod JARs on demand (~400–500 MB shared cache per version). Use it instead of ad-hoc `javap` spelunking when inspecting vanilla or Cobblemon `1.8.4` internals and Mixin targets.

## Tooling Matrix (Adopt vs. Skip)

| Tool | Use Case | Status |
|---|---|---|
| **`MCDxAI/minecraft-dev-mcp`** | Decompile, search, and analyze MC `1.21.1` / Cobblemon JARs & Mixins | **Recommended** |
| **`ahujasid/mcp-for-blender`** | Interactive pose blocking and multi-angle/wireframe visual checks in desktop Blender (`BLENDER_MCP_SAFE_MODE=1`) | **Optional hybrid** (see below) |
| **`sosadly/blockbench-mcp`** | Live Bedrock model/animation inspection and `special`/`mouth` locator checks in desktop Blockbench | **Optional** (props/locators only) |
| **`denfry/mcpfabric`** | Local-first Fabric mod + MCP server for live-world observation while debugging interactively | **Pilot locally only** — never replace GameTests in CI |
| **MCreator + Wingman** | Visual mod generator + ACP bridge | **Skip** (wrong abstraction for custom Mixins/networking/OpenGL) |
| **Mineflayer MCPs** | Protocol-level bots | **Skip** (cannot understand Cobblemon entities/animations/Snowstorm) |
| **RCON MCPs** | Server console commands | **Skip** (`tools/lab.py` + `GameTest` are stronger and deterministic) |
| **Obsidian / Graphify** | Knowledge-graph indexing | **Skip** (codebase is ~7.5K LOC; `rg` + `AGENTS.md` + `minecraft-dev-mcp` beats maintaining a graph) |

## Hybrid Blender Workflow (Keep `tools/blender/*.py` as Source of Truth)

Do **not** replace `tools/blender/pokemon.py` with ad-hoc MCP edits. Our Python scripts are deterministic, reviewable, and read directly from `local/cobblemon.jar` without copying copyrighted Cobblemon assets into git.

1. Start Blender with `ahujasid/mcp-for-blender` enabled (set `BLENDER_MCP_SAFE_MODE=1` when running containerized).
2. Optional `.mcp.json` entry (local only — adjust path/command for your machine):
   ```json
   "blender": {
     "command": "uvx",
     "args": ["mcp-for-blender"],
     "env": { "BLENDER_MCP_SAFE_MODE": "1" }
   }
   ```
3. Use Blender MCP to iterate visually on poses, wing clearance, jaw opening, and mouth locators from multiple angles.
4. **Commit the finalized timings and angles back into a declarative `tools/blender/<species>_<move>.py` script** and regenerate the Bedrock `.animation.json` clip from it.

## Optional Blockbench MCP Entry (Local Only)

For checking `special`/`mouth` locators or Bedrock props in desktop Blockbench via `sosadly/blockbench-mcp`:

```json
"blockbench": {
  "command": "node",
  "args": ["/absolute/path/to/blockbench-mcp/dist/index.js"],
  "env": { "BLOCKBENCH_MCP_PORT": "8787" }
}
```

## Keeping Git Fast for Parallel Agents

`docs/experiments/` and `evidence/` already hold ~44 MB of binary screenshots (more than 30× the size of `src/`). For new PRs:
- Prefer attaching screenshots to the PR description rather than committing large PNG sets into git history.
- Keep only small, high-signal README/reference images checked in.
- Before adding a new `tools/<feature>-field/` probe mod, check if [the scene harness](../tools/scene-harness/README.md) can run your scenario from JSON instead.
