export const normalize = value => value.normalize('NFD').toLowerCase().replace(/[^a-z0-9]/g,'');
