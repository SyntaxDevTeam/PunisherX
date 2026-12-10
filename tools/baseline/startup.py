"""Local startup/shutdown measurement of a Paper server with and without one plugin JAR.

Baseline tool for PunisherX 2.0 (docs/2.0/BASELINE.md, section 6). Not part of CI.
Each scenario gets its own disposable server directory; run 1 is the cold start (world
generation, plugin library download, first configuration and database), the remaining runs
are warm starts of the same directory. Timestamps come from a log4j pattern with milliseconds.

    python3 tools/baseline/startup.py --jar punisherx-paper/build/libs/PunisherX-Paper-2.0.0-DEV.jar \
        --paper 26.3 --java /usr/lib/jvm/java-25-amazon-corretto/bin/java --runs 5 --work /tmp/p03c-startup
"""
import argparse
import hashlib
import json
from datetime import datetime
from pathlib import Path
import re
import shutil
import statistics
import subprocess
import time
import urllib.request

UA = 'PunisherX-baseline/1.0'
LOG4J = """<?xml version="1.0" encoding="UTF-8"?>
<Configuration status="WARN">
  <Appenders>
    <Console name="Out" target="SYSTEM_OUT">
      <PatternLayout pattern="[%d{HH:mm:ss.SSS} %level] [%logger] %msg%n"/>
    </Console>
  </Appenders>
  <Loggers>
    <Root level="info"><AppenderRef ref="Out"/></Root>
  </Loggers>
</Configuration>
"""
PROPERTIES = ('server-ip=127.0.0.1\nserver-port={port}\nonline-mode=true\nlevel-type=minecraft:flat\n'
              'generate-structures=false\nview-distance=2\nsimulation-distance=2\nspawn-protection=0\nmax-players=2\n')
LINE = re.compile(r'^\[(\d\d):(\d\d):(\d\d)\.(\d{3}) (\w+)\] \[([^\]]*)\] (.*)$')


def paper_jar(version, cache):
    with urllib.request.urlopen(urllib.request.Request(
            f'https://fill.papermc.io/v3/projects/paper/versions/{version}/builds', headers={'User-Agent': UA}), timeout=60) as r:
        builds = json.load(r)
    build = next((b for b in builds if b['channel'] == 'STABLE'), builds[0])
    artifact = build['downloads']['server:default']
    jar = cache / f'paper-{version}-{build["id"]}.jar'
    if not jar.is_file():
        with urllib.request.urlopen(urllib.request.Request(artifact['url'], headers={'User-Agent': UA}), timeout=300) as r:
            jar.write_bytes(r.read())
    if hashlib.sha256(jar.read_bytes()).hexdigest() != artifact['checksums']['sha256']:
        raise ValueError('Paper checksum mismatch')
    return jar, {'version': version, 'build': build['id'], 'channel': build['channel'], 'sha256': artifact['checksums']['sha256']}


def seconds(match):
    h, m, s, ms = (int(match.group(i)) for i in range(1, 5))
    return h * 3600 + m * 60 + s + ms / 1000


def heap_after_gc(java, pid):
    """Heap and metaspace in use after a full GC, 5 s after "Done" (jcmd from the same JDK)."""
    jcmd = str(Path(java).parent / 'jcmd')
    subprocess.run([jcmd, str(pid), 'GC.run'], capture_output=True, text=True, timeout=60)
    info = subprocess.run([jcmd, str(pid), 'GC.heap_info'], capture_output=True, text=True, timeout=60).stdout
    counters = subprocess.run([jcmd, str(pid), 'PerfCounter.print'], capture_output=True, text=True, timeout=60).stdout
    heap = re.search(r'heap\s+total.*?used (\d+)K', info)
    meta = re.search(r'^sun\.gc\.metaspace\.used=(\d+)$', counters, re.M)
    loaded = re.search(r'^java\.cls\.loadedClasses=(\d+)$', counters, re.M)
    return {'heap_used_after_gc_mib': round(int(heap.group(1)) / 1024, 1) if heap else None,
            'metaspace_used_mib': round(int(meta.group(1)) / 1048576, 1) if meta else None,
            'loaded_classes': int(loaded.group(1)) if loaded else None}


