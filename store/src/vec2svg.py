# Converts the app's adaptive-icon vector drawables into one SVG so the store icon matches the launcher icon exactly.
import re, sys, xml.etree.ElementTree as ET
A = '{http://schemas.android.com/apk/res/android}'
def col(c):
    c = c.lstrip('#')
    if len(c) == 8: a, rgb = int(c[:2], 16) / 255, c[2:]
    else: a, rgb = 1.0, c
    return '#' + rgb, round(a, 3)
gid = 0
def conv(path, defs):
    global gid
    out = []
    for p in ET.parse(path).getroot():
        if p.tag != 'path': continue
        attrs = [f'd="{p.get(A+"pathData")}"']
        fill = p.get(A + 'fillColor')
        for aa in p:
            if aa.get('name') == 'android:fillColor':
                g = aa[0]; gid += 1; i = f'g{gid}'
                stops = ''.join(f'<stop offset="{it.get(A+"offset")}" stop-color="{col(it.get(A+"color"))[0]}" stop-opacity="{col(it.get(A+"color"))[1]}"/>' for it in g)
                if g.get(A + 'type') == 'radial':
                    defs.append(f'<radialGradient id="{i}" gradientUnits="userSpaceOnUse" cx="{g.get(A+"centerX")}" cy="{g.get(A+"centerY")}" r="{g.get(A+"gradientRadius")}">{stops}</radialGradient>')
                else:
                    defs.append(f'<linearGradient id="{i}" gradientUnits="userSpaceOnUse" x1="{g.get(A+"startX")}" y1="{g.get(A+"startY")}" x2="{g.get(A+"endX")}" y2="{g.get(A+"endY")}">{stops}</linearGradient>')
                fill = f'url(#{i})'
        if fill is None: attrs.append('fill="none"')
        elif fill.startswith('url'): attrs.append(f'fill="{fill}"')
        else: c, a = col(fill); attrs.append(f'fill="{c}" fill-opacity="{a}"')
        s = p.get(A + 'strokeColor')
        if s:
            c, a = col(s)
            attrs.append(f'stroke="{c}" stroke-opacity="{a}" stroke-width="{p.get(A+"strokeWidth","1")}" stroke-linejoin="{p.get(A+"strokeLineJoin","miter")}"')
        out.append('<path ' + ' '.join(attrs) + '/>')
    return out
res = sys.argv[1]; vb = sys.argv[3]
defs = []
body = ([] if len(sys.argv) > 4 else conv(res + '/ic_launcher_background.xml', defs)) + conv(res + '/ic_launcher_foreground.xml', defs)
open(sys.argv[2], 'w').write(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{vb}"><defs>{"".join(defs)}</defs>{"".join(body)}</svg>')
