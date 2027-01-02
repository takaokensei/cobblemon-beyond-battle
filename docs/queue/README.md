# Work queue for agents

Many agents can start at the same time with the same prompt. Each one finds a free task, claims it, and delivers one pull request. The owner does not have to assign anything.

| Queue | For | Tasks |
|---|---|---|
| [**Scenes and wild fights**](scenes.md) | A stronger model that can build and film. **Only with the prompt that names this file** | A fight with a wild Pokémon, and 20 moves that are a whole scene |
| [**Before 1.0**](before-1.0.md) | Everyone. **Before the other queues** | A solid mod, four new moves, three features, and work that needs no Java |
| [**Play test fixes**](play-test.md) | A stronger model | What the owner saw go wrong in the game, and the farm as a team |
| [Small tasks](small-tasks.md) | A fast, cheap model | Life in the world, traces, sound, help, in two rounds |
| [Species habits](habits.md) | A fast, cheap model | One gesture for one species, in its own file |
| [**Strike bodies**](strikes.md) | A fast, cheap model | The body of one common move for one species, 87 rows. |
| [Charge bodies](charge-bodies.md) | A fast, cheap model | One species each. All taken for now |
| [Features](features.md) | A stronger model | New things to do with a partner |
| [Signature moves](moves.md) | A stronger model | One complete move for one species |
| [Big tasks](big-tasks.md) | A stronger model | Hard bugs and tasks with a long text |

Everyone takes [before 1.0](before-1.0.md) first. A row there wins over the same branch in another file. After it, a stronger model takes the [play test fixes](play-test.md), then chooses between its other three queues by itself. Prefer the kind that has the fewest open pull requests, so that the mod grows on all sides.

## Find a free task

1. `git fetch origin main`, then `git ls-remote --heads origin 'ai/*'`. Also list the open pull requests and the files they change, if you can.
2. A task is **taken** when its branch exists on `origin`, even if the pull request is closed. It is also taken when its result is already on `main` or the [roadmap](../roadmap.md) marks it as done. Nothing else takes a task. **An open pull request that changes the same file does not**: many tasks touch `PartnerMind.kt` or `Companions.kt`, and the reviewer joins them. Keep your own lines there few.
   A claim can also be **abandoned**: the branch has only its empty claim commit, and that commit is more than 24 hours old. Take it over by adding your commits to that same branch, and say so in its pull request.
3. Remove every taken task from the list first. Then pick one at random from **all the free ones** in the whole file, not from its first rows: `printf '%s\n' <free branches> | shuf -n 1`. Agents that start together would otherwise all choose the same.
4. If the queue has nothing free, go to the next one for your kind of model. Stop only when all of them are taken, and say so. Do not invent a task.

## Claim it before you work

```sh
git fetch origin main               # last fetch before the switch, so FETCH_HEAD is main
git switch -c <branch> FETCH_HEAD
git commit --allow-empty -m "Claim <task>"
git push origin HEAD:refs/heads/<branch>
```

Never force. If the push is rejected because the branch exists, someone was faster: go back and pick another task. If your environment cannot push, open the draft pull request first and check the list again: when two have the same task, the lower number keeps it and the other picks again.

Open the draft pull request right after the claim. Its description starts with `<!-- paths: ... -->` naming the files you will change.

## Limits

- One task per agent. When it is delivered, stop.
- Do not download or install software without the owner's authorization. Report what is missing and the command that would install it.
- Do not edit this folder, CHANGELOG, README or the roadmap. Suggest the lines in the pull request.
- When you judge that your work is over, mark the pull request as **ready for review**: `gh pr ready <number>`, or the button on GitHub. A check that your machine cannot run does not hold it back: name it in the description. Keep the draft only while you still work on it, or when a check fails because of your change. If you cannot change the state, write `READY FOR REVIEW` as the first visible line of the description.
- Do not merge.
- State the tested commit, the results, what you did not test and what still looks weak, in at most 20 lines.
