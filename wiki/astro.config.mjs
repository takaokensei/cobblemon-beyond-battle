import './effects/check.mjs';
import { groups } from './src/data/site.mjs';
import { defineConfig } from 'astro/config';
import starlight from '@astrojs/starlight';

const repo = 'https://github.com/takaokensei/cobblemon-beyond-battle';

export default defineConfig({
  site: 'https://takaokensei.github.io',
  base: '/cobblemon-beyond-battle',
  trailingSlash: 'always',
  vite: {
    build: {
      rollupOptions: {
        output: {
          manualChunks(id) {
            if (id.includes('/three/build/three.core')) return 'three-core';
            if (id.includes('/three/build/three.module')) return 'three-renderer';
            if (id.includes('/three/examples/')) return 'three-loaders';
          },
        },
      },
    },
  },
  integrations: [
    starlight({
      title: 'Beyond Battle',
      description: 'How to play Cobblemon Beyond Battle: orders, moves, field work, partners and servers.',
      logo: { src: './src/assets/logo.webp', alt: '' },
      favicon: '/favicon.png',
      social: [{ icon: 'github', label: 'GitHub', href: repo }],
      editLink: { baseUrl: `${repo}/edit/main/wiki/` },
      components: {
        Head: './src/components/Head.astro',
        Search: './src/components/Search.astro',
        Header: './src/components/SiteHeader.astro',
        PageFrame: './src/components/Frame.astro',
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
