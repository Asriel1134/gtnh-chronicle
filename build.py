#!/usr/bin/env python3
"""Official GTNHGradle 2.0.34 + RetroFuturaGradle 2.0.6 release build.
Requires Java 25 for Gradle, Java 8 compilation toolchain, and Java 17 for cold RFG decompilation. This wrapper
never produces release artifacts using an alternative compiler. Official
Forge/ECJ downloads below exist only for isolated fixture tests.
"""
import argparse
import hashlib
from html.parser import HTMLParser
import io
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile
import urllib.request
import zipfile

ROOT = Path(__file__).resolve().parent
DEPS = ROOT / '.build' / 'deps'
OUTPUT = ROOT / 'dist'
VERSION = '2.2.0'
NAME = 'GTNH-Chronicle-' + VERSION + '.jar'
VIEWER = ROOT / 'src' / 'main' / 'resources' / 'review.html'
VIEWER_OUTPUT = ROOT / 'viewer' / 'dist' / 'Chronicle-Studio.html'
PINNED = {
    'forge.jar': (
        'https://maven.minecraftforge.net/net/minecraftforge/forge/1.7.10-10.13.4.1614-1.7.10/forge-1.7.10-10.13.4.1614-1.7.10-universal.jar',
        '00d1ca02192c7efb87da95552ebf247021f1e1d642f86d0a03076314def11529'),
    'ecj.jar': (
        'https://repo.maven.apache.org/maven2/org/eclipse/jdt/ecj/3.33.0/ecj-3.33.0.jar',
        'f7686c4960cf70c2ebc5c500a73a8cfc04541b730c18f1c5c21329889b137f45'),
}

def digest(path):
    sha = hashlib.sha256()
    with path.open('rb') as stream:
        for part in iter(lambda: stream.read(1024*1024), b''):
            sha.update(part)
    return sha.hexdigest()

def get_deps(offline=False, pins=PINNED):
    DEPS.mkdir(parents=True, exist_ok=True)
    for filename, (url, sha) in pins.items():
        path = DEPS / filename
        if path.is_file() and digest(path) == sha:
            continue
        if offline:
            raise SystemExit('Offline dependency missing or SHA256 mismatch: ' + str(path))
        with tempfile.TemporaryDirectory(dir=DEPS, prefix='download-') as tmp:
            dest = Path(tmp) / filename
            req = urllib.request.Request(url, headers={'User-Agent': 'GTNH-Chronicle-build/1.0'})
            with urllib.request.urlopen(req, timeout=120) as response, dest.open('wb') as out:
                shutil.copyfileobj(response, out)
            if digest(dest) != sha:
                raise SystemExit('Dependency SHA256 mismatch: ' + filename)
            dest.replace(path)
    return [DEPS / name for name in pins]

def add(z, name, data):
    # Fixed order, DOS epoch, mode, deterministic content.
    info = zipfile.ZipInfo(name, (1980,1,1,0,0,0))
    info.create_system = 3
    info.external_attr = (0o100644 << 16)
    info.compress_type = zipfile.ZIP_DEFLATED
    z.writestr(info, data)

def check_class(data, name):
    if len(data) < 10 or data[:4] != b'\xca\xfe\xba\xbe':
        raise ValueError('Invalid class file: ' + name)
    major = struct.unpack_from('>H', data, 6)[0]
    if major != 52:
        raise ValueError('Class is not Java 8 format: ' + name)
    # Check CONSTANT_Class symbolic references, not strings used by the
    # reflection adapter. A deobfuscated direct MC link is not safe in
    # production Forge, unlike real Forge/FML API links.
    n = struct.unpack_from('>H',data,8)[0]
    pool = {}
    i = 1
    pos = 10
    while i < n:
        tag = data[pos]
        pos += 1
        if tag == 1:
            length = struct.unpack_from('>H',data,pos)[0]
            pos += 2
            pool[i] = (tag,data[pos:pos+length].decode('utf-8','replace'))
            pos += length
        elif tag == 7:
            pool[i] = (tag, struct.unpack_from('>H', data, pos)[0])
            pos += 2
        elif tag in (8,16,19,20):
            pos += 2
        elif tag in (3,4,9,10,11,12,17,18):
            pos += 4
        elif tag in (5,6):
            pos += 8
            i += 1
        elif tag == 15:
            pos += 3
        else:
            raise ValueError('Unknown constant pool tag: '+str(tag))
        i += 1
    for tag, ref in pool.values():
        if tag == 7:
            sym = pool.get(ref,(0,''))[1]
            if 'net/minecraft/' in sym:
                raise ValueError('Direct Minecraft class link: ' + name + ': '+sym)
            elem = sym.lstrip('[')
            if elem.startswith('L') and elem.endswith(';'):
                elem = elem[1:-1]
            if '/' not in elem and elem not in ('B','C','D','F','I','J','S','Z'):
                raise ValueError('Unexpected default-package symbolic reference (possible obfuscated Minecraft link): ' + name + ': '+sym)
    return major

