#!/usr/bin/env python3
"""Package a verified Chronicle v2 source tree; do not export local sessions, caches, or earlier binaries."""
import hashlib, json, os, shutil, stat, sys, zipfile
from pathlib import Path
from xml.sax.saxutils import escape
ROOT=Path(__file__).resolve().parents[1]; VER='2.2.0'
OUT=ROOT/'release'/'ship'; OUT.mkdir(parents=True,exist_ok=True)
PREFIX='GTNH-Chronicle-'+VER
JAR=ROOT/'dist'/(PREFIX+'.jar')
VIEW=ROOT/'src/main/resources/review.html'
if not JAR.is_file() or not VIEW.is_file():sys.exit('Build both release components first')
with zipfile.ZipFile(JAR) as jar:
    assert jar.testzip() is None and jar.read('review.html')==VIEW.read_bytes()
    meta=json.loads(jar.read('mcmod.info'))[0]; assert meta['version']==VER
assert 'chronicle-schema' in VIEW.read_text(encoding='utf-8')[:12000]
README=['README.zh-CN.md','SCHEMA.zh-CN.md','VERIFICATION.zh-CN.md','BUILDING.md']
TOP=README+['.gitignore','addon.gradle','build.gradle','gradle.properties','gradlew','gradlew.bat','settings.gradle','repositories.gradle','dependencies.gradle','build.py','smoke.py']
folders=['src','gtnhShared','gradle','licenses','tests','tools','viewer']
files=[ROOT/p for p in TOP]
for folder in folders:
    for parent,ds,fs in os.walk(ROOT/folder):
        ds[:]=[d for d in ds if d not in {'node_modules','.npm-cache','.git','.gradle','dist','build','__pycache__','test-results','playwright-report','artifacts','.playwright','screenshots'} and not d.startswith('.')]
        for f in fs:
            p=Path(parent)/f
            if f.startswith('.') or f=='test_review.py' or p.suffix.lower() in {'.pyc','.mcpr','.zip','.log','.class','.png','.jpg','.webp','.jsonl'}:continue
            if p.suffix.lower()=='.jar' and p.name!='gradle-wrapper.jar':continue
            files.append(p)
for p in ('research/ADAPTER-SOURCES.md','research/BUILD-TOOLCHAIN.txt','research/BUILD-TASKS.txt','research/tech-provenance.json','research/QUEST-DETAILS.zh-CN.md','research/CAPTURE-V2.md','research/CAPTURE-V2.zh-CN.md','research/CAPTURE-V21-PRODUCTION.zh-CN.md','research/INVENTORY-STORAGE-V21.zh-CN.md','research/CRAFTING-MINING-V22.zh-CN.md','research/QUEST-REWARDS-AND-MULTIBLOCKS-V22.zh-CN.md','research/EXPLORATION-WORLD-SCOPE-V22.zh-CN.md','research/TOOL-CAPTURE-V22.zh-CN.md'):
    if (ROOT/p).is_file():files.append(ROOT/p)
def add(z,p,name):
    zi=zipfile.ZipInfo(PREFIX+'-Source/'+name,(1980,1,1,0,0,0))
    zi.create_system=3;zi.external_attr=(0o100755 if p.name=='gradlew' else 0o100644)<<16
    zi.compress_type=zipfile.ZIP_DEFLATED; z.writestr(zi,p.read_bytes(),compresslevel=9)
def sha(p):return hashlib.sha256(p.read_bytes()).hexdigest()
zout=OUT/(PREFIX+'-Source.zip')
with zipfile.ZipFile(zout,'w') as z:
    for p in sorted(set(files)):add(z,p,p.relative_to(ROOT).as_posix())
    add(z,JAR,'dist/'+JAR.name)
with zipfile.ZipFile(zout) as z:
    assert z.testzip() is None
    assert not any('/node_modules/' in s or s.endswith(('.mcpr','.jsonl')) or 'library-read-' in s for s in z.namelist())
    assert all(not s.startswith('/') and '..' not in s.split('/') for s in z.namelist())
    filecount=len(z.namelist())
shutil.copyfile(JAR,OUT/JAR.name)
shutil.copyfile(VIEW,OUT/'Chronicle-Studio.html')
result={p.name:{'size':p.stat().st_size,'sha256':sha(p)} for p in sorted(OUT.iterdir()) if p.suffix in {'.zip','.jar','.html'}}
result[zout.name]['files']=filecount
(OUT/'checksums.json').write_text(json.dumps(result,indent=2)+'\n',encoding='utf-8');print(json.dumps(result,indent=2))
