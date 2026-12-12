"""Smoke test of the PunisherX 2.0 skeleton (punisherx-paper-next) on a real Paper server.

Starts Paper with the plugin, waits for the core start-up message, sends `stop`, and requires
a clean exit, the core stop message and no class-loading or plugin faults in the log.
Never publishes anything; it only reads the built jar and downloads the Paper server.
"""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time

from pipeline import ROOT
from smoke import runtime_faults, server_jar

STARTED = 'PunisherX core started'
STOPPED = 'PunisherX core stopped'
READY = 'Done ('


def candidate_jar(root=ROOT):
    jars = sorted((root / 'punisherx-paper-next/build/libs').glob('PunisherX-Next-Paper-*.jar'))
    if not jars:
        raise FileNotFoundError('PunisherX-Next-Paper-*.jar not built; run ./gradlew :punisherx-paper-next:build')
    return jars[-1]


def verdict(log, exit_code):
    """Return a list of problems found in a finished server run (empty means success)."""
    problems = []
    if exit_code != 0:
        problems.append(f'server exit code {exit_code}')
    if STARTED not in log:
        problems.append(f'missing "{STARTED}"')
    if STOPPED not in log:
        problems.append(f'missing "{STOPPED}"')
    if runtime_faults(log):
        problems.append('runtime fault pattern found in log')
    return problems


def run(version, jar, java='java', timeout=300):
    with tempfile.TemporaryDirectory(prefix='px-next-smoke-') as temp:
        directory = Path(temp)
        info = server_jar('paper', version, directory)
        (directory / 'eula.txt').write_text('eula=true\n')
        (directory / 'plugins').mkdir()
        shutil.copyfile(jar, directory / 'plugins' / jar.name)
        log_path = directory / 'boot.log'
        with log_path.open('w') as log:
            proc = subprocess.Popen([java, '-Xmx1G', '--enable-native-access=ALL-UNNAMED', '-jar', 'server.jar', '--nogui'],
                                    cwd=directory, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT, text=True)
            deadline = time.time() + timeout
            while time.time() < deadline and proc.poll() is None and READY not in log_path.read_text():
                time.sleep(1)
            time.sleep(2)
            if proc.poll() is None:
                proc.stdin.write('stop\n')
                proc.stdin.flush()
            try:
                code = proc.wait(timeout=120)
            except subprocess.TimeoutExpired:
                proc.kill()
                code = -1
        text = log_path.read_text()
        keep = os.environ.get('PX_SMOKE_LOG')
        if keep:
            shutil.copyfile(log_path, keep)
        return info, text, code


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--version', default='1.20.6', help='exact Paper version (default: minimum supported, api-version)')
    parser.add_argument('--java', default='java')
    args = parser.parse_args()
    info, text, code = run(args.version, candidate_jar(), args.java)
    problems = verdict(text, code)
    print(f'Paper {args.version} build {info.get("build")}: ' + ('OK' if not problems else '; '.join(problems)))
    if problems:
        print('\n'.join(text.splitlines()[-60:]))
        sys.exit(1)


if __name__ == '__main__':
    main()
