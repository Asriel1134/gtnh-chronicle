"""Release guard regression tests; no network or Gradle invocation."""
from pathlib import Path
import sys, unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
import build

CSP = b"<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; connect-src 'none'; script-src 'unsafe-inline'\">"

THIS_RELEASE = b'<meta name="chronicle-version" content="2.2.0">'

class BuildGuardTests(unittest.TestCase):
    def test_marker_variations(self):
        for marker in (b'<meta name="chronicle-schema" content="2">', b"<meta name='chronicle-schema' content='2' />", b'<meta content="2" name="chronicle-schema">'):
            self.assertGreater(build.verify_viewer(CSP+THIS_RELEASE+marker+b'<script>0</script>'),0)
    def test_v1_viewer_refused(self):
        with self.assertRaises(ValueError):build.verify_viewer(CSP+THIS_RELEASE+b'<script>0</script>')
    def test_stale_schema_v2_release_refused(self):
        for old in (b'',b'<meta name="chronicle-version" content="2.0.0">',b'<meta name="chronicle-version" content="2.1.0">'):
            with self.assertRaises(ValueError):build.verify_viewer(CSP+old+b'<meta name="chronicle-schema" content="2"><script>0</script>')
    def test_external_script_refused(self):
        with self.assertRaises(ValueError):build.verify_viewer(CSP+THIS_RELEASE+b'<meta name="chronicle-schema" content="2"><script src="https://example.invalid/app.js"></script>')
    def test_vite_multi_file_refused(self):
        with self.assertRaises(ValueError):build.verify_viewer(CSP+THIS_RELEASE+b'<meta name="chronicle-schema" content="2"><script src="./assets/main.js"></script>')
    def test_missing_network_lockdown_refused(self):
        with self.assertRaises(ValueError):build.verify_viewer(THIS_RELEASE+b'<meta name="chronicle-schema" content="2"><script>0</script>')
    def test_embedded_font_or_icon_allowed(self):
        build.verify_viewer(CSP+THIS_RELEASE+b'<meta name="chronicle-schema" content="2"><link rel="icon" href="data:image/png;base64,AA"><script>0</script>')

if __name__=='__main__':unittest.main()
