"""Draws the AnfimRoute mark from one set of numbers into Android vectors and legacy PNGs.
Needs rsvg-convert and Pillow. Geometry is traced from a 1254x1254 reference picture."""
import io, math, os, subprocess
from PIL import Image, ImageDraw, ImageFont

MAIN = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'V2rayNG', 'app', 'src', 'main')
RES = MAIN + '/res'

CX, CY = 627.5, 624.0           # ring centre
R, RING = 210.0, 87.0           # ring radius and thickness
GAP = 35.0                      # half-angle of the opening at the top, degrees
TOP, TOP_R = 364.5, 53.5        # upper node
BOT, BOT_R = 690.0, 32.5        # lower node
LINE = 40.0
MID = (627.5, 594.0)            # centre of the whole mark
HEIGHT = 566.0


class Frame:
    def __init__(self, size, height):
        self.s = height / HEIGHT
        self.c = size / 2

    def p(self, x, y):
        return self.c + (x - MID[0]) * self.s, self.c + (y - MID[1]) * self.s

    def n(self, v):
        return v * self.s


def f(v):
    return f'{v:.2f}'.rstrip('0').rstrip('.')


def arc(fr):
    a = math.radians(GAP)
    x1, y1 = fr.p(CX + R * math.sin(a), CY - R * math.cos(a))   # right end
    x2, y2 = fr.p(CX - R * math.sin(a), CY - R * math.cos(a))   # left end
    r = fr.n(R)
    return f'M{f(x1)},{f(y1)}A{f(r)},{f(r)} 0 1 1 {f(x2)},{f(y2)}'


def line(fr):
    x1, y1 = fr.p(CX, TOP)
    x2, y2 = fr.p(CX, BOT)
    return f'M{f(x1)},{f(y1)}L{f(x2)},{f(y2)}'


def circle(cx, cy, r):
    return f'M{f(cx - r)},{f(cy)}a{f(r)},{f(r)} 0 1 0 {f(2 * r)},0a{f(r)},{f(r)} 0 1 0 {f(-2 * r)},0z'


def nodes(fr, top=TOP_R, bot=BOT_R):
    return circle(*fr.p(CX, TOP), fr.n(top)), circle(*fr.p(CX, BOT), fr.n(bot))


HEADER = '<?xml version="1.0" encoding="utf-8"?>\n'


def vector(size_dp, viewport, body, aapt=False):
    ns = '\n    xmlns:aapt="http://schemas.android.com/aapt"' if aapt else ''
    return (f'{HEADER}<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}\n'
            f'    android:width="{size_dp}dp"\n    android:height="{size_dp}dp"\n'
            f'    android:viewportWidth="{viewport}"\n    android:viewportHeight="{viewport}">\n{body}</vector>\n')


def stroke(d, width, color='#FFFFFFFF'):
    return (f'    <path\n        android:pathData="{d}"\n        android:strokeColor="{color}"\n'
            f'        android:strokeWidth="{f(width)}"\n        android:strokeLineCap="round" />\n')


def fill(d, color='#FFFFFFFF'):
    return f'    <path\n        android:fillColor="{color}"\n        android:pathData="{d}" />\n'


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'w', encoding='utf-8').write(text)


# ---- launcher: 108dp canvas, mark 48dp tall inside the 66dp safe zone ----
fr = Frame(108, 48)
top, bot = nodes(fr)
y_top, y_bot = fr.p(0, CY - R)[1], fr.p(0, CY + R)[1]
STOPS = [(0, 'F4F5F8'), (0.5, 'A6A8AF'), (1, 'CDCFD6')]
gradient = (f'    <path\n        android:pathData="{arc(fr)}"\n        android:strokeWidth="{f(fr.n(RING - 18))}"\n'
            f'        android:strokeLineCap="round">\n        <aapt:attr name="android:strokeColor">\n'
            f'            <gradient\n                android:startX="54"\n                android:startY="{f(y_top)}"\n'
            f'                android:endX="54"\n                android:endY="{f(y_bot)}"\n                android:type="linear">\n'
            + ''.join(f'                <item android:offset="{o}" android:color="#FF{c}" />\n' for o, c in STOPS)
            + '            </gradient>\n        </aapt:attr>\n    </path>\n')
colour = (stroke(arc(fr), fr.n(RING + 26), '#22FFFFFF')      # soft glow
          + stroke(arc(fr), fr.n(RING), '#FFF6F7FB')         # bright glass rim
          + gradient                                         # frosted body
          + stroke(line(fr), fr.n(LINE))
          + fill(top) + fill(bot))
write(f'{RES}/drawable/ic_launcher_foreground.xml', vector(108, 108, colour, aapt=True))
mono = stroke(arc(fr), fr.n(RING)) + stroke(line(fr), fr.n(LINE)) + fill(top) + fill(bot)
write(f'{RES}/drawable/ic_launcher_monochrome.xml', vector(108, 108, mono))

