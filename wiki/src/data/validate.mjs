export function validate(rows, types) {
  const ids = new Set();
  for (const { id, name, alias, range } of rows) {
    if (ids.has(id)) throw Error('Duplicate move ' + id);
    ids.add(id);
    if (!/^[a-z0-9]+$/.test(id) || !name?.trim() || !alias?.trim() || !(Number.isFinite(range) && range > 0))
      throw Error('Invalid move fields for ' + id);
    if (
      !/^(Normal|Fire|Water|Grass|Ice|Electric|Fighting|Poison|Ground|Flying|Psychic|Bug|Rock|Ghost|Dragon|Dark|Steel|Fairy)$/.test(
        types[id],
      )
    )
      throw Error('Missing or invalid type for ' + id);
  }
  for (const key of Object.keys(types)) if (!ids.has(key)) throw Error('Orphan move type ' + key);
  return rows;
}
