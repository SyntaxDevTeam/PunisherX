"""Run the PunisherX build, matrix planning and optional runtime tests locally."""

import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tempfile

sys.dont_write_bytecode = True
from smoke import runtime_java


ROOT = Path(__file__).resolve().parents[2]


def installed_jdks():
    for directory in (Path('/usr/lib/jvm'), Path.home() / '.jdks'):
        yield from sorted(directory.glob('*'))


def has_jdk_version(home, major):
    if not all(os.access(home / 'bin' / executable, os.X_OK) for executable in ('java', 'javac')):
        return False
    try:
        release = (home / 'release').read_text()
    except OSError:
        return False
    version = re.search(r'^JAVA_VERSION="([0-9]+)\b', release, re.MULTILINE)
    return version is not None and version[1] == major


def find_jdk(major, env):
    variable = f'JAVA_HOME_{major}_X64'
    if explicit := env.get(variable):
        home = Path(explicit).expanduser().resolve()
        if not has_jdk_version(home, major):
            raise ValueError(f'{variable}={explicit} must point to a JDK {major} installation.')
        return home

    candidates = []
    if java_home := env.get('JAVA_HOME'):
        candidates.append(Path(java_home).expanduser())
    if java := shutil.which('java', path=env.get('PATH')):
        candidates.append(Path(java).resolve().parent.parent)
    for home in (*candidates, *installed_jdks()):
        if has_jdk_version(home, major):
            return home.resolve()
    raise ValueError(f'JDK {major} was not found. Set {variable} to its installation directory.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    runtime = parser.add_mutually_exclusive_group()
    runtime.add_argument('--runtime', metavar=('PLATFORM', 'VERSION'), nargs=2, action='append',
                         help='test a configuration from the planned matrix (repeatable)')
    runtime.add_argument('--all', action='store_true', help='test the full planned matrix sequentially')
    args = parser.parse_args()

    build_env = dict(os.environ, PYTHONDONTWRITEBYTECODE='1')
    build_env.pop('SYNTAXLAB_OUTPUT_ROOT', None)
    try:
        java_home = find_jdk('25', build_env)
    except ValueError as error:
        parser.error(str(error))
    build_env.update(JAVA_HOME=str(java_home), JAVA_HOME_25_X64=str(java_home))
    build_env['PATH'] = os.pathsep.join((str(java_home / 'bin'), build_env.get('PATH', os.defpath)))
    print(f'JDK 25: {java_home}', flush=True)

    output = Path(tempfile.mkdtemp(prefix='punisherx-ci-'))
    print(f'Local CI output: {output}', flush=True)
    env = dict(build_env, SYNTAXLAB_OUTPUT_ROOT=str(output), GITHUB_OUTPUT=str(output / 'step-output'))
    env.setdefault('MAVEN_ARGS', '-ntp')

    steps = [
        (['bash', './gradlew', 'clean', 'buildAll', '--console=plain', '--no-daemon'], build_env),
        ([sys.executable, '-m', 'unittest', 'discover', '-s', 'tools/ci', '-p', 'test_*.py', '-v'], build_env),
        ([sys.executable, 'tools/ci/pipeline.py', 'stage'], env),
        ([sys.executable, 'tools/ci/pipeline.py', 'plan'], env),
    ]
    for step, step_env in steps:
        result = subprocess.run(step, cwd=ROOT, env=step_env)
        if result.returncode:
            return result.returncode

    coverage = json.loads((output / 'dist/coverage.json').read_text())
    matrix = coverage['include']
    print(f'Planned {len(matrix)} runtime configurations. See {output / "dist/coverage.json"}', flush=True)
    selected = matrix if args.all else []
    for platform, version in dict.fromkeys(map(tuple, args.runtime or [])):
        matches = [row for row in matrix if (row['platform'], row['version']) == (platform, version)]
        if not matches:
            parser.error(f'{platform} {version} is outside the planned matrix. See coverage.json for unavailable versions.')
        selected.extend(matches)

    if any(runtime_java(row['platform'], row['version']) == '21' for row in selected):
        try:
            java21 = find_jdk('21', os.environ)
        except ValueError as error:
            parser.error(str(error))
        env['JAVA_HOME_21_X64'] = str(java21)
        print(f'JDK 21: {java21}', flush=True)

    failed = []
    for row in selected:
        command = [sys.executable, 'tools/ci/smoke.py', '--product', row['product'],
                   '--platform', row['platform'], '--version', row['version']]
        name = f"{row['product']} / {row['platform']} / {row['version']}"
        print(f'Testing {name}', flush=True)
        if subprocess.run(command, cwd=ROOT, env=env).returncode:
            failed.append(name)
    if failed:
        print(f'Failed runtime configurations: {", ".join(failed)}', file=sys.stderr)
        return 1
    print(f'Local CI passed ({len(selected)} runtime configurations tested).')
    return 0


if __name__ == '__main__':
    sys.exit(main())
