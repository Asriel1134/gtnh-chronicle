"""Packaged-JAR oversized event canary. Preserves event type/identity, reports compaction, no broken JSON."""
import json, os, subprocess, tempfile
from pathlib import Path
root=Path(__file__).resolve().parents[1]; jar=root/'dist/GTNH-Chronicle-2.2.0.jar'
home=os.environ.get('JAVA_HOME')
def java(name):return str(Path(home)/'bin'/name) if home else name
with tempfile.TemporaryDirectory() as d:
    subprocess.run([java('javac'),'-encoding','UTF-8','-cp',str(jar),'-d',d,str(root/'tests/RowBudget.java')],check=True)
    session=Path(subprocess.check_output([java('java'),'-cp',os.pathsep.join([str(jar),d]),'dev.chronicle.RowBudget',d],text=True).strip().splitlines()[-1])
    event=json.loads((session/'events.jsonl').read_text(encoding='utf-8'))
    manifest=json.loads((session/'manifest.json').read_text(encoding='utf-8'))
    assert manifest['v']==2 and manifest['written_events']==1 and manifest['oversize_compacted_attempts']==1 and manifest['dropped_queue_full']==0
    assert event['type']=='quest_completion_observed' and event['data']['quest_id']=='fixture' and event['data']['title']=='大型测试任务'
    assert event['data']['details_truncated'] is True and event['data']['reason']=='oversize_row' and 'conditions' not in event['data']
    print('PASS oversized 122880-char event -> labelled, exact type & key fields, valid JSON, manifest, no omitted event')
