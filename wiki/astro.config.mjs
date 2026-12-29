import { groups } from './src/data/site.mjs';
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
      components: {
        Head: './src/components/Head.astro',
        Search: './src/components/Search.astro',
        Hero: './src/components/Hero.astro',
        Footer: './src/components/Footer.astro',
      },
      expressiveCode: { defaultProps: { wrap: true } },
      customCss: ['./src/styles/wiki.css'],
      lastUpdated: false,
      sidebar: groups,
      defaultLocale: 'root',
      locales: { root: { label: 'English', lang: 'en' }, 'pt-br': { label: 'Português', lang: 'pt-BR' } },
    }),
  ],
});
