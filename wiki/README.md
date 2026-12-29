# Wiki

The player wiki, made with [Starlight](https://starlight.astro.build/) and published to GitHub Pages by `.github/workflows/wiki.yml`.

```sh
cd wiki
npm ci
npm run dev
```

Pages are in `src/content/docs/`. The tables of moves, species and recipes are read from the mod's own files by `src/data/mod.mjs`, so do not edit them by hand. A new move also needs its type in `src/data/move-types.json`: the build says so when one is missing.
