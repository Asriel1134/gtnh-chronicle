import assert from 'node:assert/strict'
import { createRequire } from 'node:module'
import { mkdtempSync,mkdirSync,readdirSync,readFileSync,writeFileSync } from 'node:fs'
import { tmpdir } from 'node:os'
import { resolve,join } from 'node:path'
import { pathToFileURL } from 'node:url'
import { demoEvents } from '../src/domain/demo.ts'
// Browser-only dependencies intentionally external to the deliverable. See README.
const depRoot=process.env.CHRONICLE_BROWSER_DEPS
if(!depRoot)throw new Error('Set CHRONICLE_BROWSER_DEPS to an npm folder with @sparticuz/chromium and puppeteer-core.')
const req=createRequire(join(resolve(depRoot),'package.json'))
const {default:chromium}=await import(pathToFileURL(req.resolve('@sparticuz/chromium')).href)
const {default:puppeteer}=await import(pathToFileURL(req.resolve('puppeteer-core')).href)
const working=mkdtempSync(join(tmpdir(),'chronicle-browser-'))
const downloadDir=join(working,'downloads');mkdirSync(downloadDir)
const fixtureDir=join(working,'logs');mkdirSync(fixtureDir)
const fixture=demoEvents().map(row=>({...row,session:row.session.replace('DEMO','FIXTURE'),replay:{...row.replay,replay_file:typeof row.replay?.replay_file==='string'?row.replay.replay_file.replace('DEMO','FIXTURE'):null}}))
const ids=[...new Set(fixture.map(r=>r.session))]
const files=ids.map((id,i)=>{const dir=join(fixtureDir,id);mkdirSync(dir);const path=join(dir,'events.jsonl');writeFileSync(path,fixture.filter(r=>r.session===id).map(r=>JSON.stringify(r)).join('\n')+(i===0?'\n{partial':'')+'\n');return path})
const oldOnDisk=join(working,'old.jsonl');writeFileSync(oldOnDisk,JSON.stringify({...fixture[0],v:1,session:'OLD'})+'\n')
const browser=await puppeteer.launch({args:[...chromium.args,'--disable-dev-shm-usage','--lang=zh-CN'],executablePath:await chromium.executablePath(),headless:true,defaultViewport:{width:1440,height:900}})
let passed=0
const check=(label)=>{passed++;console.log('PASS',label)}
try{
 const page=await browser.newPage(),errors=[],remote=[]
 page.on('pageerror',e=>errors.push(e.message))
 page.on('console',m=>{if(m.type()==='error')errors.push(m.text())})
 page.on('request',r=>{if(/^https?:/.test(r.url()))remote.push(r.url())})
 const cdp=await page.createCDPSession()
 await cdp.send('Page.setDownloadBehavior',{behavior:'allow',downloadPath:downloadDir})
 const url=pathToFileURL(resolve('dist/Chronicle-Studio.html')).href
 const wait=ms=>new Promise(r=>setTimeout(r,ms))
 async function text(txt){await page.waitForFunction(t=>document.body.innerText.includes(t),{timeout:20000},txt)}
 async function selectText(txt,sel='button,[role="option"],[role="menuitem"]'){
   const el=await page.waitForFunction((t,s)=>[...document.querySelectorAll(s)].find(e=>e.innerText?.trim()===t&&e.getBoundingClientRect().width>0)||false,{timeout:20000},txt,sel)
   const element=el.asElement();if(!element)throw new Error('No element '+txt)
   await element.click()
   await wait(120)
 }
 async function clickTitle(title){const el=await page.waitForSelector('[title='+JSON.stringify(title)+']',{visible:true});await el.click();await wait(160)}
 async function selectValue(label,option){
   const trigger=await page.waitForSelector('[aria-label='+JSON.stringify(label)+']',{visible:true});await trigger.click()
   await selectText(option,'[role="option"]')
 }
 async function importFileList(paths,folder=false){
   const label=folder?'选择 Chronicle 记录文件夹':'选择 Chronicle 日志文件'
   const input=await page.$('input[aria-label='+JSON.stringify(label)+']')
   await input.uploadFile(...paths)
   await text('导入 ')
 }
 const nodeCount=()=>page.$$eval('[data-scene-id]',els=>els.length)
 const transform=()=>page.$eval('.chronicle-canvas>div',e=>e.style.transform)
 await page.goto(url);await text('导入你的发展记录')
 assert.equal(await page.$eval('meta[name="chronicle-schema"]',e=>e.content),'2')
 assert.equal(await page.$eval('meta[name="chronicle-version"]',e=>e.content),'2.2.0')
 assert.ok(await page.$eval('#chronicle-third-party-notices',e=>e.textContent.includes('SIL OPEN FONT LICENSE')))
 check('file:// standalone, schema marker and bundled license')
 await selectText('查看演示数据');await text('演示数据 · 非实际游戏记录')
 const demoCount=await nodeCount();assert.ok(demoCount>=8)
 const machine=await page.waitForFunction(()=>[...document.querySelectorAll('[data-scene-id]')].find(e=>e.innerText.includes('蒸汽锻造锤'))||false,{timeout:20000})
 await machine.asElement().click();await text('关联推断');await text('原始证据')
 await text('槽位快照累计变化');await text('物品栏净变化');await text('旧版物品栏采样');await text('不是完整产量')
 check('machine slot sums and old-scope personal net shown separately')
 await wait(300);await clickTitle('适应画布（Home）');await wait(120)
 const debug=await page.evaluate(()=>{const canvas=document.querySelector('.chronicle-canvas').getBoundingClientRect();return [...document.querySelectorAll('[data-scene-id]')].every(e=>{const b=e.getBoundingClientRect();return b.left>=canvas.left-2&&b.right<=canvas.right+2&&b.top>=canvas.top-2&&b.bottom<=canvas.bottom+2})})
 assert.equal(debug,true)
 if(process.env.CHRONICLE_PREVIEW)await page.screenshot({path:resolve(process.env.CHRONICLE_PREVIEW)})
 check('labeled synthetic demo and selected machine, all nodes fit with inspector')
 const beforeZoom=await transform();await clickTitle('放大');assert.notEqual(await transform(),beforeZoom)
 const canvas=await page.$eval('.chronicle-canvas',e=>{const r=e.getBoundingClientRect();return {x:r.left+8,y:r.top+8}})
 await page.mouse.move(canvas.x,canvas.y);await page.mouse.down({button:'middle'});await page.mouse.move(canvas.x+80,canvas.y+36);await page.mouse.up({button:'middle'})
 assert.notEqual(await transform(),beforeZoom)
 await clickTitle('适应画布（Home）')
 check('zoom/pan/fit controls')
 await page.evaluate(()=>document.querySelector('#project-name')?.scrollIntoView({block:'center'}))
 await page.type('#project-name','演示项目');await page.type('#scene-note','检验镜头证据')
 await text('演示项目')
 await page.click('#manual-stage');await selectText('蒸汽','[role="option"]')
 await selectValue('阶段线索筛选','蒸汽')
 assert.ok(await nodeCount()>=2)
 await selectValue('项目筛选','演示项目');await page.waitForFunction(()=>document.querySelectorAll('[data-scene-id]').length===1)
 assert.ok(await nodeCount()===1)
 await page.click('button[aria-label="重置筛选"]');await page.waitForFunction(n=>document.querySelectorAll('[data-scene-id]').length===n,{},demoCount)
 check('actual Base UI stage, project filters, reset, and annotation')
 await page.evaluate(()=>{const b=[...document.querySelectorAll('.source-row')].find(e=>e.textContent.includes('机器槽位变化'));b?.scrollIntoView({block:'center'})})
 const row=await page.waitForFunction(()=>[...document.querySelectorAll('.source-row')].find(e=>e.textContent.includes('机器槽位变化'))||false)
 await row.asElement().click();await text('槽位快照差分不是服务端加工配方证明')
 await text('铁锭');await selectText('返回片段')
 check('click raw event, inspect actual before/after slot, return to scene')
 await page.evaluate(()=>{const b=[...document.querySelectorAll('.inspector-float button')].find(e=>e.innerText==='导出片段');b?.scrollIntoView({block:'center'})})
 await selectText('导出片段','.inspector-float button')
 for(let i=0;i<30&&!readdirSync(downloadDir).some(f=>f.endsWith('.csv'));i++)await wait(100)
 const csvName=readdirSync(downloadDir).find(f=>f.endsWith('.csv'))
 assert.ok(csvName);assert.ok(csvName.includes('DEMO'))
 const csv=readFileSync(join(downloadDir,csvName),'utf8');assert.ok(csv.includes('演示项目'));assert.ok(csv.includes('correlated'))
 check('real download of selected UTF-8 camera CSV with evidence and annotations')
 await selectText('镜头清单','nav button');await page.waitForSelector('[aria-label="镜头清单"]')
 assert.ok(await page.$$eval('.archive-table tbody tr',els=>els.length)>0)
 await selectText('原始事件','nav button');await page.waitForSelector('[aria-label="原始事件列表"]')
 assert.equal(await page.$$eval('.archive-table tbody tr',els=>els.length),fixture.length)
 await selectText('会话档案','nav button');await page.waitForSelector('[aria-label="会话档案列表"]')
 assert.equal(await page.$$eval('.archive-table tbody tr',els=>els.length),2)
 await page.click('.archive-table tbody tr:first-child button:last-child')
 await page.waitForSelector('[data-scene-id]')
 assert.ok(await nodeCount()<demoCount)
 check('all four workspaces, drill into a specific session')
 await importFileList(files)
 await page.waitForFunction(()=>document.body.innerText.includes('导入 18 项'))
 assert.equal(await nodeCount(),demoCount);assert.equal(await page.evaluate(()=>document.body.innerText.includes('演示数据 · 非实际游戏记录')),false)
 await text('1 项提示')
 check('real local file import, multi-session and partial-line diagnostic; demo replaced')
 await importFileList(files);await text('18 项重复');assert.equal(await nodeCount(),demoCount)
 if(await page.$('[role=dialog]')){await selectText('完成');await page.waitForFunction(()=>!document.querySelector('[role=dialog]'))}
 check('duplicate import does not duplicate timeline')
 await importFileList([oldOnDisk]);await text('不兼容旧版日志');await selectText('完成')
 assert.equal(await nodeCount(),demoCount)
 check('v1 input explicitly rejected, current data preserved')
 // Real import archive is selected through the directory input, not read via app internals.
 await importFileList([fixtureDir],true);await text('18 项重复')
 assert.equal(await nodeCount(),demoCount)
 if(await page.$('[role=dialog]')){await selectText('完成');await page.waitForFunction(()=>!document.querySelector('[role=dialog]'))}
 check('recursive folder picker imports nested JSONL files')
 const search=await page.waitForSelector('input[aria-label="搜索记录"]');await search.click();await page.type('input[aria-label="搜索记录"]','铜矿石');await page.waitForFunction(()=>document.querySelectorAll('[data-scene-id]').length===1)
 const one=await page.$eval('[data-scene-id]',e=>e.textContent);assert.ok(one.includes('铜矿石'))
 await page.click('button[aria-label="清除搜索"]');await page.waitForFunction(n=>document.querySelectorAll('[data-scene-id]').length===n,{},demoCount)
 check('query filtering and clearing restore dataset')
 // Label a real imported fixture, refresh and reimport; labels persist in localStorage.
 await page.evaluate(()=>[...document.querySelectorAll('[data-scene-id]')].find(e=>e.textContent.includes('锻造锤'))?.click())
 await page.waitForSelector('#project-name')
 await page.evaluate(()=>document.querySelector('#project-name')?.scrollIntoView({block:'center'}))
 await page.type('#project-name','生产线A')
 await page.goto(url);await text('导入你的发展记录');await importFileList(files);await page.waitForSelector('[data-scene-id]')
 await page.evaluate(()=>[...document.querySelectorAll('[data-scene-id]')].find(e=>e.textContent.includes('锻造锤'))?.click())
 await page.waitForSelector('#project-name');assert.equal(await page.$eval('#project-name',e=>e.value),'生产线A')
 check('annotations persist across refresh and reimport')
 await page.click('button[aria-label="导出"]');await selectText('导出发展摘要','[role="menuitem"]')
 for(let i=0;i<30&&!readdirSync(downloadDir).some(f=>f.endsWith('.md'));i++)await wait(100)
 const summaryName=readdirSync(downloadDir).find(f=>f.endsWith('.md'));assert.ok(summaryName)
 const summary=readFileSync(join(downloadDir,summaryName),'utf8');assert.ok(summary.includes('生产线A'));assert.ok(summary.includes('回放钟'));assert.ok(summary.includes('关联推断'))
 check('actual multi-session summary download')
 // Verify the new v2.1 storage and carried-inventory evidence actually rendered.
 const storageFile=join(working,'storage-v21.jsonl')
 const chest={container_kind:'chest',container_name:'演示箱子窗口',window_id:44,association:'recent_matching_local_click_unverified_position',candidate_block_x:25,candidate_block_y:67,candidate_block_z:42,candidate_block_dim:0}
 const invStack=(count)=>({item:'fixture:storage_item',meta:1,display_name:'演示储物',count})
 const baserow=(seq,type,data)=>({v:2,session:'STORAGE-FIXTURE',seq,type,session_ms:seq*1000,utc_ms:1800000000000+seq*1000,position:{x:25,y:68,z:41,dim:0},replay:{recording:true,replay_file:'storage-fixture.mcpr',replay_ms:seq*1000+100},data})
 writeFileSync(storageFile,[
  baserow(1,'container_gui_open_observed',chest),
  baserow(2,'container_slot_baseline_observed',{...chest,slots:[{slot:0,role:'storage',stack:invStack(7)}]}),
  baserow(3,'container_slot_delta_observed',{...chest,changes:[{slot:0,role:'storage',before:invStack(7),after:invStack(5)}]}),
  baserow(4,'inventory_delta_observed',{...invStack(2),before_count:0,delta:2,inventory_scope:'main_armor_cursor',settle_sample_count:3}),
  baserow(5,'container_gui_close_observed',chest)
 ].map(row=>JSON.stringify(row)).join('\n')+'\n')
 await page.goto(url);await text('导入你的发展记录');await importFileList([storageFile]);await page.waitForSelector('[data-scene-id]')
 assert.equal(await nodeCount(),2)
 await selectValue('类别筛选','储物 (1)');await page.waitForFunction(()=>document.querySelectorAll('[data-scene-id]').length===1)
 await page.click('[data-scene-id]');await text('基线单槽最大 7');await text('槽位快照累计变化')
 const storageSummary=await page.$eval('[aria-label="片段观察汇总"]',e=>e.innerText)
 assert.ok(storageSummary.includes('储物槽')&&storageSummary.includes('演示储物')&&storageSummary.includes('不计入增减'))
 await page.evaluate(()=>[...document.querySelectorAll('.source-row')].find(e=>e.textContent.includes('打开储物界面'))?.scrollIntoView({block:'center'}))
 const storageRow=await page.waitForFunction(()=>[...document.querySelectorAll('.source-row')].find(e=>e.textContent.includes('打开储物界面'))||false)
 await storageRow.asElement().click();await text('候选坐标（未确认）');await text('近期点击')
 assert.ok(!(await page.$eval('.inspect-content',e=>e.innerText)).includes('目标坐标'))
 await selectText('返回片段')
 check('v2.1 storage window, baseline, candidate coordinates and category filter')
 await page.click('button[aria-label="重置筛选"]');await page.waitForFunction(()=>document.querySelectorAll('[data-scene-id]').length===2)
 await page.evaluate(()=>[...document.querySelectorAll('[data-scene-id]')].find(e=>e.textContent.includes('演示储物'))?.click())
 await text('主物品栏、盔甲栏与光标（稳定采样）')
 check('v2.1 carried-stack-inclusive scope shown without retroactive v2.0 correction')
 const netFile=join(working,'role-net-v21.jsonl')
 const machineData={machine_name:'演示角色净差机',machine_meta_id:112,block_x:25,block_y:67,block_z:42,block_dim:0}
 const mr=(seq,data)=>({...baserow(seq,'machine_slot_delta_observed',{...machineData,...data}),session:'ROLE-NET-FIXTURE'})
 writeFileSync(netFile,[
  mr(1,{slot_topology_stable:true,changes:[{role:'input',before:invStack(5),after:null},{role:'input',before:null,after:invStack(5)}],role_net_changes:[]}),
  mr(2,{slot_topology_stable:true,changes:[{role:'input',before:invStack(5),after:null}],role_net_changes:[{role:'input',...invStack(4),before_count:5,after_count:4,delta:-1}]}),
  mr(3,{slot_topology_stable:false,changes:[{role:'output',before:null,after:invStack(64)}],role_net_changes:[]})
 ].map(row=>JSON.stringify(row)).join('\n')+'\n')
 await page.goto(url);await text('导入你的发展记录');await importFileList([netFile]);await page.waitForSelector('[data-scene-id]')
 await page.click('[data-scene-id]');await text('同角色无净变化');await text('拓扑不可比')
 const aggregate=await page.$eval('.observation-table',e=>e.innerText)
 assert.ok(aggregate.includes('演示储物')&&aggregate.includes('1')&&!aggregate.includes('64'))
 assert.ok(!aggregate.includes('输出槽'))
 check('2.1 role-level net overrides raw slot reshuffle and excludes topology-reset counts')
 await page.setViewport({width:390,height:844});await wait(300)
 assert.ok(await page.$eval('main',e=>e.getBoundingClientRect().width<=390))
 await page.click('button[aria-label="关闭详情"]');await selectText('镜头清单','nav button');await page.waitForSelector('.archive-table')
 check('mobile-size navigation and inspector dismissal')
 await page.setViewport({width:1440,height:900})
 // 2.2 chapter candidates must remain in one session even if connection aliases match.
 const projectFile=join(working,'project-v22.jsonl'),mat=(count)=>({item:'fixture:chapter_brick',meta:0,display_name:'演示砖材',count})
 const alias={workspace_id:'synthetic-workspace',world_scope_id:'synthetic-same-alias',world_scope_kind:'multiplayer_alias',world_scope_confidence:'connection_alias_only'}
 const pr=(session,seq,type,t,data)=>({v:2,session,seq,type,session_ms:t,utc_ms:1750000000000+(session==='PROJECT-B'?1000000:0)+t,position:{x:30,y:64,z:30,dim:0},replay:{recording:true,replay_file:session+'.mcpr',replay_ms:t+100},data})
 const pd={machine_name:'演示章节机器',machine_meta_id:106,block_x:32,block_y:64,block_z:30,block_dim:0}
 const pc={container_name:'演示章节料斗',container_kind:'hopper',association:'exact_client_inventory_identity',block_x:31,block_y:64,block_z:30,block_dim:0,window_id:3}
 const projectRows=[
 pr('PROJECT-A',1,'session_start',0,alias),
 pr('PROJECT-A',2,'block_removal_observed',1000,{block_x:30,block_y:64,block_z:30,block_dim:0,before_block:'fixture:chapter_brick',before_meta:0,before_name:'演示砖材'}),
 pr('PROJECT-A',3,'inventory_delta_observed',1500,{...mat(4),before_count:0,delta:4}),
 pr('PROJECT-A',4,'container_slot_delta_observed',4000,{...pc,changes:[{role:'storage',before:null,after:mat(4)}]}),
 pr('PROJECT-A',5,'machine_slot_delta_observed',6000,{...pd,changes:[{role:'input',before:null,after:mat(4)}]}),
 pr('PROJECT-A',6,'block_placement_observed',130000,{block_x:32,block_y:64,block_z:30,block_dim:0,after_block:'fixture:chapter_brick',after_meta:0,after_name:'演示砖材'}),
 pr('PROJECT-A',7,'multiblock_structure_observed',140000,{...pd,structure_formed:true,physical_topology_verified:false}),
 pr('PROJECT-B',1,'session_start',0,alias),
 pr('PROJECT-B',2,'container_slot_delta_observed',1000,{...pc,changes:[{role:'storage',before:mat(5),after:mat(3)}]}),
 pr('PROJECT-B',3,'inventory_delta_observed',2000,{...mat(2),before_count:0,delta:2}),
 pr('PROJECT-B',4,'machine_slot_delta_observed',3000,{...pd,changes:[{role:'input',before:null,after:mat(2)}]})
 ]
 writeFileSync(projectFile,projectRows.map(r=>JSON.stringify(r)).join('\n')+'\n')
 await page.goto(url);await text('导入你的发展记录');await importFileList([projectFile]);await page.waitForSelector('[data-scene-id]')
 await selectText('项目章节','nav button');await text('候选发展章节')
 // The candidate row has a single adoption Button outside its details.
 const rowButton=await page.waitForFunction(()=>[...document.querySelectorAll('.project-suggestion')].find(e=>e.innerText.includes('演示砖材'))?.querySelector(':scope > button')||false)
 await rowButton.asElement().click();await text('确认新建项目')
 await page.click('#new-project-name',{clickCount:3});await page.keyboard.press('Backspace');await page.type('#new-project-name','演示施工项目')
 await selectText('确认建立项目');await text('1 个使用者确认的会话')
 await text('已确认会话范围');await text('章节与证据')
 check('2.2 automatic chapter candidate adoption starts with exactly one manual scope')
 await selectText('人工确认加入会话');await text('记录的别名线索相同（非同一世界证明）')
 assert.equal(await page.evaluate(()=>[...document.querySelectorAll('button')].find(b=>b.innerText.trim()==='确认加入')?.disabled),true)
 await page.click('[role="dialog"] input[type="checkbox"]');await selectText('确认加入')
 await text('2 个使用者确认的会话')
 await text('建议补充');await selectText('采纳本组')
 check('same alias does not auto-merge; explicit scope confirmation and proposal adoption')
 const phaseTrigger=await page.waitForSelector('button[aria-label^="调整阶段："]');const phaseLabel=await phaseTrigger.evaluate(e=>e.getAttribute('aria-label'))
 const chapterTitle=phaseLabel.slice('调整阶段：'.length)
 await phaseTrigger.click();await selectText('设备调试','[role="option"]')
 await text('人工校正')
 const beforeExclude=await page.$$eval('.chapter-phase .chapter-assignment',els=>els.length)
 const exclude=await page.waitForSelector('[aria-label='+JSON.stringify('排除片段：'+chapterTitle)+']')
 await exclude.click();await page.waitForFunction(n=>document.querySelectorAll('.chapter-phase .chapter-assignment').length===n-1,{},beforeExclude)
 await page.click('[aria-label="待归档片段"]')
 const restore=await page.waitForFunction(title=>[...document.querySelectorAll('[role="option"]')].find(e=>e.innerText.startsWith(title+' · '))||false,{timeout:20000},chapterTitle)
 await restore.asElement().click();await selectText('归入当前项目')
 await page.waitForFunction(n=>document.querySelectorAll('.chapter-phase .chapter-assignment').length===n,{},beforeExclude)
 check('manual phase correction, exclusion and restore')
 if(process.env.CHRONICLE_PROJECT_PREVIEW)await page.screenshot({path:resolve(process.env.CHRONICLE_PROJECT_PREVIEW)})
 await selectText('章节 Markdown');await selectText('证据 CSV')
 for(let i=0;i<40&&readdirSync(downloadDir).filter(f=>f.includes('chapters-')).length<2;i++)await wait(100)
 const chapterFiles=readdirSync(downloadDir).filter(f=>f.includes('chapters-'))
 assert.equal(chapterFiles.length,2)
 const chapterMd=readFileSync(join(downloadDir,chapterFiles.find(f=>f.endsWith('.md'))),'utf8'),chapterCsv=readFileSync(join(downloadDir,chapterFiles.find(f=>f.endsWith('.csv'))),'utf8')
 assert.ok(chapterMd.includes('演示施工项目')&&chapterMd.includes('PROJECT-A')&&chapterMd.includes('PROJECT-B')&&chapterMd.includes('源事件'))
 assert.ok(chapterCsv.includes('scope_manual_confirmed')&&chapterCsv.includes('replay_in_ms'))
 check('actual chapter Markdown and evidence CSV downloads with replay anchors')
 const relatedScene=await page.waitForFunction(()=>[...document.querySelectorAll('.chapter-title-button')].find(e=>e.innerText.includes('演示章节机器'))||false)
 await relatedScene.asElement().click();await text('相关观察 · 非真实物流路径')
 await text('不把其数量相加为制造量')
 check('related storage/machine observational evidence is inspectable, not asserted logistics')
 await page.goto(url);await text('导入你的发展记录');await importFileList([projectFile]);await page.waitForSelector('[data-scene-id]');await selectText('项目章节','nav button')
 await text('演示施工项目');await text('2 个使用者确认的会话')
 check('project scope and assignments persist after refresh and import')
 // New crafting transaction evidence is shown as explicit window net and
 // before/after grid evidence, never sum callback-reported quantities.
 const craftFile=join(working,'craft-v22.jsonl')
 writeFileSync(craftFile,JSON.stringify(pr('CRAFT-FIXTURE',1,'crafting_transaction_observed',1000,{item:'fixture:gear',meta:0,display_name:'演示齿轮',output:{item:'fixture:gear',meta:0,display_name:'演示齿轮'},callback_count:4,callback_reported_counts:[1,2,3,4],quantity_scope:'observed_net_local_inventory_not_crafting_receipt',player_output_before_count:0,player_output_after_count:4,player_output_net_delta:4,input_grid_before:[{slot:0,row:0,column:0,...mat(4)}],input_grid_after:[],input_grid_changes:[{slot:0,row:0,column:0,before:mat(4),after:null}]}))+'\n')
 await page.goto(url);await text('导入你的发展记录');await importFileList([craftFile]);await page.waitForSelector('[data-scene-id]')
 await page.click('[data-scene-id]');await text('演示齿轮')
 const craftRaw=await page.waitForFunction(()=>[...document.querySelectorAll('.source-row')].find(e=>e.innerText.includes('合成操作观察'))||false)
 await craftRaw.asElement().click();await text('回调堆叠样本');await text('不可累加为新增量');await text('窗口的物品栏净变化');await text('初始材料格')
 check('new crafting transaction raw grid and observed quantity cannot double-count callback stacks')
 assert.deepEqual(remote,[]);assert.deepEqual(errors,[])
 check('no external network requests or runtime errors')
 console.log('Browser smoke checks:',passed)
}finally{await browser.close()}
