import re, sys, io, json

src, out = sys.argv[1], sys.argv[2]
s = io.open(src, encoding='utf-8').read()
BS = chr(92)
# collect every "name": "<svg children>" entry from the ICONS objects
icons = {}
for m in re.finditer(r'"([a-z0-9-]+)":\s*"(<(?:path|circle|rect|line|polyline|polygon|ellipse)(?:[^"\\]|\\.)*)"', s):
    icons[m.group(1)] = m.group(2).replace(BS + '"', '"')


def f(x): return float(x)
def num(v): return '%g' % v


def el_to_d(tag, a):
    if tag == 'path': return a['d']
    if tag == 'circle':
        cx, cy, r = f(a['cx']), f(a['cy']), f(a['r'])
        return f"M{num(cx - r)} {num(cy)}a{num(r)} {num(r)} 0 1 0 {num(2 * r)} 0a{num(r)} {num(r)} 0 1 0 {num(-2 * r)} 0"
    if tag == 'ellipse':
        cx, cy, rx, ry = f(a['cx']), f(a['cy']), f(a['rx']), f(a['ry'])
        return f"M{num(cx - rx)} {num(cy)}a{num(rx)} {num(ry)} 0 1 0 {num(2 * rx)} 0a{num(rx)} {num(ry)} 0 1 0 {num(-2 * rx)} 0"
    if tag == 'line':
        return f"M{a['x1']} {a['y1']}L{a['x2']} {a['y2']}"
    if tag in ('polyline', 'polygon'):
        pts = a['points'].replace(',', ' ').split()
        d = 'M' + ' '.join(pts[:2]) + ''.join(f"L{pts[i]} {pts[i + 1]}" for i in range(2, len(pts), 2))
        return d + ('Z' if tag == 'polygon' else '')
    if tag == 'rect':
        x, y, w, h = f(a.get('x', 0)), f(a.get('y', 0)), f(a['width']), f(a['height'])
        rx = f(a.get('rx', a.get('ry', 0)))
        if rx == 0: return f"M{num(x)} {num(y)}h{num(w)}v{num(h)}h{num(-w)}Z"
        return (f"M{num(x + rx)} {num(y)}h{num(w - 2 * rx)}a{num(rx)} {num(rx)} 0 0 1 {num(rx)} {num(rx)}v{num(h - 2 * rx)}"
                f"a{num(rx)} {num(rx)} 0 0 1 {num(-rx)} {num(rx)}h{num(-(w - 2 * rx))}a{num(rx)} {num(rx)} 0 0 1 {num(-rx)} {num(-rx)}"
                f"v{num(-(h - 2 * rx))}a{num(rx)} {num(rx)} 0 0 1 {num(rx)} {num(-rx)}Z")
    raise ValueError(tag)


def camel(n): return ''.join(p.capitalize() for p in n.split('-'))


lines = ["// Generated from the lucide icons in goyo design/web-canvas.html (ICONS) by gen_icons.py. Do not edit by hand.",
         "package com.danjolabs.goyo.ui.icons", "",
         "import androidx.compose.ui.graphics.Color", "import androidx.compose.ui.graphics.SolidColor",
         "import androidx.compose.ui.graphics.StrokeCap", "import androidx.compose.ui.graphics.StrokeJoin",
         "import androidx.compose.ui.graphics.vector.ImageVector", "import androidx.compose.ui.graphics.vector.addPathNodes",
         "import androidx.compose.ui.unit.dp", "",
         "/** Lucide icons (24 × 24, stroke 2, round caps), the set the design canvas draws. Tint them with Icon's tint. */",
         "object Lucide {"]
for name in sorted(icons):
    ds = []
    for m in re.finditer(r'<(path|circle|rect|line|polyline|polygon|ellipse)\s([^>]*?)/?>', icons[name]):
        attrs = dict(re.findall(r'([a-zA-Z0-9-]+)="([^"]*)"', m.group(2)))
        ds.append(el_to_d(m.group(1), attrs))
    args = ', '.join(json.dumps(d) for d in ds)
    lines.append(f"    val {camel(name)}: ImageVector by lazy {{ icon(\"{name}\", {args}) }}")
lines += ["}", "",
          "private fun icon(name: String, vararg paths: String): ImageVector =",
          "    ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)",
          "        .apply {",
          "            paths.forEach {",
          "                addPath(",
          "                    pathData = addPathNodes(it), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 2f,",
          "                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,",
          "                )",
          "            }",
          "        }.build()", ""]
io.open(out, 'w', encoding='utf-8', newline='\n').write('\n'.join(lines))
print(len(icons), 'icons:', ' '.join(sorted(icons)))
