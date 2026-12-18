"""Shared CI contract: build once, test exact bytes, publish dev/snapshot only."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
import tomllib
import urllib.request
import urllib.error
import zipfile
from datetime import datetime, timezone

ROOT = Path(__file__).resolve().parents[2]
UA = 'SyntaxLab/1.0 (https://syntaxdevteam.pl)'

def output_root():
    return Path(os.environ.get('SYNTAXLAB_OUTPUT_ROOT', ROOT))

def sha256(path):
    with Path(path).open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()

def channel(version):
    return 'snapshot' if 'SNAPSHOT' in version.upper() else 'dev'

def versions(source):
    if not source:
        return []
    text = (ROOT / source).read_text()
    text = re.sub(r'/\*.*?\*/|//[^\n]*', '', text, flags=re.S)
    match = re.search(r'\bval\s+SUPPORTED_VERSIONS\b[^=]*=\s*setOf\s*\(', text)
    if not match:
        raise ValueError(f'No explicit supported versions in {source}')
    start = end = match.end()
    depth = 1
    while depth and end < len(text):
        depth += (text[end] == '(') - (text[end] == ')')
        end += 1
    body = text[start:end-1]
    pattern = r'SemanticVersion\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*\)'
    values = re.findall(pattern, body)
    if depth or not values or re.sub(pattern, '', body).replace(',', '').strip():
        raise ValueError(f'Invalid supported version set: {source}')
    return list(dict.fromkeys(f'{int(a)}.{int(b)}' + (f'.{int(c)}' if int(c) else '') for a,b,c in values))

def request_json(url):
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': UA}), timeout=60) as response:
        return json.load(response)

def spigot_build_version(build_data):
    if not isinstance(build_data, str) or not re.fullmatch(r'[0-9a-f]{40}', build_data):
        raise ValueError(f'Invalid Spigot BuildData commit: {build_data!r}')
    info = request_json(
        'https://hub.spigotmc.org/stash/rest/api/1.0/projects/SPIGOT/repos/builddata/'
        f'raw/info.json?at={build_data}')
    actual = info.get('minecraftVersion') if isinstance(info, dict) else None
    # BuildTools drops this suffix when naming its final server JAR.
    if isinstance(actual, str):
        actual = actual.removesuffix('_unobfuscated')
    if not isinstance(actual, str) or not re.fullmatch(r'\d+\.\d+(?:\.\d+)?', actual):
        raise ValueError(f'Invalid Minecraft version in Spigot BuildData {build_data}: {actual!r}')
    return actual

def download(url, path, checksum=None):
    if not url.startswith('https://'):
        raise ValueError('HTTPS download required')
    with urllib.request.urlopen(urllib.request.Request(url, headers={'User-Agent': UA}), timeout=120) as response:
        with Path(path).open('wb') as output:
            shutil.copyfileobj(response, output)
    if checksum and sha256(path) != checksum:
        raise ValueError(f'Download checksum mismatch: {path}')
    if not zipfile.is_zipfile(path):
        raise ValueError(f'Not a JAR: {path}')

def config():
    return json.loads((ROOT / 'tools/ci/products.json').read_text())

def gradle(*args):
    return subprocess.check_output(['bash', './gradlew', *args, '--console=plain', '--no-daemon'], cwd=ROOT, text=True)

def stage():
    dist = output_root() / 'dist'
    if dist.exists(): shutil.rmtree(dist)
    dist.mkdir()
    records = []
    for product in config():
        p = dict(product)
        properties = gradle('-q', p['gradle_project'] + ':properties')
        found = re.findall(r'^version: (.+)$', properties, flags=re.M)
        if len(found) != 1 or not re.fullmatch(r'[0-9][A-Za-z0-9.\-+]*', found[0]):
            raise ValueError(f'Invalid/unresolved version for {p["id"]}: {found}')
        version = p['version'] = found[0]
        expected = ROOT / p['jar_dir'] / f'{p["archive_base"]}-{version}.jar'
        if not expected.is_file():
            raise ValueError(f'Expected unique distribution missing: {expected}')
        with zipfile.ZipFile(expected) as jar:
            descriptor_name = {'paper': 'paper-plugin.yml', 'spigot': 'plugin.yml',
                               'velocity': 'velocity-plugin.json', 'bungeecord': 'bungee.yml'}[p['platform']]
            descriptor = jar.read(descriptor_name).decode()
            if '${' in descriptor or version not in descriptor:
                raise ValueError(f'Unexpanded/mismatched descriptor: {expected}')
            p['folia'] = bool(re.search(r'^folia-supported:\s*true\s*$', descriptor, re.M))
            if p['platform'] == 'velocity':
                p['plugin_id'] = json.loads(descriptor)['id']
        p['channel'] = channel(version)
        p['game_versions'] = versions(p.get('version_source', ''))
        p['filename'] = f'{p["artifact_base"]}-{version}.jar'
        directory = dist / p['id']
        directory.mkdir()
        shutil.copyfile(expected, directory / p['filename'])
        p['sha256'] = sha256(expected)
        p['size'] = expected.stat().st_size
        if p['channel'] == 'snapshot':
            probe = {'velocity': 'VelocityProbe', 'bungeecord': 'BungeeProbe'}.get(p['platform'], 'Probe')
            print(gradle('-I', 'tools/ci/probe.init.gradle', f'-PsyntaxLabProbe={probe}', p['gradle_project'] + ':syntaxLabProbeClasses'))
            classes = ROOT / p['jar_dir'].removesuffix('/libs') / 'syntaxlab-probe'
            with zipfile.ZipFile(directory / 'probe.jar', 'w') as jar:
                compiled = list(classes.rglob('*.class'))
                if not compiled: raise ValueError('No compiled probe')
                for file in compiled: jar.write(file, file.relative_to(classes))
                if p['platform'] == 'velocity':
                    jar.writestr('velocity-plugin.json', json.dumps({'id':'syntaxlab', 'name':'SyntaxLab', 'version':'1',
                        'main':'syntaxlab.VelocityProbe', 'dependencies':[{'id':p['plugin_id'], 'optional':False}]}))
                elif p['platform'] == 'bungeecord':
                    jar.writestr('bungee.yml', f'name: SyntaxLab\nversion: "1"\nmain: syntaxlab.BungeeProbe\ndepends: [{p["plugin"]}]\n')
                else:
                    jar.writestr('plugin.yml', f'name: SyntaxLab\nversion: "1"\nmain: syntaxlab.Probe\napi-version: "1.20"\ndepend: [{p["plugin"]}]\n')
                    jar.writestr('paper-plugin.yml', f'name: SyntaxLab\nversion: "1"\nmain: syntaxlab.Probe\napi-version: "1.20"\nfolia-supported: true\ndependencies:\n  server:\n    {p["plugin"]}:\n      load: BEFORE\n      required: true\n      join-classpath: true\n')
        if p.get('permission_catalog'):
            stage_catalog(p, directory)
        (directory / 'artifact.json').write_text(json.dumps(p, indent=2) + '\n')
        records.append(p)
    check_catalog_owners(records)
    (dist / 'manifest.json').write_text(json.dumps(records, indent=2) + '\n')

def stage_catalog(p, directory):
    """Stages the permission catalog of the tested build next to its JAR (role generator on SyntaxDevTeam.pl)."""
    source = ROOT / p['permission_catalog']
    if not source.is_file():
        raise ValueError(f'Permission catalog missing (is permissionCatalog configured for {p["gradle_project"]}?): {source}')
    try:
        catalog = json.loads(source.read_text(encoding='utf-8'))
    except json.JSONDecodeError as error:
        raise ValueError(f'Permission catalog is not JSON: {source}: {error}') from error
    if not isinstance(catalog, dict) or catalog.get('schema') not in (1, 2) or not catalog.get('permissions'):
        raise ValueError(f'Not a permission catalog (schema 1 or 2 with permissions): {source}')
    if catalog.get('version') != p['version']:
        raise ValueError(f'Permission catalog version {catalog.get("version")} does not match {p["id"]} {p["version"]}')
    target = directory / 'permissions.json'
    shutil.copyfile(source, target)
    p['catalog_file'] = 'permissions.json'
    p['catalog_sha256'] = sha256(target)

def check_catalog_owners(records):
    """The portal keeps one catalog per project and version: only one product of a project may send it."""
    owners = {}
    for p in records:
        if p.get('catalog_file'):
            if p['project'] in owners:
                raise ValueError(f'Both {owners[p["project"]]} and {p["id"]} publish a permission catalog for {p["project"]}')
            owners[p['project']] = p['id']

def check_catalog(p):
    catalog = output_root() / 'dist' / p['id'] / p['catalog_file']
    if sha256(catalog) != p['catalog_sha256']:
        raise ValueError(f'Permission catalog changed after build: {catalog}')
    return catalog

def manifest():
    return json.loads((output_root() / 'dist/manifest.json').read_text())

def check_artifact(p):
    artifact = output_root() / 'dist' / p['id'] / p['filename']
    if sha256(artifact) != p['sha256'] or artifact.stat().st_size != p['size']:
        raise ValueError(f'Candidate changed after build: {artifact}')
    return artifact

def plan():
    matrix = []
    unavailable = []
    spigot_versions_by_ref = {}
    records = manifest()
    catalog = tomllib.loads((ROOT / 'gradle/libs.versions.toml').read_text())['versions']
    for p in records:
        check_artifact(p)
        if p['channel'] != 'snapshot': continue
        targets = p['game_versions'] if p['platform'] in ('paper', 'spigot') else [catalog[p['platform']+'-api'].split('-R')[0]]
        if p['platform'] == 'spigot':
            available = []
            for version in targets:
                try:
                    revision = request_json(f'https://hub.spigotmc.org/versions/{version}.json')
                except urllib.error.HTTPError as error:
                    if error.code != 404: raise
                    error.close()
                    unavailable.append({'product':p['id'], 'platform':'spigot', 'version':version, 'reason':'No official BuildTools revision'})
                    continue
                build_data = revision['refs']['BuildData']
                if build_data not in spigot_versions_by_ref:
                    spigot_versions_by_ref[build_data] = spigot_build_version(build_data)
                actual = spigot_versions_by_ref[build_data]
                if actual != version:
                    unavailable.append({'product':p['id'], 'platform':'spigot', 'version':version,
                        'reason':f'Official BuildTools revision builds {actual}, not {version}',
                        'actual_version':actual, 'build_data_ref':build_data})
                    continue
                available.append(version)
            if not available: raise ValueError(f'No Spigot revisions for {p["id"]}')
            p['declared_game_versions'] = p['game_versions']
            p['game_versions'] = targets = available
        if p['platform'] == 'paper':
            groups = request_json('https://fill.papermc.io/v3/projects/paper')['versions']
            published = {v for group in groups.values() for v in group}
            unavailable.extend({'product':p['id'], 'platform':'paper', 'version':v, 'reason':'No official distribution'} for v in targets if v not in published)
            targets = [v for v in targets if v in published]
            if not targets: raise ValueError(f'No Paper runtimes for {p["id"]}')
            p['declared_game_versions'] = p['game_versions']
            p['game_versions'] = targets
        for version in targets:
            matrix.append({'product':p['id'], 'platform':p['platform'], 'version':version})
        if p['folia']:
            # Folia does not ship every Minecraft patch. Record the actual published coverage.
            groups = request_json('https://fill.papermc.io/v3/projects/folia')['versions']
            published = {v for group in groups.values() for v in group}
            available = [v for v in p.get('declared_game_versions', p['game_versions']) if v in published]
            if not available: raise ValueError(f'No Folia runtime for {p["id"]}')
            for version in available:
                matrix.append({'product':p['id'], 'platform':'folia', 'version':version})
    output = {'include':matrix, 'unavailable':unavailable}
    if len(matrix) > 256: raise ValueError('GitHub matrix limit exceeded')
    dist = output_root() / 'dist'
    (dist / 'manifest.json').write_text(json.dumps(records, indent=2) + '\n')
    (dist / 'coverage.json').write_text(json.dumps(output, indent=2) + '\n')
    with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
        out.write('matrix=' + json.dumps({'include':matrix}, separators=(',', ':')) + '\n')
        out.write('has_snapshot=' + str(bool(matrix)).lower() + '\n')

def publish():
    token = os.environ.get('BUILD_CI_TOKEN', '')
    if not token: raise ValueError('Missing BUILD_CI_TOKEN')
    after = os.environ['GITHUB_SHA']
    before = os.environ.get('GITHUB_BEFORE', '')
    revision = after + '^!'
    if re.fullmatch(r'[0-9a-f]{40}', before) and before != '0'*40:
        if subprocess.run(['git', 'merge-base', '--is-ancestor', before, after], cwd=ROOT).returncode == 0:
            revision = before + '..' + after
    raw = subprocess.check_output(['git', 'log', '--format=%H%x1f%cI%x1f%s', revision], cwd=ROOT, text=True)
    commits = [dict(zip(('sha','time','message'), line.split('\x1f',2))) for line in raw.splitlines() if line]
    for p in manifest():
        artifact = check_artifact(p)
        metadata = {'id':int(os.environ['GITHUB_RUN_ID']), 'time':datetime.now(timezone.utc).isoformat(),
                    'channel':p['channel'], 'platform':p['platform'], 'compatible_platforms':[p['platform']],
                    'platform_family':p['family'], 'game_versions':p['game_versions'], 'version':p['version'],
                    'build_number':os.environ['GITHUB_RUN_NUMBER'], 'branch':os.environ['GITHUB_REF_NAME'],
                    'commit_sha':after, 'filename':p['filename'], 'sha256':p['sha256'], 'size':p['size'], 'commits':commits[:100]}
        meta = artifact.parent / 'build-info.json'
        meta.write_text(json.dumps(metadata, ensure_ascii=False))
        # Do not retry POST automatically: the server may already have accepted the artifact.
        subprocess.run(['curl','--fail-with-body','--connect-timeout','20','--max-time','180', '-X','POST',
            'https://syntaxdevteam.pl/api/v2/builds/ci/' + p['project'], '-H','X-Build-Token: '+token,
            '-F',f'metadata=<{meta};type=application/json',
            '-F',f'artifact=@{artifact};filename={p["filename"]};type=application/java-archive'], check=True)
    for p in manifest():
        if not p.get('catalog_file'): continue
        catalog = check_catalog(p)
        # Re-sending the same version replaces it on the portal, so a rerun is harmless.
        subprocess.run(['curl','--fail-with-body','--connect-timeout','20','--max-time','60', '-X','POST',
            'https://syntaxdevteam.pl/api/v2/builds/ci/' + p['project'] + '/permissions', '-H','X-Build-Token: '+token,
            '-H','Content-Type: application/json','--data-binary','@'+str(catalog)], check=True)

def release():
    records = [p for p in manifest() if p['channel'] == 'snapshot']
    if not records: return
    tag = 'snapshot-' + os.environ['GITHUB_RUN_NUMBER'] + '-' + os.environ['GITHUB_SHA'][:12]
    # A rerun resumes this immutable release; it does not create another version/tag.
    repo = os.environ['GITHUB_REPOSITORY']
    exists = subprocess.run(['gh','release','view',tag,'--repo',repo], stdout=subprocess.DEVNULL).returncode == 0
    if not exists:
        subprocess.run(['gh','release','create',tag,'--repo',repo,'--target',os.environ['GITHUB_SHA'],
            '--prerelease','--latest=false','--generate-notes','--title',f'SNAPSHOT build {os.environ["GITHUB_RUN_NUMBER"]}'], check=True)
    files = [str(check_artifact(p)) for p in records]
    dist = output_root() / 'dist'
    files += [str(dist / 'manifest.json'), str(dist / 'coverage.json')]
    checksums = dist / 'SHA256SUMS'
    checksums.write_text(''.join(f'{p["sha256"]}  {p["filename"]}\n' for p in records))
    subprocess.run(['gh','release','upload',tag,'--repo',repo,'--clobber',*files,str(checksums)], check=True)

if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    parser.add_argument('command', choices=['stage','plan','publish','release'])
    globals()[parser.parse_args().command]()