class ViewerParser(HTMLParser):
    def __init__(self):
        super().__init__()
        self.schema = False
        self.release = False
        self.external = []
        self.script = False
        self.csp = False

    def handle_starttag(self, tag, attrs):
        fields = dict(attrs)
        if tag == 'meta' and fields.get('name') == 'chronicle-schema' and fields.get('content') == '2':
            self.schema = True
        if tag == 'meta' and fields.get('name') == 'chronicle-version' and fields.get('content') == VERSION:
            self.release = True
        if tag == 'meta' and str(fields.get('http-equiv','')).lower() == 'content-security-policy':
            directives = {tuple(chunk.strip().split()) for chunk in str(fields.get('content','')).split(';')}
            self.csp = ('default-src', "'none'") in directives and ('connect-src', "'none'") in directives
        if tag == 'script':
            self.script = True
        for key in ('src', 'href'):
            if (tag == 'script' and key == 'src') or (tag == 'link' and key == 'href'):
                url = fields.get(key)
                if url and not url.startswith(('data:', '#')):
                    self.external.append(url)


def verify_viewer(data):
    parser = ViewerParser()
    parser.feed(data.decode('utf-8'))
    if not parser.schema or not parser.release or not parser.script or not parser.csp or parser.external:
        raise ValueError('Missing schema-v2/current release standalone viewer marker/script/network-deny CSP or found external resources: ' + repr(parser.external))
    return len(data)


def prepare_viewer(force=False):
    """The archive contains the reviewed, single-file build. Rebuild on demand, not silently."""
    if force or not VIEWER.is_file():
        npm = shutil.which('npm.cmd' if os.name == 'nt' else 'npm')
        if not npm:
            raise SystemExit('Node.js/npm needed to rebuild the offline React viewer')
        subprocess.run([npm,'ci'],cwd=ROOT/'viewer',check=True)
        subprocess.run([npm,'run','build'],cwd=ROOT/'viewer',check=True)
        data = VIEWER_OUTPUT.read_bytes()
        verify_viewer(data)
        VIEWER.write_bytes(data)
    verify_viewer(VIEWER.read_bytes())
    if VIEWER_OUTPUT.is_file() and VIEWER.read_bytes() != VIEWER_OUTPUT.read_bytes():
        raise SystemExit('Viewer resource differs from viewer/dist release output. Rebuild with --rebuild-viewer or copy the tested standalone HTML.')


def verify_jar(path):
    with zipfile.ZipFile(path) as z:
        if z.testzip() is not None:
            raise ValueError('ZIP CRC failure')
        names = z.namelist()
        if len(names) != len(set(names)):
            raise ValueError('Duplicate entries')
        if 'dev/chronicle/Chronicle.class' not in names or 'mcmod.info' not in names:
            raise ValueError('Missing FML entry class or mcmod.info')
        count = 0
        for name in names:
            if name.endswith('.class'):
                if not name.startswith('dev/chronicle/'):
                    raise ValueError('Unexpected third-party or test class: ' + name)
                check_class(z.read(name), name)
                count += 1
        meta = json.loads(z.read('mcmod.info').decode('utf-8'))
        if not isinstance(meta,list) or not any(m.get('modid') == 'gtnhchronicle' and m.get('version') == VERSION for m in meta):
            raise ValueError('Incorrect Chronicle release version in FML metadata')
        print('Validated embedded schema-v2 / release '+VERSION+' offline viewer:', verify_viewer(z.read('review.html')), 'bytes')
        print('Verified jar: %d Java 8 classfiles, CRC OK, FML metadata parse OK; no dependency classes.' % count)
        print('Metadata: '+str(meta))
        print('Bytes:',path.stat().st_size,'SHA256:',digest(path))

def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--offline', action='store_true', help='pass --offline to Gradle')
    parser.add_argument('--verify', type=Path, help='only inspect an existing jar')
    parser.add_argument('--rebuild-viewer',action='store_true',help='run npm ci and npm run build, refresh the single-file offline viewer')
    args=parser.parse_args()
    if args.verify:
        verify_jar(args.verify)
        return
    prepare_viewer(args.rebuild_viewer)
    env=os.environ.copy()
    env['VERSION']=VERSION
    command=[str(ROOT/('gradlew.bat' if os.name=='nt' else 'gradlew')),
             '--no-configuration-cache','--console','plain','reobfJar']
    if args.offline: command.insert(1,'--offline')
    subprocess.run(command,cwd=ROOT,env=env,check=True)
    result=ROOT/'build'/'libs'/NAME
    if not result.is_file():
        raise SystemExit('Official reobfJar did not produce expected release: '+str(result))
    verify_jar(result)
    OUTPUT.mkdir(exist_ok=True)
    shutil.copyfile(result,OUTPUT/NAME)
    print('Official reobfJar output:', OUTPUT/NAME)

if __name__=='__main__':
    main()
