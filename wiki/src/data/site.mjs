import fs from 'node:fs';
const read = (path) => fs.readFileSync('../' + path, 'utf8');
export const repo = 'https://github.com/takaokensei/cobblemon-beyond-battle';
export const project = 'https://modrinth.com/project/vYO2G23v';
export const docs = read('gradle.properties').match(/^mod_version=(.+)$/m)[1];
export const deps = JSON.parse(read('src/main/resources/fabric.mod.json')).depends;
export const cobble = deps.cobblemon.split('+')[0];
if (!deps.cobblemon.endsWith('+' + deps.minecraft) || !read('CHANGELOG.md').includes('## ' + docs + '\n'))
  throw Error('Check Cobblemon / Minecraft compatibility and changelog for ' + docs);
export const groups = [
  {
    label: 'Start here',
    translations: { 'pt-BR': 'Comece aqui' },
    items: ['install', 'first-ten-minutes', 'orders'],
  },
  {
    label: 'In the world',
    translations: { 'pt-BR': 'No mundo' },
    items: ['moves', 'species', 'field-work', 'farm-team', 'life'],
  },
  {
    label: 'Reference',
    translations: { 'pt-BR': 'Referência' },
    items: ['commands', 'voice', 'servers', 'data-packs', 'help'],
  },
];
export const release = { version: '1.0.0', pending: true };
export const labels = {
  install: 'Instalação',
  'first-ten-minutes': 'Primeiros dez minutos',
  orders: 'Ordens e controles',
  moves: 'Golpes',
  species: 'Espécies',
  'field-work': 'Trabalho de campo',
  'farm-team': 'Equipe agrícola',
  life: 'Vida com parceiros',
  commands: 'Comandos',
  voice: 'Voz',
  servers: 'Servidores',
  'data-packs': 'Pacotes de dados',
  help: 'Ajuda',
};
