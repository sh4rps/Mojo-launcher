#!/usr/bin/env python3
"""Minecraft server host for GitHub Actions (stdlib only).
Downloads the jar, installs addons, opens a bore.pub tunnel, runs the server and
listens for commands in a GitHub issue. Writes restart=true/false to GITHUB_OUTPUT."""
import os, sys, re, json, base64, time, shutil, signal, threading, subprocess, tarfile, urllib.request, urllib.error, urllib.parse
from collections import deque

E = os.environ.get
NAME = E('NAME', 'server'); SOFTWARE = E('SOFTWARE', 'paper').lower(); VERSION = (E('VERSION') or 'latest').strip()
RAM = int(E('RAM') or 4); ADDONS = E('ADDONS', ''); PROPS = E('PROPS', ''); ISSUE = E('ISSUE', ''); REPO = E('REPO', '')
TOKEN = E('GH_TOKEN', ''); DOMAIN = (E('DOMAIN') or '').strip().lower().rstrip('.'); CF = E('CF_TOKEN', '').strip(); RUN_MIN = int(E('RUN_MINUTES') or 340)
SRV = os.path.abspath('server'); UA = {'User-Agent': 'robinsbot-mchost/1.0 (github.com/sh4rps/Mojo-launcher)'}
LOG = deque(maxlen=300); STATE = {'state': 'starting', 'addr': '', 'players': [], 'version': '', 'software': SOFTWARE, 'ram': RAM, 'started': int(time.time()), 'domain': ''}
proc = None; stop_req = False; restart_local = False; lock = threading.Lock(); dirty = True

def out(k, v):
    p = E('GITHUB_OUTPUT')
    if p:
        with open(p, 'a') as f: f.write(f'{k}={v}\n')

def log(s):
    global dirty
    s = re.sub(r'\x1b\[[0-9;]*[A-Za-z]', '', s.rstrip('\n'))
    with lock: LOG.append(s); dirty = True
    print(s, flush=True)

def http(url, timeout=60, headers=None, data=None):
    h = dict(UA); h.update(headers or {})
    with urllib.request.urlopen(urllib.request.Request(url, headers=h, data=data), timeout=timeout) as r: return r.read()

def jget(url, **kw): return json.loads(http(url, **kw))

def download(url, dest):
    log(f'[host] downloading {url}')
    os.makedirs(os.path.dirname(dest) or '.', exist_ok=True)
    tmp = dest + '.part'
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=120) as r, open(tmp, 'wb') as f: shutil.copyfileobj(r, f, 1 << 20)
    os.replace(tmp, dest)

# ---------------- jar resolution ----------------
def vkey(v): return [int(x) if x.isdigit() else 0 for x in re.split(r'[.\-]', v)]
def is_release(v): return re.fullmatch(r'\d+(\.\d+)*', v) is not None

def resolve_paper(project):
    v = VERSION
    try:  # fill v3
        info = jget(f'https://fill.papermc.io/v3/projects/{project}')
        vers = [x for g in info['versions'].values() for x in g]
        rel = sorted([x for x in vers if is_release(x)], key=vkey)
        if v == 'latest': v = rel[-1]
        b = jget(f'https://fill.papermc.io/v3/projects/{project}/versions/{v}/builds/latest')
        return v, b['downloads']['server:default']['url']
    except Exception as e:
        log(f'[host] fill v3 failed ({e}), trying v2')
    info = jget(f'https://api.papermc.io/v2/projects/{project}')
    if v == 'latest': v = sorted([x for x in info['versions'] if is_release(x)], key=vkey)[-1]
    bs = jget(f'https://api.papermc.io/v2/projects/{project}/versions/{v}/builds')['builds']
    bs = [b for b in bs if b.get('channel', 'default') == 'default'] or bs
    b = bs[-1]
    return v, f"https://api.papermc.io/v2/projects/{project}/versions/{v}/builds/{b['build']}/downloads/{b['downloads']['application']['name']}"

def resolve_purpur():
    v = VERSION
    if v == 'latest': v = sorted([x for x in jget('https://api.purpurmc.org/v2/purpur')['versions'] if is_release(x)], key=vkey)[-1]
    return v, f'https://api.purpurmc.org/v2/purpur/{v}/latest/download'

