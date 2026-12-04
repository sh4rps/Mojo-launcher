#!/usr/bin/env python3
"""Point a domain at any Minecraft server via Cloudflare DNS (A/CNAME + SRV). stdlib only."""
import os, re, sys, json, urllib.request, urllib.error

E = os.environ.get
CF = E('CF_TOKEN', '').strip()
UA = 'robinsbot-domain/1.0'

def cf(method, path, body=None):
    req = urllib.request.Request('https://api.cloudflare.com/client/v4' + path, method=method,
                                 data=json.dumps(body).encode() if body is not None else None,
                                 headers={'Authorization': f'Bearer {CF}', 'Content-Type': 'application/json', 'User-Agent': UA})
    try:
        with urllib.request.urlopen(req, timeout=30) as r: return json.loads(r.read())
    except urllib.error.HTTPError as e:
        try: return json.loads(e.read() or b'{}')
        except Exception: return {'success': False, 'errors': [{'message': f'HTTP {e.code}'}]}

def err(r): return '; '.join(x.get('message', '?') for x in (r.get('errors') or [])) or 'unknown error'

def find_zone(domain):
    parts = domain.split('.')
    last = None
    for i in range(len(parts) - 1):
        apex = '.'.join(parts[i:]); r = cf('GET', '/zones?name=' + apex)
        if r.get('success') and r.get('result'): return r['result'][0]['id'], None
        last = r
    if last and not last.get('success'): return None, 'Cloudflare refused the token: ' + err(last)
    return None, f'no Cloudflare zone found for {domain}. Add the domain to Cloudflare first (and give the token Zone:Read + DNS:Edit).'

def records(zone, name, types):
    out = []
    for t in types:
        r = cf('GET', f'/zones/{zone}/dns_records?type={t}&name={name}')
        out += r.get('result') or []
    return out

def upsert(zone, rec):
    ex = records(zone, rec['name'], [rec['type']])
    if ex: r = cf('PUT', f'/zones/{zone}/dns_records/{ex[0]["id"]}', rec)
    else: r = cf('POST', f'/zones/{zone}/dns_records', rec)
    if not r.get('success'): raise RuntimeError(f'{rec["type"]} record: {err(r)}')

def run(action, domain, host, port):
    domain = domain.strip().lower().rstrip('.'); host = host.strip().lower(); port = int(port or 25565)
    if not re.fullmatch(r'([a-z0-9-]+\.)+[a-z]{2,}', domain): return False, f'"{domain}" is not a valid domain name'
    if not CF: return False, 'Cloudflare token is not saved yet (CF_TOKEN secret is empty)'
    zone, e = find_zone(domain)
    if e: return False, e
    srv = f'_minecraft._tcp.{domain}'
    if action == 'delete':
        n = 0
        for rec in records(zone, domain, ['A', 'AAAA', 'CNAME']) + records(zone, srv, ['SRV']):
            cf('DELETE', f'/zones/{zone}/dns_records/{rec["id"]}'); n += 1
        return True, f'Deleted {n} DNS record(s) for {domain}'
    if not host: return False, 'server IP / host is empty'
    try:
        is_ip = re.fullmatch(r'\d{1,3}(\.\d{1,3}){3}', host) is not None
        t = 'A' if is_ip else 'CNAME'
        for rec in records(zone, domain, [x for x in ['A', 'AAAA', 'CNAME'] if x != t]):
            cf('DELETE', f'/zones/{zone}/dns_records/{rec["id"]}')
        upsert(zone, {'type': t, 'name': domain, 'content': host, 'ttl': 60, 'proxied': False})
        if port != 25565:
            upsert(zone, {'type': 'SRV', 'name': srv, 'ttl': 60, 'data': {'service': '_minecraft', 'proto': '_tcp', 'name': domain, 'priority': 0, 'weight': 5, 'port': port, 'target': domain}})
            how = f'{domain} -> {host}:{port}'
        else:
            for rec in records(zone, srv, ['SRV']): cf('DELETE', f'/zones/{zone}/dns_records/{rec["id"]}')
            how = f'{domain} -> {host}'
        return True, f'Done: {how}. Players join with just {domain}. DNS may take a minute or two to spread.'
    except Exception as ex:
        return False, str(ex)

def comment(ok, msg):
    tok, repo, issue = E('GH_TOKEN'), E('REPO'), E('ISSUE')
    if not (tok and repo and issue): return
    body = ('OK: ' if ok else 'FAILED: ') + msg + f'\n<!--domainres:{E("RUN_ID", "")}-->'
    req = urllib.request.Request(f'https://api.github.com/repos/{repo}/issues/{issue}/comments', method='POST', data=json.dumps({'body': body}).encode(),
                                 headers={'Authorization': f'Bearer {tok}', 'Accept': 'application/vnd.github+json', 'User-Agent': UA})
    try: urllib.request.urlopen(req, timeout=30).read()
    except Exception as e: print('comment failed', e)

if __name__ == '__main__':
    ok, msg = run(E('ACTION', 'set'), E('DOMAIN', ''), E('TARGET', ''), E('PORT', '25565'))
    print(('OK: ' if ok else 'FAILED: ') + msg)
    comment(ok, msg)
    sys.exit(0 if ok else 1)
