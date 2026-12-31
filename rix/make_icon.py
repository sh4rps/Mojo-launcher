# RixLauncher icon: chunky block letters, white face + black outline + grey 3D side, like a hand-cut sticker.
# Original artwork (not copied from any other launcher).
import os, sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
FONT = None
for p in ['/usr/share/fonts/truetype/google-fonts/Poppins-Black.ttf','/usr/share/fonts/truetype/google-fonts/Poppins-ExtraBold.ttf','/usr/share/fonts/truetype/google-fonts/Poppins-Bold.ttf','/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf','/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf']:
    if os.path.exists(p): FONT = p; break
if FONT is None:
    import glob
    cands = glob.glob('/usr/share/fonts/**/*.ttf', recursive=True)
    FONT = cands[0] if cands else None

def block(text, size, canvas, tilt=-6, depth=0.07, stroke=0.03):
    S = canvas * 2
    f = ImageFont.truetype(FONT, int(S * size))
    layer = Image.new('RGBA', (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    bb = d.textbbox((0, 0), text, font=f)
    w, h = bb[2] - bb[0], bb[3] - bb[1]
    x, y = (S - w) // 2 - bb[0], (S - h) // 2 - bb[1] - int(S * 0.02)
    st = int(S * stroke); dp = int(S * depth)
    # 3D side: stack of grey copies going down-right, each with black outline
    for i in range(dp, 0, -2):
        d.text((x + i, y + i), text, font=f, fill=(255, 138, 0, 255), stroke_width=st, stroke_fill=(15, 15, 15, 255))
    d.text((x, y), text, font=f, fill=(255, 255, 255, 255), stroke_width=st, stroke_fill=(15, 15, 15, 255))
    # inner line on the face for the hand-cut look
    inner = Image.new('L', (S, S), 0); di = ImageDraw.Draw(inner)
    di.text((x, y), text, font=f, fill=255)
    core = inner.filter(ImageFilter.MinFilter(int(S * 0.03) | 1))
    edge = Image.new('RGBA', (S, S), (15, 15, 15, 255))
    ring = Image.composite(Image.new('L', (S, S), 255), Image.new('L', (S, S), 0), inner)
    ring = Image.eval(Image.composite(ring, Image.new('L', (S, S), 0), inner), lambda v: v)
    from PIL import ImageChops
    line = ImageChops.subtract(inner.filter(MaxF(int(S*0.02)|1)) if False else inner, core)
    line = line.point(lambda v: 90 if v > 0 else 0)
    layer.paste(Image.new('RGBA', (S, S), (60, 60, 60, 255)), (0, 0), line)
    layer = layer.rotate(tilt, resample=Image.BICUBIC, expand=False)
    return layer.resize((canvas, canvas), Image.LANCZOS)

def save(img, path):
    os.makedirs(os.path.dirname(path) or '.', exist_ok=True); img.save(path, optimize=True)

def bg(c, color=(28, 16, 8, 255)):
    return Image.new('RGBA', (c, c), color)

out = sys.argv[1] if len(sys.argv) > 1 else 'res'
root = sys.argv[2] if len(sys.argv) > 2 else os.path.dirname(out.rstrip('/')) or '.'
dens = {'mdpi': 1, 'hdpi': 1.5, 'xhdpi': 2, 'xxhdpi': 3, 'xxxhdpi': 4}
# adaptive foreground (108dp canvas, safe zone is the middle 66dp) -> drawable-nodpi, 432px
fg = block('R', 0.50, 432)
save(fg, f'{out}/drawable-nodpi/ic_aerix_adaptive_foreground.png')
# in-launcher mark (orange themed) for RixLauncher logos
mark = fg.copy()
save(mark, f'{root}/rix_mark.png')
save(mark, f'{out}/drawable-nodpi/rix_mark.png')
mono = Image.new('RGBA', fg.size, (0, 0, 0, 0)); a = fg.split()[3]
mono.paste(Image.new('RGBA', fg.size, (255, 255, 255, 255)), (0, 0), a)
save(mono, f'{out}/drawable-nodpi/ic_aerix_adaptive_monochrome.png')
for n, m in dens.items():
    px = int(48 * m)
    base = bg(432); base.alpha_composite(block('R', 0.62, 432))
    ic = base.resize((px, px), Image.LANCZOS)
    save(ic, f'{out}/mipmap-{n}/ic_launcher.png')
    save(ic, f'{out}/mipmap-{n}/ic_launcher_rix.png')
    mask = Image.new('L', (px, px), 0); ImageDraw.Draw(mask).ellipse((0, 0, px - 1, px - 1), fill=255)
    rd = Image.new('RGBA', (px, px), (0, 0, 0, 0)); rd.paste(ic, (0, 0), mask)
    save(rd, f'{out}/mipmap-{n}/ic_launcher_round.png')
    save(fg.resize((px * 2, px * 2), Image.LANCZOS) if False else block('R', 0.50, int(108 * m)), f'{out}/mipmap-{n}/ic_launcher_foreground.png')
# big logo (README / preview): RIX LAUNCHER
logo = bg(800); logo.alpha_composite(block('RIX', 0.42, 800, tilt=-4))
d = ImageDraw.Draw(logo)
f = ImageFont.truetype(FONT, 64); t = 'RIX LAUNCHER'; w = d.textlength(t, font=f)
d.text(((800 - w) / 2, 690), t, font=f, fill=(255, 255, 255, 255))
save(logo, f'{root}/logo-preview.png')
save(logo, f'{out}/logo-preview.png')
print('ok')