def resolve_fabric():
    games = jget('https://meta.fabricmc.net/v2/versions/game')
    v = VERSION
    if v == 'latest': v = [g['version'] for g in games if g['stable']][0]
    loader = [x['version'] for x in jget('https://meta.fabricmc.net/v2/versions/loader') if x['stable']][0]
    inst = [x['version'] for x in jget('https://meta.fabricmc.net/v2/versions/installer') if x['stable']][0]
    return v, f'https://meta.fabricmc.net/v2/versions/loader/{v}/{loader}/{inst}/server/jar'

def resolve_vanilla():
    m = jget('https://piston-meta.mojang.com/mc/game/version_manifest_v2.json')
    v = VERSION if VERSION != 'latest' else m['latest']['release']
    ent = [x for x in m['versions'] if x['id'] == v]
    if not ent: raise SystemExit(f'unknown vanilla version {v}')
    return v, jget(ent[0]['url'])['downloads']['server']['url']

def resolve():
    if SOFTWARE in ('paper', 'folia'): return resolve_paper(SOFTWARE)
    if SOFTWARE == 'purpur': return resolve_purpur()
    if SOFTWARE == 'fabric': return resolve_fabric()
    if SOFTWARE == 'vanilla': return resolve_vanilla()
    raise SystemExit(f'unknown software {SOFTWARE}')

def java_for(v):
    p = vkey(v); major = p[0]; minor = p[1] if len(p) > 1 else 0; patch = p[2] if len(p) > 2 else 0
    if major >= 26: want = ['25', '21']
    elif (major, minor, patch) >= (1, 20, 5): want = ['21']
    elif (major, minor) >= (1, 17): want = ['17']
    else: want = ['8']
    for w in want:
        home = E(f'JAVA_HOME_{w}_X64')
        if home and os.path.exists(home + '/bin/java'): return home + '/bin/java', w
    return 'java', '?'

# ---------------- addons (Modrinth) ----------------
def loaders_for(kind):
    if kind == 'datapack': return ['datapack']
    if kind == 'mod': return ['fabric']
    return {'purpur': ['purpur', 'paper', 'spigot', 'bukkit'], 'folia': ['folia', 'paper'], 'paper': ['paper', 'spigot', 'bukkit']}.get(SOFTWARE, ['paper', 'spigot', 'bukkit'])

def dest_dir(kind):
    return os.path.join(SRV, {'plugin': 'plugins', 'datapack': os.path.join('world', 'datapacks'), 'mod': 'mods'}[kind])

def installed_db():
    try: return json.load(open(os.path.join(SRV, '.mchost-installed.json')))
    except Exception: return {}

def install_addon(kind, slug, url=None):
    kind = kind.lower()
    if kind not in ('plugin', 'datapack', 'mod'): log(f'[host] bad addon type {kind}'); return
    if kind == 'plugin' and SOFTWARE in ('fabric', 'vanilla'): log(f'[host] {SOFTWARE} cannot load plugins, skipped {slug}'); return
    if kind == 'mod' and SOFTWARE != 'fabric': log(f'[host] mods need the fabric software, skipped {slug}'); return
    key = f'{kind}:{url or slug}'
    db = installed_db()
    try:
        if url:
            fn = urllib.parse.unquote(url.split('?')[0].rsplit('/', 1)[-1]) or f'{slug}.jar'
            furl = url
        else:
            q = urllib.parse.urlencode({'loaders': json.dumps(loaders_for(kind)), 'game_versions': json.dumps([STATE['version']])})
            vs = jget(f'https://api.modrinth.com/v2/project/{urllib.parse.quote(slug)}/version?{q}')
            if not vs: log(f'[host] {slug}: no version for {SOFTWARE} {STATE["version"]} on Modrinth'); return
            f = [x for x in vs[0]['files'] if x.get('primary')] or vs[0]['files']
            fn, furl = f[0]['filename'], f[0]['url']
        d = dest_dir(kind); target = os.path.join(d, fn)
        if db.get(key) == fn and os.path.exists(target): log(f'[host] {slug or fn} already installed'); return
        if db.get(key) and db[key] != fn:
            try: os.remove(os.path.join(d, db[key]))
            except OSError: pass
        download(furl, target)
        db[key] = fn
        json.dump(db, open(os.path.join(SRV, '.mchost-installed.json'), 'w'))
        log(f'[host] installed {kind} {fn}' + (' (restart the server to load it)' if kind != 'datapack' else ' (run /reload)'))
    except Exception as e:
        log(f'[host] addon {slug or url} failed: {e}')

