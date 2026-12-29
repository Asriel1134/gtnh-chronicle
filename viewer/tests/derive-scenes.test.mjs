import test from 'node:test';
import assert from 'node:assert/strict';
import {deriveScenes} from '../src/domain/deriveScenes.ts';
const row=(seq,type,t,d={},opts={})=>({v:2,session:opts.sid||'synthetic',seq,type,utc_ms:1_800_000_000_000+t,session_ms:t,position:{x:10,y:65,z:12,dim:0,...opts.pos},replay:{recording:true,replay_file:opts.file||'illustration.mcpr',replay_ms:opts.rt??t},data:d});
const m=(id,x=10)=>({machine_name:'蒸汽锻造锤',block_x:x,block_y:65,block_z:14,block_dim:0,machine_meta_id:id});
test('machine visual + subsequent inventory is correlation and never recipe completion',()=>{
 const s=deriveScenes([row(2,'machine_visual_state_observed',16000,{...m(112),active_visual:true}),row(3,'quest_baseline',20000,{count:8}),row(4,'machine_visual_state_observed',22000,{...m(112),active_visual:false}),row(5,'inventory_delta_observed',28000,{display_name:'铁板',delta:2,before_count:0,count:2})]);
 const p=s.find(x=>x.kind==='production');assert.equal(p.events.length,3);assert.equal(p.evidence,'correlated');assert.match(p.summary,/不能证明/);assert.equal(p.replayIn,16000);assert.equal(p.replayOut,28000);assert.match(s[1].summary,/不是本次完成/);
});
test('ambiguous adjacent machines, replay rollover, dimension change, long gap, disconnected link never create causal chain',()=>{
 for(const extra of ['ambiguous','dim','file','gap','offline','reset']){
 const xs=[row(1,'machine_visual_state_observed',1000,m(112))];if(extra==='ambiguous')xs.push(row(2,'machine_visual_state_observed',1500,m(113,12)));
 let o=extra==='dim'?{pos:{dim:1}}:extra==='file'?{file:'part2.mcpr'}:extra==='reset'?{rt:50}:{};
 const e=row(3,'inventory_delta_observed',extra==='gap'?20000:2000,{display_name:'铁板',delta:2},o);
 if(extra==='offline')e.replay={recording:false};xs.push(e);
 const pp=deriveScenes(xs);assert.equal(pp.some(x=>x.evidence==='correlated'),false,extra);}
});
test('group construction only locally, never certify formed multiblock from controller placement',()=>{
 const a=(i,x)=>row(i,'block_placement_observed',i*1000,{block_x:x,block_y:69,block_z:0,category:'controller'});
 const s=deriveScenes([a(1,3),a(2,6),a(3,62)]);assert.equal(s.length,2);assert.equal(s[0].events.length,2);assert.match(s[0].summary,/不等于结构已成型/);
});
test('recorded GUI slot observation remains independent of recipe and all rows preserved',()=>{
 const src=[row(1,'machine_gui_open_observed',0,m(112)),row(2,'machine_slot_delta_observed',1000,{...m(112),changes:[{slot:4,role:'output',before:null,after:{count:2}}]}),row(3,'bookmark',1250,{}),row(4,'machine_gui_close_observed',2000,m(112))];
 const s=deriveScenes(src);assert.equal(s.length,2);assert.equal(s[0].evidence,'observed');assert.match(s[0].summary,/输出/);
 assert.deepEqual(s.flatMap(z=>z.events.map(e=>e.seq)).sort((a,b)=>a-b),[1,2,3,4]);
});
test('two sessions never fuse and unsorted events sorted by seq',()=>{const a=row(8,'machine_visual_state_observed',100,m(112)),b=row(2,'machine_gui_open_observed',50,m(112)),c=row(1,'inventory_delta_observed',150,{delta:1},{sid:'another'});const s=deriveScenes([a,b,c]);assert.equal(s.length,2);assert.deepEqual(s[0].events.map(e=>e.seq),[2,8]);});
test('unknown is retained, not turned into verified event',()=>{const e=row(1,'future_signal',100,{});e.replay={recording:false};const s=deriveScenes([e]);assert.equal(s[0].kind,'other');assert.equal(s[0].replayIn,null);assert.equal(s[0].replayFile,null);});
test('formed state and pending outputs are only captioned as GUI observations',()=>{
 const s=deriveScenes([row(1,'multiblock_structure_observed',0,{...m(140),structure_formed:false}),row(2,'multiblock_structure_observed',950,{...m(140),structure_formed:true}),row(3,'machine_progress_observed',2000,{...m(140),progress_ticks:50,max_progress_ticks:200,pending_item_outputs:[{item:'fixture:steel',display_name:'钢锭',count:2}]})]);
 assert.equal(s.length,1);assert.match(s[0].summary,/未成型 → 已成型/);assert.match(s[0].summary,/50\/200 tick/);assert.match(s[0].summary,/钢锭（不等于已送出）/);
});
test('during a simultaneous machine observation storm do not infer a unique nearby source from truncated candidates',()=>{
 const e=[row(1,'machine_visual_state_observed',1000,m(112,10))];
 for(let i=2;i<134;i++)e.push(row(i,'machine_visual_state_observed',1000,m(112,i===133?9:1000+i*10)));
 e.push(row(134,'inventory_delta_observed',1200,{display_name:'铜板',delta:1}));
 assert.equal(deriveScenes(e).at(-1).evidence,'observed');
});

test('explicit route discontinuity splits tracks and clears old attribution candidates',()=>{
 const a=row(1,'route_sample',100,{}),b=row(2,'machine_visual_state_observed',200,m(112)),c=row(3,'route_sample',1000,{new_segment:true,gap:'discontinuity_or_fast_travel'}),d=row(4,'inventory_delta_observed',1350,{display_name:'铁板',delta:2});
 const s=deriveScenes([a,b,c,d]);assert.equal(s.filter(x=>x.events.some(e=>e.type==='route_sample')).length,2);assert.ok(!s.some(x=>x.evidence==='correlated'));
});
