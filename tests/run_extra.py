"""Run packaged (not source-only) Game, Tech, and journal edge-case checks."""
from pathlib import Path
import csv, json, os, subprocess, tempfile
root=Path(__file__).resolve().parents[1]
ecj=root/'.build/deps/ecj.jar'
jar=root/'dist/GTNH-Chronicle-2.2.0.jar'
with tempfile.TemporaryDirectory() as t:
    tmp=Path(t)
    for sub,name in [('game-fixtures','GameAdapterCheck'),('exploration-fixtures','ExplorationScopeCheck'),('tech','TechTest'),('JournalStress.java','JournalStress')]:
        work=tmp/name;work.mkdir()
        src=root/'tests'/sub
        files=list(src.rglob('*.java')) if src.is_dir() else [src]
        subprocess.run(['java','-jar',str(ecj),'-1.8','-proc:none','-encoding','UTF-8','-classpath',str(jar),'-d',str(work)]+[str(x) for x in files],check=True)
        (tmp/'isolated-world-scope').mkdir(exist_ok=True)
        cmd=['java','-cp',os.pathsep.join(map(str,[jar,work])),'dev.chronicle.'+name]
        if name=='JournalStress':
            out=subprocess.check_output(cmd+[t],text=True)
            session=Path(out.strip().splitlines()[-1]);manifest=json.loads((session/'manifest.json').read_text(encoding='utf-8'))
            rows=[json.loads(x) for x in (session/'events.jsonl').read_text(encoding='utf-8').splitlines()]
            with (session/'shots.csv').open(encoding='utf-8-sig',newline='') as f: cues=list(csv.DictReader(f))
            assert manifest['v']==2 and all(row['v']==2 for row in rows)
            assert len(rows)==len(cues)==manifest['written_events']
            assert len(rows)+manifest['dropped_queue_full']==25000
            summary=json.loads((session/'summary.json').read_text(encoding='utf-8'))
            assert summary['v']==2 and summary['session']==manifest['session']
            assert summary['written_events']==len(rows) and summary['dropped_queue_full']==manifest['dropped_queue_full']
            assert summary['types']['bookmark']==len(rows) and len(summary['highlights'])==min(200,len(rows))
            assert summary['extra_highlights_omitted']==max(0,len(rows)-200) and summary['replay_ranges']==[]
            assert all(a['seq']<b['seq'] and a['session_ms']<=b['session_ms'] for a,b in zip(rows,rows[1:]))
            assert all(x['label']=="'=2+2" for x in cues)
            assert rows[0]['data']['note']=='双"引号\n反斜线\\😀'
            assert (session.parents[1]/'Chronicle-Studio.html').is_file()
            print('PASS journal pressure accounting, CSV formula neutralization, Unicode JSON roundtrip, read-only failure handling & viewer extraction.')
        else:
            subprocess.run(cmd + ([str(tmp/'isolated-world-scope')] if name=='ExplorationScopeCheck' else []),check=True)
            if name=='GameAdapterCheck':
                # GameAdapterCheck invokes StorageInventoryCheck.run() internally.
                for additional in ('ProductionAdapterCheck','TravelAdapterCheck','MultiblockDiagnosticsCheck'):
                    subprocess.run(cmd[:-1]+['dev.chronicle.'+additional],check=True)