def install_all():
    for tok in [t.strip() for t in re.split(r'[,\n]', ADDONS) if t.strip()]:
        if tok.startswith('url:'):
            kind, _, url = tok[4:].partition(':'); install_addon(kind, '', url)
        elif ':' in tok:
            kind, slug = tok.split(':', 1); install_addon(kind, slug)

# ---------------- GitHub issue channel ----------------
def gh(method, path, body=None, etag=None):
    h = {'Authorization': f'Bearer {TOKEN}', 'Accept': 'application/vnd.github+json', 'X-GitHub-Api-Version': '2022-11-28', 'User-Agent': UA['User-Agent']}
    if etag: h['If-None-Match'] = etag
    req = urllib.request.Request('https://api.github.com' + path, method=method, headers=h, data=json.dumps(body).encode() if body is not None else None)
    try:
        with urllib.request.urlopen(req, timeout=30) as r: return r.status, json.loads(r.read() or b'null'), r.headers.get('ETag')
    except urllib.error.HTTPError as e:
        if e.code == 304: return 304, None, etag
        raise

MARK = f'<!--mcstatus:{NAME}|'
status_id = None; last_id = 0
AUTH = {'OWNER', 'MEMBER', 'COLLABORATOR'}

def init_channel():
    global status_id, last_id
    if not (ISSUE and REPO and TOKEN): log('[host] no control issue configured'); return
    page = 1
    while page <= 10:
        _, cs, _ = gh('GET', f'/repos/{REPO}/issues/{ISSUE}/comments?per_page=100&page={page}')
        if not cs: break
        for c in cs:
            last_id = max(last_id, c['id'])
            if c['body'].startswith(MARK): status_id = c['id']
            if c['body'].startswith(f'<!--mcfile:{NAME}|'): globals()['file_id'] = c['id']
        page += 1

def status_body():
    with lock: tail = '\n'.join(list(LOG)[-80:])
    tail = tail.replace('```', "'''")[-9000:]
    s = dict(STATE); s['updated'] = int(time.time())
    return (f"{MARK}{json.dumps(s)}-->\n**{NAME}** - {s['state']} - {s['software']} {s['version']} - {s['ram']} GB\n"
            f"Address: `{s['addr'] or 'waiting for tunnel...'}`\n" + (f"Domain: `{DOMAIN}`\n" if DOMAIN else '') + f"Players: {', '.join(s['players']) or 'none'}\n```\n{tail}\n```")

def push_status():
    global status_id
    if not (ISSUE and REPO and TOKEN): return
    try:
        if status_id: gh('PATCH', f'/repos/{REPO}/issues/comments/{status_id}', {'body': status_body()})
        else: status_id = gh('POST', f'/repos/{REPO}/issues/{ISSUE}/comments', {'body': status_body()})[1]['id']
    except Exception as e: print('status push failed', e, flush=True)

cmd_etag = None; cmd_since = time.strftime('%Y-%m-%dT%H:%M:%SZ', time.gmtime(time.time() - 60))

def poll_commands():
    global last_id, cmd_etag, cmd_since, stop_req
    if not (ISSUE and REPO and TOKEN): return
    try: st, cs, et = gh('GET', f'/repos/{REPO}/issues/{ISSUE}/comments?per_page=100&since={cmd_since}', etag=cmd_etag)
    except Exception as e: print('poll failed', e, flush=True); return
    if st == 304: return
    cmd_etag = et
    for c in sorted(cs, key=lambda c: c['id']):
        if c['id'] <= last_id: continue
        last_id = c['id']
        body = c['body'].strip()
        if c['id'] == status_id or body.startswith(MARK) or body.startswith('<!--mcfile') or not body.startswith('/'): continue
        if c.get('author_association') not in AUTH: log(f"[host] ignored command from {c['user']['login']} (not a collaborator)"); continue
        handle(body.split('\n')[0][1:].strip(), body, c['id'])

