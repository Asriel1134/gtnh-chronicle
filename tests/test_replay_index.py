import json, sys, tempfile, unittest, zipfile
from contextlib import redirect_stdout,redirect_stderr
from io import StringIO
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import replay_index as r

class MatchTest(unittest.TestCase):
    def setUp(self):
        self.clip={'file':'a.mcpr','start':1000,'duration':500}
        self.e={'v':2,'session':'s','type':'bookmark','seq':1,'utc_ms':1300,'replay':{'method':'replaymod_last_packet','replay_file':'a.mcpr','recording_start_epoch_ms':1000,'replay_ms':230}}
    def test_exact(self): self.assertEqual(r.match(self.e,[self.clip])['observed_packet_ms'],230)
    def test_rename(self): self.assertIn('verify',r.match(self.e,[dict(self.clip,file='b.mcpr')])['status'])
    def test_duplicate(self): self.assertIn('ambiguous',r.match(self.e,[self.clip,self.clip])['status'])
    def test_range(self): self.assertIn('missing',r.match(self.e,[dict(self.clip,duration=20)])['status'])
    def test_unlinked(self):
        self.e['replay']={};v=r.match(self.e,[self.clip]);self.assertNotIn('observed_packet_ms',v);self.assertIn('candidates',v['status'])
    def test_actual_cli(self):
        with tempfile.TemporaryDirectory() as td, redirect_stdout(StringIO()),redirect_stderr(StringIO()):
            a=Path(td);(a/'s').mkdir();(a/'r').mkdir();(a/'s/events.jsonl').write_bytes((json.dumps(self.e)+'\n{"incomplete"').encode())
            with zipfile.ZipFile(a/'r/a.mcpr','w') as z:z.writestr('metaData.json',json.dumps(dict(date=1000,duration=500,serverName='PRIVATE_DO_NOT_EXPORT')))
            self.assertEqual(r.main([str(a/'s'),str(a/'r'),str(a/'result')]),0)
            raw=(a/'result').read_text();self.assertNotIn('PRIVATE_DO_NOT_EXPORT',raw);self.assertEqual(json.loads(raw)['archive_link']['status'],'name_epoch_range')
            with self.assertRaises(SystemExit):r.main([str(a/'s'),str(a/'r'),str(a/'result')])
if __name__=='__main__': unittest.main()

