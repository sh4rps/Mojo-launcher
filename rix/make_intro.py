# Builds RixLauncher intro videos: "RIX / RIX LAUNCHER" shown for 3 s, then every letter falls one by one, with sound.
import sys, math, subprocess, wave, numpy as np
from PIL import Image, ImageDraw, ImageFont
FONT = '/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf'
FPS, DUR, HOLD = 30, 6.4, 3.0
SR = 48000

def letters(W, H, k):
    big = ImageFont.truetype(FONT, int(300 * k)); small = ImageFont.truetype(FONT, int(46 * k))
    items = []
    def layout(text, font, cy, spacing, stroke):
        widths = [font.getlength(c) for c in text]
        total = sum(widths) + spacing * (len(text) - 1)
        x = (W - total) / 2
        for c, w in zip(text, widths):
            if c != ' ':
                pad = stroke + 4
                bb = font.getbbox(c); gw, gh = int(w) + pad * 2, int(font.size * 1.5)
                im = Image.new('RGBA', (gw, gh), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
                d.text((pad, 0), c, font=font, fill=(255, 255, 255, 255), stroke_width=stroke, stroke_fill=(175, 175, 175, 255) if stroke else None)
                items.append(dict(im=im, x=x - pad, y=cy - gh / 2))
            x += w + spacing
    layout('RIX', big, H * 0.40, 8 * k, int(7 * k))
    layout('RIX LAUNCHER', small, H * 0.86, 2 * k, 0)
    return items

def audio(starts):
    n = int(SR * DUR); a = np.zeros(n)
    t = np.arange(int(SR * 1.2)) / SR
    sweep = np.sin(2 * np.pi * (180 * t + 900 * t * t)) * np.exp(-t * 3) * 0.35          # rising whoosh at start
    a[:len(sweep)] += sweep
    for f, g in [(660, .22), (990, .16), (1320, .1)]:                                       # soft bell
        tt = np.arange(int(SR * 1.5)) / SR; s0 = int(SR * 0.45)
        a[s0:s0 + len(tt)] += np.sin(2 * np.pi * f * tt) * np.exp(-tt * 3.2) * g
    rng = np.random.default_rng(1)
    for i, st in enumerate(starts):
        s0 = int(SR * st); tt = np.arange(int(SR * .22)) / SR
        pop = np.sin(2 * np.pi * (900 - i * 28) * tt) * np.exp(-tt * 30) * 0.30           # pop when it lets go
        a[s0:s0 + len(tt)] += pop
        land = s0 + int(SR * 0.62); tt = np.arange(int(SR * .3)) / SR                      # thud far below
        if land + len(tt) < n:
            a[land:land + len(tt)] += (np.sin(2 * np.pi * 95 * tt) * 0.25 + rng.normal(0, .05, len(tt))) * np.exp(-tt * 18)
    a = np.clip(a, -1, 1)
    st = (np.stack([a, a], 1) * 32767).astype('<i2')
    with wave.open('/tmp/intro/a.wav', 'wb') as w:
        w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(st.tobytes())

def render(W, H, out, k, crf):
    L = letters(W, H, k)
    starts = [HOLD + (0.22 * i if i < 3 else 0.66 + 0.11 * (i - 3)) for i in range(len(L))]
    audio(starts)
    p = subprocess.Popen(['ffmpeg', '-v', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-',
                          '-i', '/tmp/intro/a.wav', '-c:v', 'libx264', '-profile:v', 'baseline' if W < 1500 else 'high', '-level', '4.0', '-pix_fmt', 'yuv420p',
                          '-crf', str(crf), '-preset', 'veryfast', '-c:a', 'aac', '-b:a', '128k', '-shortest', '-movflags', '+faststart', out], stdin=subprocess.PIPE)
    for f in range(int(FPS * DUR)):
        t = f / FPS
        fr = Image.new('RGB', (W, H), (15, 15, 17))
        for i, (it, st) in enumerate(zip(L, starts)):
            im = it['im']; x, y = it['x'], it['y']; alpha = 1.0
            if t < 0.5:
                e = t / 0.5; s = 0.8 + 0.2 * (1 - (1 - e) ** 3); alpha = e
                im = im.resize((max(1, int(im.width * s)), max(1, int(im.height * s))), Image.LANCZOS)
                x += (it['im'].width - im.width) / 2; y += (it['im'].height - im.height) / 2
            elif t > st:
                d = t - st; y += 0.5 * 3000 * k * d * d; x += math.sin(i * 1.7) * 60 * k * d
                im = im.rotate(math.degrees(d * (2.2 if i % 2 else -2.2)), resample=Image.BICUBIC, expand=True)
                x -= (im.width - it['im'].width) / 2; y -= (im.height - it['im'].height) / 2
                if y > H + 200: continue
            if alpha < 1: im = im.copy(); im.putalpha(im.getchannel('A').point(lambda v: int(v * alpha)))
            fr.paste(im, (int(x), int(y)), im)
        p.stdin.write(fr.tobytes())
    p.stdin.close(); p.wait()

render(1920, 1080, sys.argv[1], 1.5, 24)
render(1280, 720, sys.argv[2], 1.0, 26)