file_id = None

def safe(rel):
    full = os.path.realpath(os.path.join(SRV, (rel or '').lstrip('/')))
    if full != SRV and not full.startswith(SRV + os.sep): raise ValueError('path outside the server folder')
    return full

def file_reply(req, op, path, ok, payload):
    global file_id
    head = json.dumps({'req': req, 'op': op, 'path': path, 'ok': ok})
    body = f'<!--mcfile:{NAME}|{head}-->\n```\n{payload}\n```'
    try:
        if file_id: gh('PATCH', f'/repos/{REPO}/issues/comments/{file_id}', {'body': body})
        else: file_id = gh('POST', f'/repos/{REPO}/issues/{ISSUE}/comments', {'body': body})[1]['id']
    except Exception as e: print('file reply failed', e, flush=True)

def file_cmd(op, arg, body, req):
    try:
        full = safe(arg)
        if op == 'ls':
            items = []
            for n in sorted(os.listdir(full), key=str.lower)[:300]:
                q = os.path.join(full, n); d = os.path.isdir(q)
                items.append({'n': n, 'd': d, 's': 0 if d else os.path.getsize(q)})
            file_reply(req, op, arg, True, json.dumps(items))
        elif op == 'cat':
            if os.path.getsize(full) > 40000: raise ValueError('file is larger than 40 KB, cannot open it here')
            file_reply(req, op, arg, True, base64.b64encode(open(full, 'rb').read()).decode())
        elif op == 'put':
            if full.endswith('server.jar'): raise ValueError('not allowed')
            data = base64.b64decode(body.split('\n', 1)[1].split()[0] if '\n' in body else '')
            os.makedirs(os.path.dirname(full), exist_ok=True); open(full, 'wb').write(data)
            log(f'[host] file saved: {arg} ({len(data)} bytes)'); file_reply(req, op, arg, True, 'saved')
        elif op == 'rm':
            if os.path.isdir(full): raise ValueError('only files can be deleted here')
            os.remove(full); log(f'[host] file deleted: {arg}'); file_reply(req, op, arg, True, 'deleted')
    except Exception as e:
        file_reply(req, op, arg, False, str(e))

def handle(cmd, body='', cid=0):
    global stop_req, restart_local
    if cmd == '__restart': log('[host] restart requested'); restart_local = True; STATE['state'] = 'stopping'; send('save-all flush'); send('stop'); return
    m = re.match(r'(ls|cat|put|rm)(?:\s+(.*))?$', cmd)
    if m: file_cmd(m.group(1), (m.group(2) or '').strip(), body, cid); return
    if cmd == '__stop': log('[host] stop requested'); stop_req = True; send('stop'); STATE['state'] = 'stopping'; return
    m = re.match(r'install\s+(plugin|datapack|mod)\s+(\S+)$', cmd)
    if m: threading.Thread(target=install_addon, args=(m.group(1), m.group(2)), daemon=True).start(); return
    m = re.match(r'installurl\s+(plugin|datapack|mod)\s+(https://\S+)$', cmd)
    if m: threading.Thread(target=install_addon, args=(m.group(1), '', m.group(2)), daemon=True).start(); return
    log(f'> {cmd}'); send(cmd)

def send(cmd):
    try:
        if proc and proc.poll() is None: proc.stdin.write((cmd + '\n').encode()); proc.stdin.flush()
    except Exception as e: log(f'[host] send failed: {e}')

# ---------------- custom domain (Cloudflare SRV) ----------------
def cf(method, path, body=None):
    req = urllib.request.Request('https://api.cloudflare.com/client/v4' + path, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={'Authorization': f'Bearer {CF}', 'Content-Type': 'application/json', 'User-Agent': UA['User-Agent']})
    try:
        with urllib.request.urlopen(req, timeout=30) as r: return json.loads(r.read())
    except urllib.error.HTTPError as e:
        return json.loads(e.read() or b'{}')

