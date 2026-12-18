from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from local import find_jdk


class JavaSelectionTests(unittest.TestCase):
    def fake_jdk(self, directory, major):
        home = Path(directory) / f'jdk-{major}'
        (home / 'bin').mkdir(parents=True)
        (home / 'release').write_text(f'JAVA_VERSION="{major}.0.1"\n')
        for name in ('java', 'javac'):
            executable = home / 'bin' / name
            executable.touch()
            executable.chmod(0o755)
        return home

    def test_java_21_default_does_not_override_java_25_discovery(self):
        with tempfile.TemporaryDirectory() as temp:
            java21 = self.fake_jdk(temp, '21')
            java25 = self.fake_jdk(temp, '25')
            env = {'JAVA_HOME': str(java21), 'PATH': str(java21 / 'bin')}
            with patch('local.installed_jdks', return_value=[java25]):
                self.assertEqual(find_jdk('25', env), java25)
                self.assertEqual(find_jdk('21', env), java21)

    def test_version_specific_override_must_match_requested_jdk(self):
        with tempfile.TemporaryDirectory() as temp:
            java21 = self.fake_jdk(temp, '21')
            with self.assertRaisesRegex(ValueError, 'JAVA_HOME_25_X64=.*JDK 25'):
                find_jdk('25', {'JAVA_HOME_25_X64': str(java21)})
