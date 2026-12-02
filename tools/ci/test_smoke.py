import tempfile
from pathlib import Path
import tomllib
import unittest
from unittest.mock import patch
import smoke

class RuntimeFixtureTests(unittest.TestCase):
    def test_java_matches_server_generation(self):
        for platform in ('paper','spigot','folia'):
            self.assertEqual(smoke.runtime_java(platform,'1.21.1'),'21')
            self.assertEqual(smoke.runtime_java(platform,'26.3'),'25')
        self.assertEqual(smoke.runtime_java('velocity','4.3.1'),'25')
    def test_recovered_optional_metrics_warning_is_not_startup_failure(self):
        self.assertFalse(smoke.runtime_faults('[WARN] FastStats is unavailable, metrics disabled: ClassNotFoundException: dev.faststats.core.ErrorTracker'))
    def test_other_missing_classes_and_lifecycle_faults_block_publishing(self):
        for text in ('ClassNotFoundException: pl.syntaxdevteam.RequiredRuntime','NoClassDefFoundError: kotlin/Unit','Error occurred while disabling CleanerX','java.lang.LinkageError: conflicting classloaders'):
            self.assertTrue(smoke.runtime_faults(text))
    def test_proxy_defaults_have_valid_forced_host_targets(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            staged=root/'dist/velocity'; staged.mkdir(parents=True)
            (staged/'probe.jar').write_bytes(b'probe')
            candidate=root/'plugin.jar'; candidate.write_bytes(b'candidate')
            run=root/'runtime'; run.mkdir()
            p={'id':'velocity','filename':'plugin.jar','plugin':'LoginCoreX','project':'logincorex'}
            with patch.object(smoke,'ROOT',root), patch.object(smoke,'check_artifact',return_value=candidate):
                smoke.configure(run,p,'velocity')
            config=tomllib.loads((run/'velocity.toml').read_text())
            for name in ('lobby','factions','minigames'):
                self.assertIn(name,config['servers'])
            self.assertEqual(config['bind'],'127.0.0.1:25577')
    def test_standalone_authentication_mode_is_limited_to_logincorex_fixture(self):
        for name in ('LoginCoreX','CleanerX'):
            with tempfile.TemporaryDirectory() as temp:
                root=Path(temp)
                staged=root/'dist/paper'; staged.mkdir(parents=True)
                (staged/'probe.jar').write_bytes(b'probe')
                candidate=root/'plugin.jar'; candidate.write_bytes(b'candidate')
                run=root/'runtime'; run.mkdir()
                p={'id':'paper','filename':'plugin.jar','plugin':name,'project':name.lower()}
                with patch.object(smoke,'ROOT',root), patch.object(smoke,'check_artifact',return_value=candidate):
                    smoke.configure(run,p,'paper')
                self.assertIn('online-mode='+('false' if name=='LoginCoreX' else 'true'),(run/'server.properties').read_text())
                self.assertIn('server-ip=127.0.0.1',(run/'server.properties').read_text())

if __name__ == '__main__': unittest.main()