def update_dns(host, port):
    if not DOMAIN: return
    if not CF: log('[dns] CF_TOKEN secret is empty, cannot update the domain'); return
    try:
        parts = DOMAIN.split('.'); zone = None
        for i in range(len(parts) - 1):
            apex = '.'.join(parts[i:]); r = cf('GET', '/zones?name=' + apex)
            if r.get('success') and r['result']: zone = r['result'][0]['id']; break
        if not zone: log(f'[dns] no Cloudflare zone found for {DOMAIN}. Add the domain to Cloudflare and give the token Zone:Read + DNS:Edit. {json.dumps(r.get("errors"))[:200]}'); return
        name = f'_minecraft._tcp.{DOMAIN}'
        body = {'type': 'SRV', 'name': name, 'ttl': 60, 'data': {'service': '_minecraft', 'proto': '_tcp', 'name': DOMAIN, 'priority': 0, 'weight': 5, 'port': int(port), 'target': host}}
        ex = cf('GET', f'/zones/{zone}/dns_records?type=SRV&name={name}')
        if ex.get('result'): res = cf('PUT', f'/zones/{zone}/dns_records/{ex["result"][0]["id"]}', body)
        else: res = cf('POST', f'/zones/{zone}/dns_records', body)
        if res.get('success'): STATE['domain'] = DOMAIN; log(f'[dns] {DOMAIN} now points to {host}:{port} (players join with just {DOMAIN}; DNS can take ~1 minute)')
        else: log(f'[dns] failed: {json.dumps(res.get("errors"))[:300]}')
    except Exception as e: log(f'[dns] error: {e}')

# ---------------- tunnel ----------------
# bore.pub is blocked on GitHub runners, so use ssh tunnels: serveo first, pinggy as fallback.
PROVIDERS = [
    ('serveo', ['ssh', '-tt', '-o', 'StrictHostKeyChecking=no', '-o', 'ServerAliveInterval=20', '-o', 'ServerAliveCountMax=3', '-R', '0:localhost:25565', 'serveo.net'], r'serveo\.net:(\d+)', 'serveo.net'),
    ('pinggy', ['ssh', '-o', 'StrictHostKeyChecking=no', '-o', 'ServerAliveInterval=20', '-o', 'ServerAliveCountMax=3', '-p', '443', '-R0:localhost:25565', 'tcp@a.pinggy.io'], r'tcp://([A-Za-z0-9.\-]+):(\d+)', None),
]