def boot(directory, java, plugin, heap, timeout=600):
    args = [java, f'-Xms{heap}', f'-Xmx{heap}', '--enable-native-access=ALL-UNNAMED',
            '-Dlog4j.configurationFile=log4j2-baseline.xml', '-Dterminal.jline=false', '-Dterminal.ansi=false',
            '-jar', 'server.jar', '--nogui']
    lines, done_reported, t_done, t_stop, memory = [], None, None, None, {}
    started = time.monotonic()
    proc = subprocess.Popen(args, cwd=directory, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, bufsize=1)
    try:
        for raw in proc.stdout:
            now = time.monotonic()
            lines.append(raw.rstrip('\n'))
            if t_done is None and re.search(r'Done \(([\d.,]+)s\)!', raw):
                done_reported = float(re.search(r'Done \(([\d.,]+)s\)!', raw).group(1).replace(',', '.'))
                t_done = now
                time.sleep(5)  # let delayed start-up tasks log before stopping
                memory = heap_after_gc(java, proc.pid)
                proc.stdin.write('stop\n'); proc.stdin.flush()
                t_stop = time.monotonic()
            if now - started > timeout:
                raise TimeoutError('server did not finish in time')
        code = proc.wait(timeout=120)
    finally:
        if proc.poll() is None:
            proc.kill(); proc.wait()
    exited = time.monotonic()
    if t_done is None or code != 0:
        (directory / 'failed.log').write_text('\n'.join(lines))
        raise RuntimeError(f'server failed (exit {code}); see {directory / "failed.log"}')
    parsed = [(seconds(m), m.group(6), m.group(7)) for m in map(LINE.match, lines) if m]
    result = {'done_reported_s': done_reported, 'wall_to_done_s': round(t_done - started, 3),
              'stop_to_exit_s': round(exited - t_stop, 3), **memory}
    # Plugin libraries are resolved between these two lines (Paper PluginLoader, before the server starts).
    init = [t for t, _, msg in parsed if msg == 'Initializing plugins...' or re.match(r'Initialized \d+ plugins?$', msg)]
    result['plugin_init_phase_ms'] = round((init[1] - init[0]) * 1000) if len(init) == 2 else None
    result['library_resolver_lines'] = sum(1 for _, logger, _ in parsed if logger == 'MavenLibraryResolver')
    # POSTWORLD plugins enable right after the level is prepared; the next vanilla/spark line marks the end.
    # Plugin and library loggers (SyntaxCore logs with an empty name, HikariCP) interleave and are skipped.
    server = re.compile(r'^(net\.minecraft\.|spark$|Minecraft$)')
    level = next((i for i, (_, _, msg) in enumerate(parsed) if msg.startswith('Done preparing level')), None)
    if level is not None:
        nxt = next((t for t, logger, _ in parsed[level + 1:] if server.match(logger)), None)
        result['level_ready_to_next_server_line_ms'] = None if nxt is None else round((nxt - parsed[level][0]) * 1000)
    if plugin:
        enabling = next((i for i, (_, _, msg) in enumerate(parsed) if msg.startswith(f'Enabling {plugin} v')), None)
        if enabling is None:
            raise RuntimeError(f'{plugin} was not enabled')
        nxt = next((t for t, logger, _ in parsed[enabling + 1:] if server.match(logger)), None)
        result['enable_span_ms'] = None if nxt is None else round((nxt - parsed[enabling][0]) * 1000)
    stopping = next((t for t, _, msg in parsed if msg == 'Stopping server'), None)
    if plugin and stopping is not None:
        disabling = next((t for t, _, msg in parsed if msg.startswith(f'Disabling {plugin} v')), None)
        after = next((t for t, logger, _ in parsed if disabling is not None and t > disabling and server.match(logger)), None)
        result['disable_span_ms'] = None if after is None else round((after - disabling) * 1000)
        result['plugin_log'] = [f'{t:.3f} [{logger}] {msg}' for t, logger, msg in parsed if plugin in logger][:80]
    faults = [l for l in lines if re.search(r'Exception|Error occurred|Could not (load|enable)', l)]
    result['fault_lines'] = faults[:20]
    (directory / f'boot-{int(time.time() * 1000)}.log').write_text('\n'.join(lines))
    return result


