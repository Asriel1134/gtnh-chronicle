#!/usr/bin/env python3
"""Real GTNH 2.9.3 RFB 1.1.1/Forge ASM with isolated game and optional-mod fixtures.
No real client/server session, no world or replay packets. Uses the exact release
jar, never recompiles GTNH Chronicle in the harness.
Run after build.py/smoke.py, using prepared public-pinned dependency jars."""
from pathlib import Path
import argparse, ast, hashlib, os, subprocess, tempfile

HERE=Path(__file__).resolve().parent
ROOT=HERE.parents[1]
def sha(p): return hashlib.sha256(p.read_bytes()).hexdigest()
p=argparse.ArgumentParser()
p.add_argument('--artifact',type=Path,default=ROOT/'dist/GTNH-Chronicle-2.2.0.jar')
p.add_argument('--patch',type=Path,required=True,help='GTNH 2.9.3 lwjgl3ify 3.1.0-forgePatches')
p.add_argument('--java', type=Path,required=True)
p.add_argument('--binary-cache',type=Path,required=False,help='Optional cache of exact BQ and ModularUI2 runtime jars from verify_apis.py')
p.add_argument('--srg-minecraft',type=Path,help='Optional official RFG compiled remap build/rfg/srg_merged_minecraft.jar (local only)')
p.add_argument('--netty',type=Path,help='Optional pinned netty-all-4.0.10.Final.jar')
a=p.parse_args()
if bool(a.srg_minecraft)!=bool(a.netty): p.error('--srg-minecraft and --netty must be provided together')
patch=a.patch.resolve()
assert sha(patch)=='d23da7c37b2787b7b5581d40eac04df86550a053b1a850f42107115f59d75699','ForgePatches SHA256 mismatch'
release=a.artifact.resolve(); deps=ROOT/'.build/deps';
cp=os.pathsep.join(map(str,[patch,release,deps/'forge.jar',deps/'guava.jar',deps/'log4j-api.jar']))
print('Release SHA256:', sha(release),flush=True)
print('Runtime executable:', a.java,flush=True)
compiler=[str(a.java.resolve()),'-jar',str(deps/'ecj.jar'),'-17','-proc:none','-nowarn','-cp',cp]
runtime=[str(a.java.resolve()),'-Djava.system.class.loader=com.gtnewhorizons.retrofuturabootstrap.RfbSystemClassLoader']
with tempfile.TemporaryDirectory(prefix='chronicle-rfb-v2-') as tmp:
    work=Path(tmp); game=work/'game'; game.mkdir(); fixture=work/'fixture'
    # Copy only version-stable test support, not other agents' evolving smoke assertions.
    fixture_src=ROOT/'tests/forge-smoke/java'
    src=[q for q in fixture_src.rglob('*.java') if q.name!='ForgeSmoke.java']
    subprocess.run(compiler+['-d',str(fixture),str(HERE/'RfbEventFixture.java'),str(HERE/'EventDispatchSmoke.java')]+[str(q) for q in src],cwd=work,check=True)
    subprocess.run(runtime+['-cp',cp+os.pathsep+str(fixture),'audit.RfbEventFixture',str(release),str(game)],cwd=work,check=True)
    tree=ast.parse((ROOT/'tests/test_optional_adapters.py').read_text())
    source_node=next(n.value for n in tree.body if isinstance(n,ast.Assign) and any(getattr(t,'id',None)=='sources' for t in n.targets))
    sources=[]
    for name,text in ast.literal_eval(source_node).items():
        q=work/'optional-src'/name; q.parent.mkdir(parents=True,exist_ok=True); q.write_text(text,encoding='utf8'); sources.append(str(q))
    optional=work/'optional'
    subprocess.run(compiler+['-d',str(optional),str(HERE/'RfbOptional.java')]+sources,cwd=work,check=True)
    subprocess.run(runtime+['-cp',cp+os.pathsep+str(optional),'audit.RfbOptional'],cwd=work,check=True)
    if a.binary_cache:
        bc=a.binary_cache.resolve()
        exact={'gt.jar':'2a41d8fb2efa751d8e00db95ad137d459526084010dac2818d8fd295c3c48071','bq.jar':'6a82e56ae46ff961005fd53c0741f265a95365e88afddc2f49d4c72fde49a38e',
               'mui2-runtime.jar':'941823db9138bf65f8e4a0f3bea9bf3b1378e39f30268ee0fd9432f9e4c35f90'}
        for name,h in exact.items(): assert sha(bc/name)==h,name+' SHA256 mismatch'
        binary=work/'binary'; extras=[]; extra_args=[]; src=[str(HERE/'RfbBinaryFixture.java')]
        if a.srg_minecraft:
            mc=a.srg_minecraft.resolve(); netty=a.netty.resolve()
            assert sha(netty)=='96eaa32232b5a5b0f9afc121a0e1b2416e3dca50657b31e5431c0a04ae650552','Netty SHA256 mismatch'
            print('Official RFG remap SHA256:',sha(mc),flush=True)
            extras=[str(mc),str(netty)]; extra_args=['real-srg-mc','v21','v22'] if '2.2.' in release.name else ['real-srg-mc','v21'] if '2.1.' in release.name else ['real-srg-mc']
        else:
            src += [str(q) for q in (HERE/'stubs').rglob('*.java')]
        subprocess.run(compiler+['-d',str(binary)]+src,cwd=work,check=True)
        real_cp=os.pathsep.join([cp,str(bc/'gt.jar'),str(bc/'bq.jar'),str(bc/'mui2-runtime.jar'),str(binary)]+extras)
        subprocess.run(runtime+['-cp',real_cp,'audit.RfbBinaryFixture','release']+extra_args,cwd=work,check=True)
print('RFB_RUNTIME_OK',flush=True)
