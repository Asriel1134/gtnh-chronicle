"""Cross-layer release acceptance: packaged writer emits real v2 JSONL, and actual TS import & scene logic read it.
No game initialization is claimed. Java 8+ compiler, Node 22.12+/npm ci under viewer; run after official artifact build.
"""
import os,sys,shutil,subprocess,tempfile,json
from pathlib import Path
root=Path(__file__).resolve().parents[1]
jar=root/'dist'/'GTNH-Chronicle-2.2.0.jar'
jhome=Path(os.environ['JAVA_HOME']) if os.environ.get('JAVA_HOME') else None
def j(name):return str(jhome/'bin'/name) if jhome else name
with tempfile.TemporaryDirectory() as td:
 p=Path(td); subprocess.run([j('javac'),'-encoding','UTF-8','-cp',str(jar),'-d',td,str(root/'tests/StudioJourney.java')],check=True)
 dest=Path(subprocess.check_output([j('java'),'-cp',os.pathsep.join([str(jar),td]),'dev.chronicle.StudioJourney',td],text=True).strip().splitlines()[-1])
 assert dest.joinpath('events.jsonl').is_file() and dest.parents[1].joinpath('Chronicle-Studio.html').read_bytes()==root.joinpath('src/main/resources/review.html').read_bytes()
 manifest=json.loads(dest.joinpath('manifest.json').read_text());summary=json.loads(dest.joinpath('summary.json').read_text())
 assert manifest['v']==2 and manifest['written_events']==6 and summary['written_events']==6 and len(summary['highlights'])==2
 verifier="""
 import assert from 'node:assert/strict';import {readFileSync} from 'node:fs';
 import {parseLog} from './src/domain/archive.ts';import {deriveScenes} from './src/domain/deriveScenes.ts';
 const r=parseLog(readFileSync(process.argv[1],'utf8'));assert.equal(r.invalid,0);assert.equal(r.events.length,6);
 const scenes=deriveScenes(r.events),p=scenes.find(s=>s.kind==='production');assert.equal(p.evidence,'correlated');
 assert.equal(p.events.length,3);assert.equal(p.replayIn,1200);assert.equal(p.replayOut,3200);
 assert.ok(p.summary.includes('演示铁板')&&p.summary.includes('增 2')&&p.summary.includes('非完整产量'));assert.ok(scenes.some(s=>s.kind==='bookmark'));
 console.log('PASS packaged-Java writer -> local JSONL -> Studio parser -> traceable scene & exact replay times -> summary/HTML equality');
 """
 subprocess.run(['node','--import','tsx','--input-type=module','-e',verifier,str(dest/'events.jsonl')],cwd=root/'viewer',check=True)
