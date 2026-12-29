"""Exact recorder ToolCapture fixtures; no full game or private data.
Usage: python tests/test_tool_capture.py [dist/GTNH-Chronicle-2.2.0.jar]"""
from pathlib import Path
import os, subprocess, sys, tempfile
root=Path(__file__).resolve().parents[1]; deps=root/'.build/deps'
java=os.getenv('CHRONICLE_JAVA','java')
compiler=Path(os.getenv('CHRONICLE_ECJ',str(deps/'ecj.jar'))).resolve()
if len(sys.argv)>1:
    source=[]; cp=str(Path(sys.argv[1]).resolve())
else:
    source=list((root/'src/main/java/dev/chronicle').glob('*.java'))
    cp=os.pathsep.join(str(deps/n) for n in ['forge.jar','guava.jar','log4j-api.jar'])
fixtures=list((root/'tests/tool-capture').rglob('*.java'))+[
    root/'tests/game-fixtures/net/minecraft/item/Item.java',
    root/'tests/game-fixtures/net/minecraft/client/Minecraft.java']
with tempfile.TemporaryDirectory(prefix='chronicle-tool-capture-') as t:
    subprocess.run([java,'-jar',str(compiler),'-8','-proc:none','-nowarn','-encoding','UTF-8','-classpath',cp,'-d',t,*map(str,source+fixtures)],check=True)
    subprocess.run([java,'-cp',t+os.pathsep+cp,'dev.chronicle.ToolCaptureCheck'],check=True)
