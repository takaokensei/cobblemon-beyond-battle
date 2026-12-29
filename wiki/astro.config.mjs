import { defineConfig } from 'astro/config';
import starlight from '@astrojs/starlight';

const repo = 'https://github.com/takaokensei/cobblemon-beyond-battle';

export default defineConfig({
  site: 'https://takaokensei.github.io',
  base: '/cobblemon-beyond-battle',
  trailingSlash: 'always',
  integrations: [
    starlight({
      title: 'Beyond Battle Wiki',
      description: 'How to play Cobblemon Beyond Battle: orders, moves, field work, partners and servers.',
      logo: { src: './src/assets/logo.png', alt: '' },
      favicon: '/favicon.png',
      social: [{ icon: 'github', label: 'GitHub', href: repo }],
      editLink: { baseUrl: `${repo}/edit/main/wiki/` },
      components: { Hero: './src/components/Hero.astro', Footer: './src/components/Footer.astro' },
      customCss: ['./src/styles/wiki.css'],
      lastUpdated: false,
      sidebar: [
        { label: 'Start here', items: ['install', 'first-ten-minutes', 'orders'] },
        { label: 'In the world', items: ['moves', 'species', 'field-work', 'farm-team', 'life'] },
        { label: 'Reference', items: ['commands', 'voice', 'servers', 'data-packs', 'help'] },
      ],
    }),
  ],
});
