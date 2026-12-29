#!/usr/bin/env python3
"""Runtime-check packaged classes against real Forge API tick events and SRG fixtures.

No Minecraft, BetterQuesting, or ReplayMod boot is claimed by this test.
Fixtures in tests/forge-smoke/java are used ONLY on the separate test
classpath. The actual release JAR is the program under test.
"""
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import build

def main():
    forge, ecj = build.get_deps(offline=False)
    guava, = build.get_deps(offline=False,pins={'guava.jar': ('https://repo.maven.apache.org/maven2/com/google/guava/guava/17.0/guava-17.0.jar','8c36a80ea613d0b6b8040a17cf837c5bbe3677bc1b06a058a6c174fdb787ebbc')})
    asm, logapi = build.get_deps(offline=False,pins={
        'asm-all.jar': ('https://repo.maven.apache.org/maven2/org/ow2/asm/asm-all/5.0.3/asm-all-5.0.3.jar','09d44e6adddaab9fd89ea3164c439f71c755769fa8d3a940352ab3d2003b98ff'),
        'log4j-api.jar': ('https://repo.maven.apache.org/maven2/org/apache/logging/log4j/log4j-api/2.0-beta9/log4j-api-2.0-beta9.jar','eb0ca9bdd938f80711152a758d6bc331a8b0d769199d457294dc67ed03f73498')})
    jar=build.OUTPUT/build.NAME
    build.verify_jar(jar)
    java=shutil.which('java')
    tests=sorted((build.ROOT/'tests/forge-smoke/java').rglob('*.java'))
    with tempfile.TemporaryDirectory(prefix='chronicle-smoke-',dir=build.ROOT/'.build') as tmp:
        work=Path(tmp)
        classes=work/'classes'
        world=work/'fixture-gamedir'
        classes.mkdir();world.mkdir()
        # Synthetic, immutable existing schema-v2 log and old viewer must remain untouched.
        old_root=world/'gtnh-chronicle/v2'
        old_session=old_root/'sessions'/'fixture-v20'
        old_session.mkdir(parents=True)
        old_log=old_session/'events.jsonl'; old_viewer=old_root/'Chronicle-Studio-2.0.0.html'
        old_bytes=b'{"v":2,"session":"fixture-v20","seq":1,"type":"session_start"}\n'
        old_log.write_bytes(old_bytes); old_viewer.write_bytes(b'fixture prior viewer')
        # The release JAR precedes all fixtures. No Forge APIs are stubbed.
        cp=os.pathsep.join(str(p) for p in (jar,forge,guava,asm,logapi))
        subprocess.run([java,'-jar',str(ecj),'-1.8','-proc:none','-encoding','UTF-8','-classpath',cp,'-d',str(classes)]+[str(p) for p in tests],check=True)
        cp=os.pathsep.join(str(p) for p in (jar,forge,guava,asm,logapi,classes))
        subprocess.run([java,'-cp',cp,'dev.chronicle.FMLScan',str(jar)],check=True)
        subprocess.run([java,'-cp',cp,'dev.chronicle.ForgeSmoke',str(world)],check=True)
        sessions=list((world/'gtnh-chronicle/sessions').iterdir())
        assert len(sessions)==1, f'expected exactly one fixture session, got {sessions}'
        manifest=json.loads((sessions[0]/'manifest.json').read_text('utf-8'))
        rows=[json.loads(r) for r in (sessions[0]/'events.jsonl').read_text('utf-8').splitlines()]
        assert manifest['v']==2 and manifest['version']==build.VERSION
        assert all(r['v']==2 and 'schema' not in r for r in rows)
        assert (world/'gtnh-chronicle/Chronicle-Studio.html').read_bytes()==build.VIEWER.read_bytes()
        assert old_log.read_bytes()==old_bytes and old_viewer.read_bytes()==b'fixture prior viewer'
        assert list((old_root/'sessions').iterdir())==[old_session]
        assert [r['seq'] for r in rows]==list(range(1,len(rows)+1))
        assert all(r['session']==manifest['session'] for r in rows)
        assert all(r['session_ms']>=0 for r in rows)
        assert all(a['session_ms']<=b['session_ms'] for a,b in zip(rows,rows[1:]))
        assert manifest['written_events']==len(rows) and manifest['dropped_queue_full']==0
        summary=json.loads((sessions[0]/'summary.json').read_text('utf-8'))
        assert summary['v']==2 and summary['session']==manifest['session']
        assert summary['written_events']==len(rows) and sum(summary['types'].values())==len(rows)
        deltas=[r['data'] for r in rows if r['type']=='inventory_delta_observed' and r['data'].get('item')=='fixture:new_machine']
        assert [(d['before_count'],d['count'],d['delta']) for d in deltas]==[(0,2,2),(2,1,-1)], deltas
        assert sum(r['type']=='inventory_first_observed' and r['data'].get('item')=='fixture:new_machine' for r in rows)==1
        assert all(d.get('attribution')=='unknown_no_causal_transaction' for d in deltas)
        print('JSONL validated with Python: sequence, session identity, monotonic time, counts, no drops, stable viewer exact bytes and old schema-v2 files unchanged.')

if __name__=='__main__':main()
