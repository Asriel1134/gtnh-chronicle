"""Run v2.2 focused Travel/Production observer regression fixtures.
Usage: python tests/test_travel_production.py [dist/GTNH-Chronicle-2.2.0.jar]
Pass the final JAR to verify packaged bytecode. Without an arg test source directly.
No Minecraft process/server or user data is accessed. ECJ is test compiler only.
"""
from pathlib import Path
import os,subprocess,sys,tempfile
root=Path(__file__).resolve().parents[1]; deps=root/'.build/deps'
compiler=Path(os.getenv('CHRONICLE_ECJ',str(deps/'ecj.jar'))).resolve()
if len(sys.argv)>1: source=[]; cp=str(Path(sys.argv[1]).resolve())
else:
    source=list((root/'src/main/java/dev/chronicle').glob('*.java'))
    cp=os.pathsep.join(str(deps/n) for n in ['forge.jar','guava.jar','log4j-api.jar'])
fixtures=list((root/'tests/game-fixtures').rglob('*.java'))
with tempfile.TemporaryDirectory(prefix='chronicle-travel-production-') as t:
    subprocess.run(['java','-jar',str(compiler),'-8','-proc:none','-nowarn','-encoding','UTF-8','-classpath',cp,'-d',t,*map(str,source+fixtures)],check=True)
    for klass in ('TravelAdapterCheck','ProductionAdapterCheck','MultiblockDiagnosticsCheck'):
        subprocess.run(['java','-cp',t+os.pathsep+cp,'dev.chronicle.'+klass],check=True)
