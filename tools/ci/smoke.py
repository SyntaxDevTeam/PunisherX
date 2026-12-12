"""Bounded runtime smoke test of the exact staged candidate, including a clean restart."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import time
from pipeline import ROOT, check_artifact, download, manifest, request_json, sha256


MAVEN_MIRROR_SETTINGS = """<settings>
  <mirrors>
    <mirror>
      <id>google-maven-central</id>
      <url>https://maven-central.storage-download.googleapis.com/maven2/</url>
      <mirrorOf>central</mirrorOf>
    </mirror>
  </mirrors>
</settings>
"""


def build_spigot(build, version, java_home, log_dir):
    env = dict(os.environ, JAVA_HOME=java_home, PATH=java_home+'/bin:'+os.environ['PATH'])
    command = [java_home+'/bin/java', '-jar', 'BuildTools.jar', '--rev', version, '--compile', 'SPIGOT']
    deadline = time.monotonic() + 3600
    log_path = log_dir / 'buildtools.log'
    try:
        with log_path.open('w') as log:
            subprocess.run(command, cwd=build, env=env, stdout=log, stderr=subprocess.STDOUT,
                           check=True, timeout=3600)
    except subprocess.CalledProcessError:
        log_text = log_path.read_text(errors='replace')
        if not re.search(r'https://repo\.maven\.apache\.org/maven2[^\n]*status code: 429', log_text):
            raise
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise
        print('BuildTools hit a Maven Central rate limit. Retrying via the Google mirror.', flush=True)
        with tempfile.TemporaryDirectory(prefix='syntaxlab-maven-') as temp:
            settings = Path(temp) / 'settings.xml'
            settings.write_text(MAVEN_MIRROR_SETTINGS)
            # Scope the alternate repository to Maven subprocesses in this retry.
            env['MAVEN_ARGS'] = f"{env.get('MAVEN_ARGS', '')} -U --global-settings {settings}".strip()
            with (log_dir / 'buildtools-retry.log').open('w') as log:
                subprocess.run(command, cwd=build, env=env, stdout=log, stderr=subprocess.STDOUT,
                               check=True, timeout=remaining)


def server_jar(platform, version, directory):
    jar = directory / 'server.jar'
    if platform == 'spigot':
        build = directory / 'buildtools'
        build.mkdir()
        download('https://hub.spigotmc.org/jenkins/job/BuildTools/lastSuccessfulBuild/artifact/target/BuildTools.jar', build / 'BuildTools.jar')
        java_home = os.environ['JAVA_HOME_25_X64' if int(version.split('.')[0]) >= 26 else 'JAVA_HOME_21_X64']
        build_spigot(build, version, java_home, directory)
        built = build / f'spigot-{version}.jar'
        if not built.is_file():
            produced = ', '.join(sorted(p.name for p in build.glob('spigot-*.jar'))) or 'none'
            raise ValueError(f'BuildTools did not produce exact Spigot {version}; produced: {produced}')
        shutil.copyfile(built, jar)
        return {'source':'Spigot BuildTools', 'version':version, 'sha256':sha256(jar)}
    if platform == 'bungeecord':
        build = request_json('https://ci.md-5.net/job/BungeeCord/lastSuccessfulBuild/api/json')
        artifact = next(a for a in build['artifacts'] if a['fileName'] == 'BungeeCord.jar')
        url = f'https://ci.md-5.net/job/BungeeCord/{build["number"]}/artifact/{artifact["relativePath"]}'
        download(url, jar)
        # Bungee Jenkins does not publish per-game distributions: record exact tested build.
        return {'source':url, 'build':build['number'], 'requested_api':version, 'sha256':sha256(jar)}
    builds = request_json(f'https://fill.papermc.io/v3/projects/{platform}/versions/{version}/builds')
    if not isinstance(builds, list) or not builds:
        raise ValueError(f'No {platform} build for exactly {version}; no version fallback permitted')
    chosen = next((b for b in builds if b['channel'] == 'STABLE'), builds[0])
    artifact = chosen['downloads']['server:default']
    checksum = artifact['checksums']['sha256']
    download(artifact['url'], jar, checksum)
    return {'source':artifact['url'], 'build':chosen['id'], 'channel':chosen['channel'], 'version':version, 'sha256':checksum}


def configure(directory, p, platform):
    plugins = directory / 'plugins'
    plugins.mkdir()
    shutil.copyfile(check_artifact(p), plugins / p['filename'])
    shutil.copyfile(ROOT / 'dist' / p['id'] / 'probe.jar', plugins / 'SyntaxLab.jar')
    (directory / 'eula.txt').write_text('eula=true\n')
    if platform in ('paper', 'folia'):
        # The bundled profiler can crash before the probe runs (Paper 1.21.6).
        config = directory / 'config'
        config.mkdir()
        (config / 'paper-global.yml').write_text('spark:\n  enabled: false\n')
    (directory / 'server.properties').write_text('server-ip=127.0.0.1\nserver-port=25565\nonline-mode=true\nlevel-type=minecraft:flat\ngenerator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}\ngenerate-structures=false\nview-distance=2\nsimulation-distance=2\nspawn-protection=0\nmax-players=2\n')
    if p['plugin'] == 'LoginCoreX' and platform == 'paper':
        # Authentication is exercised on an isolated localhost standalone server.
        path = directory / 'server.properties'
        path.write_text(path.read_text().replace('online-mode=true', 'online-mode=false'))
    if platform == 'velocity':
        (directory / 'velocity.toml').write_text('config-version = "2.7"\nbind = "127.0.0.1:25577"\nonline-mode = true\nplayer-info-forwarding-mode = "NONE"\nforwarding-secret-file = "forwarding.secret"\n[servers]\nlobby = "127.0.0.1:25565"\nfactions = "127.0.0.1:25565"\nminigames = "127.0.0.1:25565"\ntry = ["lobby"]\n')
    if platform == 'bungeecord':
        (directory / 'config.yml').write_text('online_mode: true\nlisteners:\n- host: 127.0.0.1:25577\n  query_enabled: false\n  max_players: 2\n  priorities: [lobby]\nservers:\n  lobby:\n    address: 127.0.0.1:25565\n    restricted: false\nip_forward: false\n')
    if p['project'] == 'punisherx-proxy-bridge':
        data = plugins / ('punisherxbridge' if platform == 'velocity' else 'PunisherXBridge')
        data.mkdir()
        (data / 'bridge.properties').write_text('host=127.0.0.1\nport=3306\ndatabase=punisherx\nusername=root\npassword=syntaxlab\npoll-interval-ms=1000\n')


def runtime_faults(text):
    # This optional metrics adapter explicitly recovers and disables only telemetry.
    lines = [line for line in text.splitlines() if not re.search(
        r'FastStats is unavailable, metrics disabled: ClassNotFoundException: dev\.faststats\.core\.ErrorTracker', line)]
    return bool(re.search(r'NoClassDefFoundError|ClassNotFoundException|LinkageError|NoSuchMethodError|UnsupportedClassVersionError|Error occurred while (?:enabling|disabling)|Could not (?:load|enable) plugin|Unable to load plugin|Exception in thread', '\n'.join(lines)))


def runtime_java(platform, version):
    # Old Spigot rejects Java 25; old Paper native profilers can crash on it.
    return '21' if platform in ('paper','spigot','folia') and int(version.split('.')[0]) < 26 else '25'


class ServerNotReady(AssertionError):
    pass


def boot(directory, p, platform, version, attempt, *, retry=False):
    result = directory / 'probe-result.txt'
    result.unlink(missing_ok=True)
    java = os.environ['JAVA_HOME_' + runtime_java(platform, version) + '_X64'] + '/bin/java'
    args = [java,'-Xms512M','-Xmx2G','--enable-native-access=ALL-UNNAMED',
        '-Dsyntaxlab.plugin='+p['plugin'], '-Dsyntaxlab.version='+p['version'],
        '-Dsyntaxlab.id='+p.get('plugin_id',''), '-jar','server.jar']
    if platform in ('paper','spigot','folia'): args.append('--nogui')
    log_path = directory / f'boot-{attempt}{"-retry" if retry else ""}.log'
    passed = False
    with log_path.open('w') as log:
        proc = subprocess.Popen(args, cwd=directory, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT, text=True)
        try:
            # The first Paper start also remaps the server and resolves Maven dependencies.
            startup_timeout = 600 if attempt == 1 and platform in ('paper', 'folia') else 300
            deadline = time.monotonic() + startup_timeout
            while time.monotonic() < deadline and proc.poll() is None:
                if result.exists():
                    if not result.read_text().startswith('PASS '):
                        raise AssertionError(result.read_text())
                    passed = True
                    time.sleep(5)
                    break
                time.sleep(1)
            if not passed:
                reason = f'exited with code {proc.returncode}' if proc.poll() is not None else f'timed out after {startup_timeout}s'
                raise ServerNotReady(f'Runtime probe missing: server {reason}; inspect {log_path}')
            proc.stdin.write('end\n' if platform == 'bungeecord' else 'shutdown\n' if platform == 'velocity' else 'stop\n')
            proc.stdin.flush()
            if proc.wait(timeout=90) != 0: raise AssertionError('Unclean server shutdown')
        finally:
            if proc.poll() is None:
                proc.terminate()
                try: proc.wait(timeout=15)
                except subprocess.TimeoutExpired:
                    proc.kill()
                    proc.wait()
    text = log_path.read_text(errors='replace')
    # Fail on classloader/linkage faults and lifecycle failures, including during shutdown.
    if runtime_faults(text):
        raise AssertionError('Runtime or shutdown error; inspect ' + str(log_path))
    return {'boot':attempt, 'result':result.read_text(), 'log':log_path.name}


def boot_with_retry(directory, p, platform, version, attempt):
    try:
        return boot(directory, p, platform, version, attempt)
    except ServerNotReady:
        if platform != 'spigot':
            raise
        log = (directory / f'boot-{attempt}.log').read_text(errors='replace')
        # Only retry Libby's download/resolution failures, not plugin or probe failures.
        if not re.search(r"Failed to load runtime library .*: (?:Failed to download library|Library .* couldn't be resolved)", log):
            raise
        print('Spigot could not fetch a runtime dependency. Retrying in 30 seconds.', flush=True)
        time.sleep(30)
        return boot(directory, p, platform, version, attempt, retry=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--product', required=True)
    parser.add_argument('--platform', required=True)
    parser.add_argument('--version', required=True)
    args = parser.parse_args()
    p = next(p for p in manifest() if p['id'] == args.product)
    directory = ROOT / 'runtime' / (args.product+'-'+args.platform+'-'+args.version)
    directory.mkdir(parents=True, exist_ok=False)
    report = {'product':p['id'], 'platform':args.platform, 'version':args.version, 'candidate_sha256':p['sha256'], 'status':'failed'}
    try:
        report['server'] = server_jar(args.platform, args.version, directory)
        configure(directory, p, args.platform)
        report['boots'] = []
        for attempt in (1, 2):
            report['boots'].append(boot_with_retry(directory, p, args.platform, args.version, attempt))
        report['status'] = 'passed'
    except Exception as error:
        report['error'] = str(error)
        for logfile in sorted(list(directory.glob('boot-*.log')) + list(directory.glob('buildtools*.log'))):
            lines = logfile.read_text(errors='replace').splitlines()
            # Startup failures can scroll out of the tail during world generation.
            excerpt = set(range(min(60, len(lines)))) | set(range(max(0, len(lines)-100), len(lines)))
            for index, line in enumerate(lines):
                if runtime_faults(line):
                    excerpt.update(range(max(0, index-2), min(len(lines), index+20)))
            print('\n' + logfile.name + ':\n' + '\n'.join(lines[i] for i in sorted(excerpt)), flush=True)
        raise
    finally:
        (directory / 'report.json').write_text(json.dumps(report, indent=2)+'\n')

if __name__ == '__main__': main()
