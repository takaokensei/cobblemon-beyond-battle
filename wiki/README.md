# Wiki

The player wiki, made with [Starlight](https://starlight.astro.build/) and published to GitHub Pages by `.github/workflows/wiki.yml`.

```sh
cd wiki
npm ci
npm run dev
```

Pages are in `src/content/docs/`. The tables of moves, species and recipes are read from the mod's own files by `src/data/mod.mjs`, so do not edit them by hand. A new move also needs its type in `src/data/move-types.json`: the build says so when one is missing.

## Publication and content

Use Node 24. English routes live at the Pages base and Brazilian Portuguese routes under `pt-br/`. Keep the same slugs. `src/data/site.mjs` holds the review state separately from the documentation version. Confirm public project visibility, Fabric compatibility and the actual published version on Modrinth before changing `release.pending`. The project page requires no automatic download. The current review state came from the project owner.

The catalog reads MoveCatalog, OfficialMoveCatalog, move JSON, translations and animation files at build time. The status categories and type labels still need editorial review when a move changes. Golem's Earthquake and Lucario's Aura Sphere have animation files but no registered field move here. A future versioned export from the mod could replace source parsing with a single manifest of IDs, translated names, targets, category, range, capabilities and recipe steps. Keep learned moves separate from model-specific animation metadata.

## Production checks

```sh
npm ci
npm run build
node tests/integrity.mjs
node models/check-partners.mjs
python3 tests/links.py
npx playwright install chromium
npx playwright test
```

Set CHROME to a local Chromium executable to skip the browser download. The suite uses a temporary local preview. For the following standalone checks start `npm run preview -- --port 4321` separately.

- `node tests/layout.mjs` checks responsive layouts and runs axe on representative pages. It reports findings and stores screenshots in /tmp.
- `node tests/perf.mjs` warms the renderer for five seconds and records two 30-second samples with a stationary camera and synthetic pointer drag. Set DPR to change device scale.
- `python3 tests/links.py --external` also probes remote references twice. Confirm network failures manually before changing targets.
- `node tests/posters.mjs` regenerates the static 3D frames and sharing image. Pass one scene name for a targeted refresh. Rebuild after changing public assets.
- `node tests/review.mjs` updates the two current contact sheets and writes an eight-angle check under the repository build directory.

## Maintaining translated recipes

The recipe table reads the mod's field-work definitions. Add descriptive Portuguese names to
`src/data/items-pt.json` when the input or output changes. The build checks translations
after stripping numeric prefixes. Both languages are indexed by the local filter.
See [the asset pipeline](models/README.md) for the Blender bake, Meshopt and pose checks.