def summary(values):
    values = [v for v in values if v is not None]
    if not values:
        return None
    return {'n': len(values), 'median': round(statistics.median(values), 3),
            'min': round(min(values), 3), 'max': round(max(values), 3)}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--jar', required=True, type=Path)
    parser.add_argument('--plugin', default='PunisherX')
    parser.add_argument('--paper', required=True)
    parser.add_argument('--java', required=True)
    parser.add_argument('--runs', type=int, default=5, help='warm starts after the cold start')
    parser.add_argument('--heap', default='2G')
    parser.add_argument('--work', required=True, type=Path)
    args = parser.parse_args()
    args.work.mkdir(parents=True, exist_ok=True)
    cache = args.work / 'cache'; cache.mkdir(exist_ok=True)
    server, identity = paper_jar(args.paper, cache)
    java_version = subprocess.run([args.java, '-version'], capture_output=True, text=True).stderr.splitlines()[0]
    report = {'paper': identity, 'java': java_version, 'heap': args.heap, 'plugin_jar': args.jar.name,
              'plugin_sha256': hashlib.sha256(args.jar.read_bytes()).hexdigest(),
              'started': datetime.now().isoformat(timespec='seconds'), 'scenarios': {}}
    shared = cache / f'paper-cache-{args.paper}'
    scenarios = [('server-only', None), ('with-plugin', args.plugin)]
    if not shared.is_dir():
        scenarios.insert(0, ('prime', None))
    for index, (name, plugin) in enumerate(scenarios):
        directory = args.work / f'{args.paper}-{name}'
        if directory.exists():
            shutil.rmtree(directory)
        (directory / 'plugins').mkdir(parents=True)
        shutil.copyfile(server, directory / 'server.jar')
        (directory / 'eula.txt').write_text('eula=true\n')
        (directory / 'server.properties').write_text(PROPERTIES.format(port=25600 + index))
        (directory / 'log4j2-baseline.xml').write_text(LOG4J)
        if plugin:
            shutil.copyfile(args.jar, directory / 'plugins' / args.jar.name)
        # Paper downloads and patches the vanilla server on the first start of every directory;
        # a priming boot fills a shared cache so cold starts measure only world/plugin initialisation.
        if name == 'prime':
            boot(directory, args.java, None, args.heap)
            shutil.copytree(directory / 'cache', shared)
            continue
        shutil.copytree(shared, directory / 'cache')
        runs = [boot(directory, args.java, plugin, args.heap) for _ in range(args.runs + 1)]
        warm = runs[1:]
        report['scenarios'][name] = {
            'cold': {k: v for k, v in runs[0].items() if k != 'plugin_log'},
            'warm': {key: summary([r.get(key) for r in warm])
                     for key in ('done_reported_s', 'wall_to_done_s', 'stop_to_exit_s', 'plugin_init_phase_ms',
                                 'library_resolver_lines', 'level_ready_to_next_server_line_ms', 'enable_span_ms',
                                 'disable_span_ms', 'heap_used_after_gc_mib', 'metaspace_used_mib', 'loaded_classes')},
            'warm_fault_lines': sorted({l for r in warm for l in r['fault_lines']})[:20],
            'plugin_log_last_warm': warm[-1].get('plugin_log') if warm else None,
        }
    out = args.work / 'startup-report.json'
    out.write_text(json.dumps(report, indent=2, ensure_ascii=False) + '\n')
    print(out)


if __name__ == '__main__':
    main()