def tunnel():
    idx = 0
    while not stop_done.is_set():
        name, cmd, rx, host = PROVIDERS[idx % len(PROVIDERS)]
        p = subprocess.Popen(cmd, stdin=subprocess.DEVNULL, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        t0 = time.time(); got = [False]
        def watchdog():
            time.sleep(40)
            if not got[0] and p.poll() is None: log(f'[tunnel] {name}: no address after 40s'); p.kill()
        threading.Thread(target=watchdog, daemon=True).start()
        for line in p.stdout:
            l = re.sub(r'\x1b\[[0-9;]*[A-Za-z]', '', line).strip()
            if l: log(f'[{name}] {l[:160]}')
            m = re.search(rx, l)
            if m and not got[0]:
                got[0] = True
                STATE['addr'] = (f'{host}:{m.group(1)}' if host else f'{m.group(1)}:{m.group(2)}'); log(f'[tunnel] address {STATE["addr"]} via {name}')
                ah, _, ap = STATE['addr'].rpartition(':'); threading.Thread(target=update_dns, args=(ah, ap), daemon=True).start()
            if stop_done.is_set(): break
        p.kill(); STATE['addr'] = ''
        if stop_done.is_set(): break
        up = time.time() - t0
        log(f'[tunnel] {name} ended after {int(up)}s, reconnecting (the address will change)')
        if not got[0]: idx += 1
        time.sleep(5)

# ---------------- main ----------------
stop_done = threading.Event()

def props():
    path = os.path.join(SRV, 'server.properties'); cur = {}
    if os.path.exists(path):
        for l in open(path):
            if '=' in l and not l.startswith('#'): k, _, v = l.rstrip('\n').partition('='); cur[k] = v
    cur.update({'server-port': '25565', 'online-mode': E('ONLINE', 'false'), 'gamemode': E('GAMEMODE', 'survival'),
                'difficulty': E('DIFFICULTY', 'normal'), 'max-players': E('MAXPLAYERS', '20'), 'motd': f'{NAME} - hosted on GitHub Actions'})
    for l in re.split(r'[;\n]', PROPS):
        if '=' in l: k, _, v = l.strip().partition('='); cur[k.strip()] = v.strip()
    with open(path, 'w') as f: f.write('\n'.join(f'{k}={v}' for k, v in cur.items()) + '\n')

def restore_note():
    log(f'[host] data dir has {sum(len(f) for _, _, f in os.walk(SRV))} files')

def on_signal(sig, _):
    global stop_req
    log(f'[host] got signal {sig}, saving and stopping'); stop_req = True; send('save-all flush'); send('stop')
    t = time.time()
    while proc and proc.poll() is None and time.time() - t < 6: time.sleep(0.3)

def main():
    global proc, stop_req, restart_local, dirty
    os.makedirs(SRV, exist_ok=True)
    signal.signal(signal.SIGINT, on_signal); signal.signal(signal.SIGTERM, on_signal)
    init_channel(); push_status()
    ver, url = resolve(); STATE['version'] = ver
    log(f'[host] {SOFTWARE} {ver}')
    jar = os.path.join(SRV, 'server.jar')
    download(url, jar)
    java, jv = java_for(ver); log(f'[host] java {jv}: {java}')
    open(os.path.join(SRV, 'eula.txt'), 'w').write('eula=true\n')
    props()
    for o in [x.strip() for x in E('OP', '').split(',') if x.strip()]: pass
    install_all()
    restore_note()
    threading.Thread(target=tunnel, daemon=True).start()
    cmd = [java, f'-Xms{min(RAM, 2)}G', f'-Xmx{RAM}G', '-XX:+UseG1GC', '-Dfile.encoding=UTF-8', '-jar', 'server.jar', 'nogui']
    ops_pending = [x.strip() for x in E('OP', '').split(',') if x.strip()]
    deadline = time.time() + RUN_MIN * 60; last_push = 0; restart = False; crashes = 0
    while True:
        STATE['state'] = 'starting'; STATE['players'] = []
        proc = subprocess.Popen(cmd, cwd=SRV, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT)
        def reader(pr=proc):
            for raw in pr.stdout:
                l = raw.decode('utf-8', 'replace'); log(l)
                if 'Done (' in l and STATE['state'] == 'starting':
                    STATE['state'] = 'online'
                    for o in ops_pending: send(f'op {o}')
                m = re.search(r'\]: (\S+) joined the game', l)
                if m and m.group(1) not in STATE['players']: STATE['players'].append(m.group(1))
                m = re.search(r'\]: (\S+) left the game', l)
                if m and m.group(1) in STATE['players']: STATE['players'].remove(m.group(1))
        threading.Thread(target=reader, daemon=True).start()
        t_start = time.time()
        while proc.poll() is None:
            poll_commands()
            if time.time() > deadline and not stop_req:
                log('[host] time limit reached, saving and restarting on a new runner'); restart = True; stop_req = True; STATE['state'] = 'stopping'
                send('say Restarting in a moment (runner time limit). Back in ~2 minutes.'); send('save-all flush'); send('stop')
            if dirty and time.time() - last_push > 10 or time.time() - last_push > 60:
                dirty = False; last_push = time.time(); push_status()
            time.sleep(3)
        code = proc.returncode
        log(f'[host] server exited with code {code}')
        if restart_local:
            restart_local = False; log('[host] restarting the server process (same address)'); continue
        if not stop_req and code != 0 and crashes < 3 and time.time() < deadline:
            crashes += 1; log(f'[host] server crashed, auto-restart {crashes}/3'); time.sleep(3); continue
        break
    STATE['state'] = 'restarting' if restart else 'stopped'; STATE['players'] = []; STATE['addr'] = ''
    stop_done.set(); push_status()
    out('restart', 'true' if restart else 'false')
    sys.exit(0)

if __name__ == '__main__':
    main()