# ---- status bar / tile: 24dp, thicker line so it survives at small size ----
st = Frame(24, 21.5)
st_top, st_bot = nodes(st, 64, 48)
symbol = stroke(arc(st), st.n(RING)) + stroke(line(st), 2.0) + fill(st_top) + fill(st_bot)
write(f'{RES}/drawable/ic_stat_name.xml', vector(24, 24, symbol))

# same mark with a mode badge in the lower right corner (the mark is cut out around it)
# square clockwise-down, circle the other way round: the circle becomes a hole
HOLE = 'M0,0V24H24V0z M11.4,17.8a6.4,6.4 0 1 1 12.8,0a6.4,6.4 0 1 1 -12.8,0z'


def badged(badge):
    inner = ''.join('    ' + l + '\n' for l in symbol.rstrip('\n').split('\n'))
    return f'    <group>\n        <clip-path android:pathData="{HOLE}" />\n{inner}    </group>\n{badge}'


globe = (stroke(circle(17.8, 17.8, 4.4), 1.3)
         + stroke('M17.8,13.4c-2.9,2.4 -2.9,6.4 0,8.8c2.9,-2.4 2.9,-6.4 0,-8.8', 1.1)
         + stroke('M13.5,17.8h8.6', 1.1))
arrow = stroke('M13.6,17.8h7.8M18.4,14.4l3.5,3.4l-3.5,3.4', 1.9)
write(f'{RES}/drawable/ic_stat_proxy.xml', vector(24, 24, badged(globe)))
write(f'{RES}/drawable/ic_stat_direct.xml', vector(24, 24, badged(arrow)))


# ---- raster copies (Android 7 launchers, TV banner, web) ----
def svg(size, height, bg=None, radius=0, glow=True):
    fr = Frame(size, height)
    top, bot = nodes(fr)
    y1, y2 = fr.p(0, CY - R)[1], fr.p(0, CY + R)[1]
    back = f'<rect x="{radius[1]}" y="{radius[1]}" width="{size - 2 * radius[1]}" height="{size - 2 * radius[1]}" rx="{radius[0]}" fill="{bg}"/>' if bg else ''

    def path(d, w, c):
        return f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{f(w)}" stroke-linecap="round"/>'
    halo = f'<g opacity=".13">{path(arc(fr), fr.n(RING + 26), "#fff")}</g>' if glow else ''
    stops = ''.join(f'<stop offset="{o}" stop-color="#{c}"/>' for o, c in STOPS)
    return (f'<svg xmlns="http://www.w3.org/2000/svg" width="{size}" height="{size}">'
            f'<defs><linearGradient id="g" gradientUnits="userSpaceOnUse" x1="0" y1="{f(y1)}" x2="0" y2="{f(y2)}">{stops}</linearGradient></defs>'
            f'{back}{halo}{path(arc(fr), fr.n(RING), "#F6F7FB")}{path(arc(fr), fr.n(RING - 18), "url(#g)")}'
            f'{path(line(fr), fr.n(LINE), "#fff")}<path d="{top}" fill="#fff"/><path d="{bot}" fill="#fff"/></svg>')


def render(text, size):
    png = subprocess.run(['rsvg-convert', '-w', str(size), '-h', str(size)], input=text.encode(),
                         capture_output=True, check=True).stdout
    return Image.open(io.BytesIO(png)).convert('RGBA')


BIG = 1024
square = svg(BIG, BIG * .56, '#000', (BIG * .2, BIG * .04))
round_ = svg(BIG, BIG * .56, '#000', (BIG * .46, BIG * .04))
for dpi, px in dict(mdpi=48, hdpi=72, xhdpi=96, xxhdpi=144, xxxhdpi=192).items():
    for name, art in (('ic_launcher', square), ('ic_launcher_round', round_)):
        target = f'{RES}/mipmap-{dpi}/{name}.png'
        if os.path.exists(target):
            render(art, BIG).resize((px, px), Image.LANCZOS).save(target, optimize=True)

render(svg(BIG, BIG * .56, '#000', (0, 0)), 512).save(f'{MAIN}/ic_launcher-web.png', optimize=True)


def banner(background):
    k = 4
    img = Image.new('RGBA', (320 * k, 180 * k), background)
    mark = render(svg(400, 330), 68 * k)
    font = ImageFont.truetype(f'{RES}/font/montserrat_thin.ttf', 31 * k)
    draw = ImageDraw.Draw(img)
    width = draw.textlength('AnfimRoute', font=font)
    left = (320 * k - (68 * k + 8 * k + width)) / 2
    img.alpha_composite(mark, (int(left), int(90 * k - 34 * k)))
    draw.text((left + 76 * k, 90 * k), 'AnfimRoute', font=font, fill='white', anchor='lm',
              stroke_width=int(.35 * k), stroke_fill='white')
    return img.resize((320, 180), Image.LANCZOS)


banner((0, 0, 0, 255)).save(f'{RES}/mipmap-xhdpi/ic_banner.png', optimize=True)
banner((0, 0, 0, 0)).save(f'{RES}/mipmap-xhdpi/ic_banner_foreground.png', optimize=True)

print('done')
