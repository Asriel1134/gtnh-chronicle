import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'
import { fileURLToPath, URL } from 'node:url'

export default defineConfig({
  base:'./', cacheDir:'.vite',
  plugins:[react(),tailwindcss()],
  resolve:{alias:{'@':fileURLToPath(new URL('./src',import.meta.url))}},
  build:{license:true,assetsInlineLimit: 10_000_000, cssCodeSplit:false, rollupOptions:{output:{inlineDynamicImports:true}}}
})
