import test from 'node:test'
import assert from 'node:assert/strict'
import { demoEvents } from '../src/domain/demo'
import { deriveScenes } from '../src/domain/deriveScenes'
import { eventId,exportShots,formatMs,getSessions,mergeEvents,parseLog,readLogs,replayBounds,shotSuggestion,validateAnnotations } from '../src/domain/archive'
import { DEFAULT_FILTERS,filterEvents,projects,sceneByEvent,sceneFilter } from '../src/domain/filter'
import { stageHints,sceneStages } from '../src/domain/stage'
const rows=demoEvents()
const scenes=deriveScenes(rows)
const machine=scenes.find(s=>s.kind==='production')!
const quest=scenes.find(s=>s.events.some(e=>e.type==='quest_completion_observed'))!
test('strict v2 parse supports BOM, Windows CRLF and partial line errors',()=>{
 const invalid={...rows[0],v:1};const text='\uFEFF'+[JSON.stringify(rows[0]),JSON.stringify(invalid),'{bad line',JSON.stringify(rows[1])].join('\r\n')
 const report=parseLog(text)
 assert.equal(report.events.length,2);assert.equal(report.invalid,2)
 assert.match(report.issues[0].message,/不兼容旧版/)
 assert.equal(report.issues[1].line,3)
})
test('rejects malformed shapes and invalid derived dates',()=>{
 const invalid=[{...rows[0],session:''},{...rows[0],data:[]},{...rows[0],seq:NaN},{...rows[0],utc_ms:-8.64e15,session_ms:9999}]
 assert.equal(parseLog(invalid.map(v=>JSON.stringify(v)).join('\n')).invalid,4)
})
test('duplicate imports retain first version and isolate session keys',()=>{
 const result=mergeEvents([rows[0]],[rows[0],{...rows[0],data:{other:1}},rows.find(r=>r.session!==rows[0].session)!])
 assert.equal(result.duplicates,2);assert.equal(result.conflicts,1);assert.equal(result.added,1)
 assert.equal(result.events.length,2);assert.deepEqual(result.events[0],rows[0])
})
test('recursive selection only reads JSONL, not .mcpr, keeps independent files',async()=>{
 const one=new File([JSON.stringify(rows[0])],'events.jsonl'),two=new File([JSON.stringify(rows[1])],'second.JSONL'),binary=new File(['dummy'],'big.mcpr')
 const report=await readLogs([one,binary,two])
 assert.equal(report.fileCount,2);assert.equal(report.events.length,2);assert.equal(report.invalid,0)
})
test('sessions recover precise chronological start, closure and file identity',()=>{
 const sessions=getSessions([...rows].reverse())
 assert.equal(sessions.length,2)
 assert.equal(sessions[0].start,rows[0].utc_ms)
 assert.equal(sessions[0].duration,32000)
 assert.ok(sessions.every(s=>s.closed&&s.replayFiles.length===1))
})
test('camera suggestion never crosses observed anchor bound for that file and session',()=>{
 const bound=replayBounds(rows),suggestion=shotSuggestion(machine,bound)!
 assert.equal(suggestion.file,machine.replayFile)
 assert.ok(suggestion.in<=machine.replayIn!&&suggestion.out>=machine.replayOut!)
 assert.ok(suggestion.out<=Math.max(...rows.filter(e=>e.session===machine.session&&e.replay?.replay_file===machine.replayFile).map(e=>e.replay!.replay_ms as number)))
 const unlinked=scenes.find(s=>!s.replayFile)!
 assert.equal(shotSuggestion(unlinked,bound),null)
})
test('CSV escapes quotes/formula injection and retains evidence IDs and fields',()=>{
 const csv=exportShots([machine],{[machine.id]:{project:'=BAD()',note:'x,"quoted"',stage:'Steam'}},replayBounds(rows))
 assert.match(csv,/"'=BAD\(\)"/);assert.match(csv,/"x,""quoted"""/)
 assert.match(csv,/"source_event_seq"/);assert.match(csv,/"correlated"/);assert.match(csv,/"Steam"/)
 assert.ok(!csv.includes('<script'))
})
test('stage hints use only explicit quest/milestone data, no machine tier guess',()=>{
 assert.deepEqual(stageHints(machine),[])
 assert.deepEqual(stageHints(quest),['Steam'])
 assert.deepEqual(sceneStages(machine,{project:'A',note:'',stage:'HV'}),['HV'])
 assert.deepEqual(sceneStages(quest,{project:'A',note:'',stage:'not-real'}),['Steam'])
})
test('stage, search, category, project and session filters compose',()=>{
 const a={[machine.id]:{project:'蒸汽区',note:'剪辑 #1',stage:'Steam'},[quest.id]:{project:'任务区',note:''}}
 const f={...DEFAULT_FILTERS,query:'铁板',kind:'production' as const,stage:'Steam',session:machine.session,project:'project:蒸汽区',linkedOnly:true}
 const result=sceneFilter(scenes,a,f)
 assert.deepEqual(result.map(s=>s.id),[machine.id])
 assert.equal(filterEvents(rows,result,f).length,machine.events.length)
 assert.equal(sceneByEvent(scenes).get(eventId(machine.events[0]))?.id,machine.id)
 assert.deepEqual(projects(a,scenes),['任务区','蒸汽区'].sort((a,b)=>a.localeCompare(b,'zh-CN')))
})
test('unlinked filter excludes missing file, and unknown stages remain available',()=>{
 assert.ok(sceneFilter(scenes,{}, {...DEFAULT_FILTERS,linkedOnly:true}).every(s=>s.replayFile))
 assert.ok(sceneFilter(scenes,{}, {...DEFAULT_FILTERS,stage:'unknown'}).some(s=>s.id===machine.id))
 assert.ok(!sceneFilter(scenes,{}, {...DEFAULT_FILTERS,stage:'unknown'}).some(s=>s.id===quest.id))
})
test('annotation import is bounded and does not trust arbitrary object values',()=>{
 const clean=validateAnnotations(JSON.parse('{"__proto__":{"project":"x","note":"y"},"bad":123,"a":{"project":"test","note":"notes","stage":"Steam"}}'))
 assert.equal(clean.bad,undefined);assert.equal(clean.a.stage,'Steam')
 assert.equal(Object.getPrototypeOf(clean),null)
})
test('format exact milliseconds, times over an hour, and missing value',()=>{
 assert.equal(formatMs(28968,true),'00:28.968')
 assert.equal(formatMs(3700001,true),'01:01:40.001')
 assert.equal(formatMs(null),'—')
})
