# Where the skills come from

Copied from public projects, with each license added to its folder and no other change. Fixes belong upstream; project facts belong in `companions`. To update, copy the folder from a newer commit and read the diff.

| Skill | Source | Commit | License |
|---|---|---|---|
| `minecraft-modding`, `minecraft-testing` | [Jahrome907/minecraft-agent-skills](https://github.com/Jahrome907/minecraft-agent-skills) | `24db50c199f6fb88c538c5685c514d5925ab3d13` | MIT |
| `fabric-networking`, `fabric-mixins`, `fabric-crash-debugging` | [vvs1off/fabric-skills](https://github.com/vvs1off/fabric-skills) | `8bdc1ba66c4d3777c73555b844ca1ecd064d59b7` | MIT |
| `sound-effects` | [owoevan-dev/sfx-skill](https://github.com/owoevan-dev/sfx-skill) | `d03796ab90a04088f92f037d23a3ba3906d3da16` | MIT |
| `game-feel`, `game-ai` | [gamedev-skills/awesome-gamedev-agent-skills](https://github.com/gamedev-skills/awesome-gamedev-agent-skills) | `2edd54a2af7234030770e862b155057df79988be` | Apache-2.0 |
| `debugging-and-error-recovery`, `code-review-and-quality` | [addyosmani/agent-skills](https://github.com/addyosmani/agent-skills) | `702dac3bb2282d8c88c003acb15070e21331cd08` | MIT |

**Review status:** an AI agent read each `SKILL.md`. The `references/` and `scripts/` were only searched for risky commands, not read in full, and no script was run. Read a script before its first use.

## MCP servers

The owner encourages agents to use Blender and Blockbench for animation, effects and models. The rules are in the [autonomous prompt](../../docs/autonomous-prompt.md). They run other people's code on the machine where they are installed.

| Server | For | Setup |
|---|---|---|
| [MCP for Blender](https://github.com/ahujasid/mcp-for-blender) | Motion studies, timing and key poses. The owner has used it | Controls the Blender open on the same computer. A cloud agent that has Blender itself can run it without a window instead: `blender -b -P script.py`. To connect the server: `codex mcp add blender -- uvx mcp-for-blender`; Antigravity steps are in its README |
| [Blockbench MCP](https://github.com/jasonjgardner/blockbench-mcp-plugin), headless | Bedrock animations, Snowstorm particles and models, without opening Blockbench. Not tested here yet | `npx -y github:jasonjgardner/blockbench-mcp-plugin#ee06a2d6acd8022ee5560e2f2c3c1b5e0f108ae1 --root <folder>` |
| [mcdev-mcp](https://github.com/embeddedt/mcdev-mcp) | Minecraft's source, to check names. Optional, not tested here | See its README |
