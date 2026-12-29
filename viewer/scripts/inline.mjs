import { readFileSync,writeFileSync } from 'node:fs'
import { resolve,relative } from 'node:path'
const root=resolve('dist')
let html=readFileSync(resolve(root,'index.html'),'utf8')
const safe=(relativePath)=>{
  const target=resolve(root,relativePath)
  if(!relative(root,target).startsWith('assets/')) throw new Error('Unexpected asset: '+relativePath)
  return target
}
let scriptCount=0, cssCount=0
html=html.replace(/<script\b[^>]*\bsrc=["']([^"']+)["'][^>]*>\s*<\/script>/g,(_,path)=>{
  scriptCount++
  return '<script type="module">'+readFileSync(safe(path),'utf8').replace(/<\/script/gi,'<\\/script')+'</script>'
})
html=html.replace(/<link\b[^>]*\brel=["']stylesheet["'][^>]*\bhref=["']([^"']+)["'][^>]*>/g,(_,path)=>{
  cssCount++
  return '<style>'+readFileSync(safe(path),'utf8').replace(/<\/style/gi,'<\\/style')+'</style>'
})
if (scriptCount!==1 || cssCount!==1) throw new Error('Expected one bundled script and stylesheet, got '+scriptCount+' / '+cssCount)
const csp="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; font-src data:; img-src data: blob:; connect-src 'none'; worker-src blob:; media-src data: blob:"
html=html.replace('<head>', '<head>\n<meta http-equiv="Content-Security-Policy" content="'+csp+'">')
const bundled=readFileSync(resolve(root,'.vite/license.md'),'utf8')
const noticeFiles=['@fontsource-variable/geist/LICENSE','shadcn/LICENSE.md','tailwindcss/LICENSE','tw-animate-css/LICENSE']
const notices=['Chronicle 2.2: third-party notices (bundle + stylesheet/font + copied registry components)',bundled,...noticeFiles.map(path=>path+'\n'+readFileSync(resolve('node_modules',path),'utf8'))].join('\n\n')
html=html.replace('</body>','<script type="text/plain" id="chronicle-third-party-notices">'+notices.replace(/<\/script/gi,'<\\/script')+'</script></body>')
writeFileSync(resolve(root,'THIRD-PARTY.txt'),notices)
writeFileSync(resolve(root,'Chronicle-Studio.html'),html)
console.log('Portable viewer: '+Buffer.byteLength(html)+' bytes (self-contained; network disabled)')
