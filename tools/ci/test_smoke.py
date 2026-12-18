import tempfile
from pathlib import Path
import subprocess
import tomllib
import unittest
from unittest.mock import patch
from xml.etree import ElementTree
import smoke

class RuntimeFixtureTests(unittest.TestCase):
    def test_buildtools_retries_maven_rate_limit_only(self):
        for error, retry in (
            ('from/to central (https://repo.maven.apache.org/maven2): status code: 429', True),
            ('from/to spigot (https://hub.spigotmc.org): status code: 429', False),
            ('compilation failed', False),
        ):
            with self.subTest(error=error), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)

                def build(command, **kwargs):
                    maven_args = kwargs['env']['MAVEN_ARGS']
                    if maven_args == '-ntp':
                        kwargs['stdout'].write(error)
                        raise subprocess.CalledProcessError(1, command)
                    original_flag, update_flag, settings_flag, settings = maven_args.split()
                    self.assertEqual((original_flag, update_flag, settings_flag), ('-ntp', '-U', '--global-settings'))
                    mirror = ElementTree.parse(settings).find('mirrors/mirror')
                    self.assertEqual(mirror.findtext('mirrorOf'), 'central')
                    self.assertEqual(mirror.findtext('url'), 'https://maven-central.storage-download.googleapis.com/maven2/')

                with patch.object(smoke.subprocess, 'run', side_effect=build) as run, \
                        patch.dict(smoke.os.environ, {'MAVEN_ARGS': '-ntp'}):
                    if retry:
                        smoke.build_spigot(root, '1.21.5', '/java21', root)
                        self.assertEqual(run.call_count, 2)
                        self.assertEqual(run.call_args_list[0].args, run.call_args_list[1].args)
                        self.assertTrue((root / 'buildtools-retry.log').is_file())
                    else:
                        with self.assertRaises(subprocess.CalledProcessError):
                            smoke.build_spigot(root, '1.21.5', '/java21', root)
                        self.assertEqual(run.call_count, 1)

    def test_spigot_retries_only_when_a_runtime_library_cannot_be_fetched(self):
        for log in (
            "Failed to load runtime library group:artifact:version: Failed to download library 'group:artifact:version'",
            'NoClassDefFoundError: kotlin/Unit',
        ):
            with self.subTest(log=log), tempfile.TemporaryDirectory() as temp:
                root = Path(temp)
                (root / 'boot-1.log').write_text(log)
                passed = {'result': 'PASS PunisherX', 'log': 'boot-1-retry.log'}
                with patch.object(smoke, 'boot', side_effect=[smoke.ServerNotReady(), passed]) as boot, \
                        patch.object(smoke.time, 'sleep'):
                    if log.startswith('Failed to load'):
                        self.assertEqual(smoke.boot_with_retry(root, {}, 'spigot', '1.21.11', 1), passed)
                        boot.assert_called_with(root, {}, 'spigot', '1.21.11', 1, retry=True)
                    else:
                        with self.assertRaises(smoke.ServerNotReady):
                            smoke.boot_with_retry(root, {}, 'spigot', '1.21.11', 1)
                        self.assertEqual(boot.call_count, 1)

    def test_spigot_buildtools_wrong_version_cannot_be_substituted(self):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp)
            def build(*args, **kwargs):
                (Path(kwargs['cwd'])/'spigot-1.21.8.jar').write_bytes(b'wrong version')
            with patch.object(smoke,'download'), patch.object(smoke.subprocess,'run',side_effect=build), patch.dict(smoke.os.environ,{'JAVA_HOME_21_X64':'/java21','PATH':'/bin'}):
                with self.assertRaisesRegex(ValueError, r'exact Spigot 1\.21\.7; produced: spigot-1\.21\.8\.jar'):
                    smoke.server_jar('spigot','1.21.7',root)
            self.assertFalse((root/'server.jar').exists())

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
            with patch.object(smoke,'output_root',return_value=root), patch.object(smoke,'check_artifact',return_value=candidate):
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
                with patch.object(smoke,'output_root',return_value=root), patch.object(smoke,'check_artifact',return_value=candidate):
                    smoke.configure(run,p,'paper')
                self.assertIn('online-mode='+('false' if name=='LoginCoreX' else 'true'),(run/'server.properties').read_text())
                self.assertIn('server-ip=127.0.0.1',(run/'server.properties').read_text())
                self.assertEqual((run / 'config/paper-global.yml').read_text(), 'spark:\n  enabled: false\n')

if __name__ == '__main__': unittest.main()
