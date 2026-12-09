import zlib, struct, math, sys

S = int(sys.argv[1]) if len(sys.argv) > 1 else 192
SS = int(sys.argv[2]) if len(sys.argv) > 2 else 3
OUT = sys.argv[3] if len(sys.argv) > 3 else '/tmp/icon2.png'

BG_TOP = (11, 21, 30); BG_BOT = (7, 13, 20)
H1 = (56, 232, 186); H2 = (47, 168, 255)
WHITE = (247, 253, 252)
SPARK = (255, 246, 196)

def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))

def heart_f(x, y):
    a = x * x + y * y - 1.0
    return a * a * a - x * x * y * y * y

def seg_dist(px, py, x1, y1, x2, y2):
    dx, dy = x2 - x1, y2 - y1
    t = ((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy + 1e-9)
    t = max(0.0, min(1.0, t))
    return math.hypot(px - (x1 + t * dx), py - (y1 + t * dy))

def spark(px, py, cx, cy, r):
    ax, ay = abs(px - cx), abs(py - cy)
    if ax > r or ay > r: return False
    return ax ** 0.5 + ay ** 0.5 <= r ** 0.5

def in_round(px, py):
    w = 0.235
    X, Y = px, py
    if 0 <= X <= 1 and 0 <= Y <= 1:
        if (X < w or X > 1 - w) and (Y < w or Y > 1 - w):
            cx = w if X < w else 1 - w
            cy = w if Y < w else 1 - w
            return (X - cx) ** 2 + (Y - cy) ** 2 <= w * w
        return True
    return False

HS = 0.205          # 心形缩放
HCX, HCY = 0.475, 0.470

def color_at(px, py):
    if not in_round(px, py):
        return (0, 0, 0, 0)
    bg = mix(BG_TOP, BG_BOT, py)
    x = (px - HCX) / HS
    y = -(py - HCY) / HS - 0.06
    f = heart_f(x, y)
    # 心形：边缘用梯度近似距离做抗锯齿
    a = x * x + y * y - 1.0
    gx = 3 * a * a * 2 * x - 2 * x * y * y * y
    gy = 3 * a * a * 2 * y - 3 * x * x * y * y
    g = math.hypot(gx, gy) + 1e-9
    d = f / g * HS
    if f < 0 or d < 0.004:
        cover = 1.0 if f < -0.004 else max(0.0, min(1.0, 0.5 - d / 0.008))
        # 心形颜色：从左下到右上渐变
        t = (px - (HCX - HS)) / (2.4 * HS)
        hc = mix(H1, H2, t)
        # 心内：心电图
        pts = [(0.250, 0.500), (0.378, 0.500), (0.432, 0.392), (0.512, 0.585), (0.570, 0.500), (0.700, 0.500)]
        on = False
        for i in range(len(pts) - 1):
            if seg_dist(px, py, pts[i][0], pts[i][1], pts[i + 1][0], pts[i + 1][1]) < 0.0135:
                on = True
                break
        col = WHITE if on else hc
        return tuple(int(round(c * cover + bg[i] * (1 - cover))) for i, c in enumerate(col)) + (255,)
    if spark(px, py, 0.760, 0.238, 0.105):
        return SPARK + (255,)
    if spark(px, py, 0.845, 0.330, 0.055):
        return SPARK + (255,)
    return tuple(int(round(c)) for c in bg) + (255,)

img = bytearray()
for yy in range(S):
    row = bytearray()
    for xx in range(S):
        r = g = b = a = 0
        for sy in range(SS):
            for sx in range(SS):
                cr, cg, cb, ca = color_at((xx + (sx + 0.5) / SS) / S, (yy + (sy + 0.5) / SS) / S)
                r += cr; g += cg; b += cb; a += ca
        n = SS * SS
        row += bytes((r // n, g // n, b // n, a // n))
    img += b'\x00' + bytes(row)

def chunk(tag, data):
    c = struct.pack('>I', len(data)) + tag + data
    return c + struct.pack('>I', zlib.crc32(tag + data) & 0xffffffff)

png = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', S, S, 8, 6, 0, 0, 0))
png += chunk(b'IDAT', zlib.compress(bytes(img), 9)) + chunk(b'IEND', b'')
open(OUT, 'wb').write(png)
print('ok', OUT, len(png))
