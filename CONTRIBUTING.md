# Contributing

Thank you for helping. You do not need to write code: a clear bug report or a short video of something that looks wrong helps a lot.

## Report a problem or an idea

- Read [help](docs/help.md) and the known issues in the [changelog](CHANGELOG.md) first.
- Open an issue with the **Bug report** or **Idea** form.
- Remove private details from logs, such as server addresses and access tokens.
- Security problems go to [SECURITY.md](SECURITY.md), not to a public issue.

## Change the code

1. For anything bigger than a small fix, open an issue first, so that nobody builds something that cannot be merged.
2. Fork the repository and create a branch from `main`.
3. Install JDK 21 and Python 3.10 or newer, then run:

   ```sh
   python3 tools/lab.py prepare   # downloads the pinned dependencies and checks their hashes
   ./gradlew build                # builds the JAR into build/libs/ and runs the unit tests
   ```

4. Run the checks that your change can break. The table is in [AGENTS.md](AGENTS.md#verify), and [development](docs/development.md) explains each one.
5. Open a pull request. Say what changed, why, what you tested and what you did not. For something visible, add a screenshot or a short clip.

## Rules of the mod

- Moves hurt hostile monsters only. Never players, villagers, animals or other Pokémon.
- Changing blocks or items stays off by default and follows [field work](docs/field-utilities.md).
- Do not add models, textures, sounds or code from Cobblemon, Minecraft or other mods. [Reuse](docs/reuse.md) explains what each license allows.
- Text that players see goes in `en_us.json`, with its translations. Code, comments and documentation are in English.

## Using AI tools

This mod is made with the help of AI tools, and you may use them too. Say so in the pull request, and read and test what you send: you are responsible for it. Agents follow [AGENTS.md](AGENTS.md).

## License

By contributing, you agree that your contribution is licensed under [Apache-2.0](LICENSE).
