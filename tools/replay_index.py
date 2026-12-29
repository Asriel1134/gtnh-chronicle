#!/usr/bin/env python3
"""Offline optional reconciliation against *finished* .mcpr files; reads only metaData.json.
Usage: python replay_index.py SESSIONS REPLAYS NEW_OUTPUT.jsonl
No Steam/GTNH/ReplayMod or third-party Python modules required. Never changes source files.
"""
import argparse, json, sys, zipfile
from collections import Counter
from pathlib import Path

def metadata(p):
    with zipfile.ZipFile(p) as f:
        members=[m for m in f.infolist() if m.filename.lower()=='metadata.json']
        if len(members)!=1 or members[0].file_size>1024*1024: raise ValueError("missing/oversize metadata")
        with f.open(members[0]) as stream:
            raw=stream.read(1024*1024+1)
        meta=json.loads(raw)
    date,duration=meta["date"],meta["duration"]
    if type(date) is not int or type(duration) is not int or date<=0 or duration<0: raise ValueError("invalid range")
    return {"file":p.name,"start":date,"duration":duration}

def match(ev,clips):
    r=ev.get('replay') or {}; ms=r.get('replay_ms'); epoch=r.get('recording_start_epoch_ms')
    if r.get('method')=='replaymod_last_packet' and type(epoch) is int and type(ms) is int and ms>=0:
        exact=[c for c in clips if c['start']==epoch and c['file']==r.get('replay_file') and ms<=c['duration']]
        if len(exact)==1:return dict(status="name_epoch_range",file=exact[0]['file'],observed_packet_ms=ms)
        renamed=[c for c in clips if c['start']==epoch and ms<=c['duration']]
        if len(renamed)==1:return dict(status="candidate_same_epoch_verify_in_viewer",file=renamed[0]['file'],observed_packet_ms=ms)
        return dict(status="ambiguous_or_missing_archive",recorded_name=r.get('replay_file'),observed_packet_ms=ms,candidates=[c['file'] for c in renamed])
    # Deliberately never assign a packet timestamp from local elapsed time.
    # Pauses, delayed recording and segments break wall-clock matching.
    t=ev.get('utc_ms'); overlaps=[c['file'] for c in clips if type(t) is int and c['start']<=t<=c['start']+c['duration']]
    return dict(status="wall_clock_candidates_only" if overlaps else "unlinked",candidates=overlaps)

def main(argv=None):
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('sessions',type=Path);p.add_argument('replays',type=Path);p.add_argument('output',type=Path)
    a=p.parse_args(argv)
    if not a.sessions.is_dir() or not a.replays.is_dir():p.error("sessions and replays must be existing directories")
    files=sorted(a.sessions.rglob('events.jsonl')); replay_files=sorted(a.replays.rglob('*.mcpr'))
    if not files:p.error("No events.jsonl in sessions")
    if a.output.exists():p.error("Refusing to overwrite an existing output; choose a new filename")
    warns=0; clips=[]
    for f in replay_files:
        try:clips.append(metadata(f))
        except (ValueError,KeyError,OSError,RuntimeError,zipfile.BadZipFile,NotImplementedError):
            warns+=1;print("Unreadable .mcpr metadata:",f.name,file=sys.stderr)
    tally=Counter(); seen=set()
    with a.output.open('x',encoding='utf-8',newline='\n') as out:
        for f in files:
            with f.open('rb') as src:
                for n,line in enumerate(src,1):
                    try:
                        e=json.loads(line)
                        if not isinstance(e,dict) or e.get('v')!=2 or not isinstance(e.get('session'),str) or type(e.get('seq')) is not int:raise ValueError()
                        key=e['session'],e['seq']
                        if key in seen:continue
                        result=match(e,clips);seen.add(key)
                    except (ValueError,TypeError,AttributeError):
                        warns+=1;print("Skipped an invalid/incomplete event at line",n,file=sys.stderr);continue
                    e['archive_link']=result;tally[result['status']]+=1
                    out.write(json.dumps(e,ensure_ascii=False,separators=(',',':'))+'\n')
    print("Events:",len(seen),"Archives:",len(clips),"Warnings:",warns,"Links:",dict(tally))
    return 0
if __name__=='__main__':raise SystemExit(main())

