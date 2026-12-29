# Working with several agents

Assessment of the proposed agent control plane, December 27, 2026.

## Start an agent

Open **Actions → Start an agent → Run workflow** on GitHub, on a computer or phone. Choose the agent, describe the task and list the files or folders it may change.

1. **Reserve.** If any path is in use by a running agent or an open PR, the run stops and says by whom. Otherwise it creates an issue that reserves the paths.
2. **Work.** The agent runs on its own machine, with read-only access to the repository.
3. **Check.** Changes outside the reserved paths, or to the rules, workflows and pinned versions, discard the result.
4. **Deliver.** It opens a PR and starts all the tests, including the real game client. Nothing is merged automatically.

You can start several agents one after the other. The Actions page shows who is working, with logs and a cancel button. The paths are free again when the PR is merged or closed.

### One-time setup

Under **Settings → Secrets and variables → Actions**, create the secret of each agent you want to use:

| Agent | Secret | Optional variables |
|---|---|---|
| claude | `CLAUDE_CODE_OAUTH_TOKEN`, created by running `claude setup-token` | `CLAUDE_MODEL` (default `opus`) |
| codex | `OPENAI_API_KEY`, billed separately from ChatGPT | `CODEX_MODEL`, `CODEX_EFFORT` (default `high`) |
| antigravity | `GEMINI_API_KEY`, subject to the API's own billing | `ANTIGRAVITY_MODEL` |
| test | none; checks the flow without AI | |

Under **Settings → Actions → General**, turn on **Allow GitHub Actions to create and approve pull requests**.

The three AI integrations follow the official documentation but have not been run here, because no secret exists yet.

## Decision

The proposal's rules are sound and were adopted in [AGENTS.md](../AGENTS.md). A small panel built on GitHub Actions covers starting agents without conflicts. The full control plane, with its own server, dashboard and database, is postponed. GitHub and the providers' own services already cover most of it, and the project still has little work that can run in parallel.

| Requested | How it is covered |
|---|---|
| Queue, owner, dependencies, acceptance | Issues with the **Task** template |
| One isolated worker per task | GitHub Actions VM or the provider's cloud environment |
| Builds and tests off the PC | `verify.yml` on every PR |
| Cache, retention, artifacts | Actions cache, packages for 14 days and evidence for 7 |
| Logs, cancel, rerun, timeout, concurrency | Actions page |
| Integration through PRs, in series | One PR per task. `main` has no protection configured yet |
| Budget per task and per day | Partial: time and turn limits. No cost ceiling shared by the three providers |
| Common adapter and simulated mode | `agent.yml`: the same flow for the three agents, plus `test` |

The code is hard to parallelize: `Session.kt`, `FieldClient.kt` and `Network.kt` take most of the changes.

## Integrations

Based on the official documentation. **None of them has been run in this repository.**

| Agent | How to trigger | Credential | Known limits |
|---|---|---|---|
| Claude Code | Automatic: [GitHub Action](https://code.claude.com/docs/en/github-actions), by mention, label or issue assignee. There are also [scheduled tasks](https://code.claude.com/docs/en/routines) with an API trigger | `CLAUDE_CODE_OAUTH_TOKEN` secret, created with `claude setup-token` on the subscription, or an API key | Model and turns go in `claude_args`. The Action pages consulted mention neither a cost ceiling nor an effort level |
| Codex | Automatic with a key: [codex-action](https://developers.openai.com/codex/github-action), with `model` and `effort`. Without a key: manual handoff through Codex in the cloud | `OPENAI_API_KEY`, billed separately from ChatGPT. ChatGPT login in CI is an advanced option with restrictions | `@codex review` reviews a PR. No documented way was found to start a general task from an issue comment |
| Antigravity | Automatic with a key: [`agy -p`](https://antigravity.google/docs/cli/headless) on a runner. Without a key: manual handoff | `GEMINI_API_KEY` or Google Cloud credentials | The documentation does not confirm using a personal subscription in CI. The model is `gemini-pro-orchestrator`, but the planner and executor pair is chosen in the interactive `/model` |

The requested models exist in the documentation: Gemini Neon High, Gemini Helium High and GPT-6.3 Astra. It was not confirmed that GPT-6.3 Astra accepts Extra High.

## Autonomous agent, without a key

Paste the [autonomous prompt](autonomous-prompt.md) into Codex in the cloud or Antigravity. The agent picks the most relevant gap, reserves its files in a draft PR, which the panel respects, and delivers with proof.

## Manual handoff, without a key

1. Create an issue with the **Task** template and record the base SHA.
2. Tell the agent: `Read AGENTS.md and solve issue #N. Work only in the declared paths and open a PR.`
3. CI tests it and stores the packages. Merge one PR at a time.

## Cost

In a private repository, Actions uses the [monthly allowance included in the account](https://docs.github.com/en/billing/concepts/product-billing/github-actions). Standard runners are free in public repositories.

## When to revisit

A custom solution is worth building if, for weeks, there are more than three independent tasks at once, or if the issue queue causes repeated conflicts. The first step would be to automate one provider, not a control plane.
