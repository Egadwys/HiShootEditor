#!/usr/bin/env python3
"""hishoot.py - alat bantu membuat template HiShoot (.htz).

Perintah:
  init      <frame.png> <folder>     Buat folder template + template.json (sudut dideteksi otomatis)
  detect    <frame.png>              Cetak sudut layar hasil deteksi
  set       <folder> [opsi]          Ubah template.json (--lt x,y --rt x,y --rb x,y --lb x,y --name ... --author ...)
  validate  <folder|file.htz>        Periksa template
  preview   <folder> [--shot s.png]  Buat preview.png (komposit shadow + screenshot + frame + glare)
  build     <folder> [-o out.htz]    Kemas folder menjadi .htz
  unpack    <file.htz> <folder>      Bongkar .htz

Butuh: Python 3.8+, Pillow, numpy (opsional scipy tidak diperlukan).
Termux: pkg install python python-numpy libjpeg-turbo libpng && pip install pillow
"""
import argparse, json, sys, time, zipfile
from pathlib import Path

import numpy as np
from PIL import Image

CORNERS = ["left_top", "right_top", "right_bottom", "left_bottom"]
SHORT = ["lt", "rt", "rb", "lb"]
FILES = ["template.json", "frame.png", "glare.png", "shadow.png", "preview.png"]


# ---------------------------------------------------------------- deteksi
def _components(mask):
    """Label 4-connected pada mask boolean tanpa scipy. Mengembalikan list dict."""
    h, w = mask.shape
    lab = np.zeros((h, w), np.int32)
    comps = []
    flat = mask.ravel()
    labf = lab.ravel()
    for s in np.flatnonzero(flat):
        if labf[s]:
            continue
        cid = len(comps) + 1
        stack = [s]
        labf[s] = cid
        pts = []
        while stack:
            p = stack.pop()
            pts.append(p)
            x = p % w
            if x > 0 and flat[p - 1] and not labf[p - 1]:
                labf[p - 1] = cid; stack.append(p - 1)
            if x < w - 1 and flat[p + 1] and not labf[p + 1]:
                labf[p + 1] = cid; stack.append(p + 1)
            if p >= w and flat[p - w] and not labf[p - w]:
                labf[p - w] = cid; stack.append(p - w)
            if p < w * (h - 1) and flat[p + w] and not labf[p + w]:
                labf[p + w] = cid; stack.append(p + w)
        pts = np.array(pts)
        ys, xs = pts // w, pts % w
        comps.append(dict(area=len(pts), xs=xs, ys=ys,
                          border=bool(xs.min() == 0 or ys.min() == 0 or xs.max() == w - 1 or ys.max() == h - 1)))
    return comps


def detect_corners(frame_path, glare_path=None, mode="bbox", thr=16):
    """Cari lubang layar transparan yang tertutup bezel. Urutan: LT, RT, RB, LB."""
    a = np.array(Image.open(frame_path).convert("RGBA"))[:, :, 3]
    h, w = a.shape
    try:
        from scipy import ndimage as ndi  # lebih cepat bila ada
        lab, n = ndi.label(a <= thr)
        border = set(np.unique(np.concatenate([lab[0], lab[-1], lab[:, 0], lab[:, -1]])))
        comps = []
        for i in range(1, n + 1):
            if i in border:
                continue
            ys, xs = np.nonzero(lab == i)
            comps.append(dict(area=len(xs), xs=xs, ys=ys))
    except ImportError:
        comps = [c for c in _components(a <= thr) if not c["border"]]
    if comps:
        c = max(comps, key=lambda c: c["area"])
        if c["area"] > w * h * 0.02:
            xs, ys = c["xs"], c["ys"]
            if mode == "tilt":
                s, d = xs + ys, xs - ys
                pick = lambda i: (int(xs[i]), int(ys[i]))
                return [pick(s.argmin()), pick(d.argmax()), pick(s.argmax()), pick(d.argmin())], "lubang transparan (miring)"
            x0, y0, x1, y1 = int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1
            return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)], "lubang transparan (bbox)"
    if glare_path and Path(glare_path).exists():
        g = np.array(Image.open(glare_path).convert("RGBA"))[:, :, 3] > 8
        if g.any():
            ys, xs = np.nonzero(g)
            x0, y0, x1, y1 = int(xs.min()), int(ys.min()), int(xs.max()) + 1, int(ys.max()) + 1
            return [(x0, y0), (x1, y0), (x1, y1), (x0, y1)], "batas alpha glare.png"
    raise SystemExit("Lubang layar tidak ditemukan. Pastikan area layar di frame.png transparan dan tertutup bezel.")


# ---------------------------------------------------------------- JSON
def corners_to_json(corners):
    d = {}
    for n, (x, y) in zip(CORNERS, corners):
        d[n + "_x"], d[n + "_y"] = int(x), int(y)
    return d


def read_json(folder):
    return json.loads((Path(folder) / "template.json").read_text(encoding="utf-8"))


def write_json(folder, data):
    (Path(folder) / "template.json").write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def get_corners(d):
    return [(d[n + "_x"], d[n + "_y"]) for n in CORNERS]


def validate_data(d, folder=None):
    errs, warns = [], []
    for k in ["name", "template_width", "template_height"] + [n + s for n in CORNERS for s in ("_x", "_y")]:
        if k not in d:
            errs.append(f"field '{k}' tidak ada")
    if errs:
        return errs, warns
    w, h = d["template_width"], d["template_height"]
    c = get_corners(d)
    for (x, y), t in zip(c, SHORT):
        if not (0 <= x <= w and 0 <= y <= h):
            errs.append(f"{t.upper()} ({x},{y}) di luar kanvas {w}x{h}")
    (lx, ty), (rx, ty2), (rx2, by), (lx2, by2) = c
    if not (lx < rx and lx2 < rx2 and ty < by and ty2 < by2):
        errs.append("urutan sudut salah: harus left_top, right_top, right_bottom, left_bottom")
    if folder:
        fp = Path(folder) / "frame.png"
        if not fp.exists():
            errs.append("frame.png tidak ada")
        else:
            iw, ih = Image.open(fp).size
            if (iw, ih) != (w, h):
                errs.append(f"template_width/height ({w}x{h}) berbeda dengan frame.png ({iw}x{ih})")
        for f in ("glare.png", "shadow.png", "preview.png"):
            if not (Path(folder) / f).exists():
                warns.append(f"{f} tidak ada (akan dibuat saat build)")
            elif f != "preview.png" and Image.open(Path(folder) / f).size != (w, h):
                warns.append(f"{f} berukuran beda dengan frame.png")
    return errs, warns


# ---------------------------------------------------------------- render
def _coeffs(src, dst):
    """Koefisien PIL PERSPECTIVE: peta titik tujuan -> titik sumber."""
    A, B = [], []
    for (x, y), (u, v) in zip(dst, src):
        A += [[x, y, 1, 0, 0, 0, -u * x, -u * y], [0, 0, 0, x, y, 1, -v * x, -v * y]]
        B += [u, v]
    return np.linalg.solve(np.array(A, float), np.array(B, float)).tolist()


def warp_shot(shot, corners, size):
    sw, sh = shot.size
    src = [(0, 0), (sw, 0), (sw, sh), (0, sh)]
    return shot.convert("RGBA").transform(size, Image.PERSPECTIVE, _coeffs(src, corners), Image.BICUBIC)


def make_preview(folder, shot_path=None):
    folder = Path(folder)
    d = read_json(folder)
    size = (d["template_width"], d["template_height"])
    canvas = Image.new("RGBA", size, (0, 0, 0, 0))
    if (folder / "shadow.png").exists():
        canvas.alpha_composite(Image.open(folder / "shadow.png").convert("RGBA"))
    c = get_corners(d)
    if shot_path:
        shot = Image.open(shot_path)
    else:  # gradasi uji
        shot = Image.new("RGB", (1080, 2400))
        px = np.zeros((2400, 1080, 3), np.uint8)
        t = np.linspace(0, 1, 2400)[:, None]
        px[..., 0] = (255 * (1 - t)).astype(np.uint8)
        px[..., 1] = (60 + 120 * t).astype(np.uint8)
        px[..., 2] = (120 + 100 * t).astype(np.uint8)
        shot = Image.fromarray(px)
    canvas.alpha_composite(warp_shot(shot, c, size))
    canvas.alpha_composite(Image.open(folder / "frame.png").convert("RGBA"))
    if (folder / "glare.png").exists():
        canvas.alpha_composite(Image.open(folder / "glare.png").convert("RGBA"))
    return canvas


# ---------------------------------------------------------------- perintah
def cmd_detect(a):
    corners, src = detect_corners(a.frame, a.glare, a.mode)
    print(f"# dari {src}")
    print(json.dumps(corners_to_json(corners), indent=2))


def cmd_init(a):
    folder = Path(a.folder)
    folder.mkdir(parents=True, exist_ok=True)
    frame = Path(a.frame)
    img = Image.open(frame).convert("RGBA")
    img.save(folder / "frame.png")
    w, h = img.size
    for f in ("glare.png", "shadow.png"):
        if not (folder / f).exists():
            Image.new("RGBA", (w, h), (0, 0, 0, 0)).save(folder / f)
    corners, src = detect_corners(folder / "frame.png", None, a.mode)
    d = dict(name=a.name or folder.name, author=a.author or "", template_width=w, template_height=h,
             installed_at=int(time.time() * 1000), **corners_to_json(corners))
    write_json(folder, d)
    make_preview(folder).convert("RGB").save(folder / "preview.png")
    print(f"Folder siap: {folder}  (sudut dari {src})")
    print("Edit template.json lalu jalankan: hishoot.py build", folder)


def cmd_set(a):
    d = read_json(a.folder)
    for s, n in zip(SHORT, CORNERS):
        v = getattr(a, s)
        if v:
            x, y = (int(t) for t in v.split(","))
            d[n + "_x"], d[n + "_y"] = x, y
    if a.name: d["name"] = a.name
    if a.author is not None: d["author"] = a.author
    if a.shift:
        dx, dy = (int(t) for t in a.shift.split(","))
        for n in CORNERS:
            d[n + "_x"] += dx; d[n + "_y"] += dy
    write_json(a.folder, d)
    print(json.dumps(d, indent=2))


def _load(path):
    p = Path(path)
    if p.is_dir():
        return read_json(p), p
    with zipfile.ZipFile(p) as z:
        return json.loads(z.read("template.json")), None


def cmd_validate(a):
    d, folder = _load(a.target)
    errs, warns = validate_data(d, folder)
    for w in warns: print("PERINGATAN:", w)
    for e in errs: print("ERROR:", e)
    print("OK" if not errs else f"{len(errs)} error")
    sys.exit(1 if errs else 0)


def cmd_preview(a):
    img = make_preview(a.folder, a.shot)
    out = Path(a.folder) / "preview.png"
    img.convert("RGB").save(out)
    print("Dibuat:", out)


def cmd_build(a):
    folder = Path(a.folder)
    d = read_json(folder)
    errs, warns = validate_data(d, folder)
    for w in warns: print("PERINGATAN:", w)
    if errs:
        for e in errs: print("ERROR:", e)
        sys.exit(1)
    w, h = d["template_width"], d["template_height"]
    for f in ("glare.png", "shadow.png"):
        if not (folder / f).exists():
            Image.new("RGBA", (w, h), (0, 0, 0, 0)).save(folder / f)
    if not (folder / "preview.png").exists() or a.refresh_preview:
        make_preview(folder, a.shot).convert("RGB").save(folder / "preview.png")
    d["installed_at"] = int(time.time() * 1000)
    write_json(folder, d)
    out = Path(a.output or f"{d['name']}.htz")
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for f in FILES:
            z.write(folder / f, f)
    print(f"Dibuat: {out}  ({out.stat().st_size/1024:.0f} KB)")


def cmd_unpack(a):
    out = Path(a.folder)
    out.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(a.htz) as z:
        for n in z.namelist():
            if n.endswith("/") or ".." in n:
                continue
            (out / Path(n).name).write_bytes(z.read(n))
    print("Dibongkar ke", out)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    s = p.add_subparsers(dest="cmd", required=True)
    x = s.add_parser("detect"); x.add_argument("frame"); x.add_argument("--glare"); x.add_argument("--mode", choices=["bbox", "tilt"], default="bbox"); x.set_defaults(f=cmd_detect)
    x = s.add_parser("init"); x.add_argument("frame"); x.add_argument("folder"); x.add_argument("--name"); x.add_argument("--author"); x.add_argument("--mode", choices=["bbox", "tilt"], default="bbox"); x.set_defaults(f=cmd_init)
    x = s.add_parser("set"); x.add_argument("folder")
    for t in SHORT: x.add_argument("--" + t, metavar="X,Y")
    x.add_argument("--shift", metavar="DX,DY", help="geser keempat sudut sekaligus"); x.add_argument("--name"); x.add_argument("--author"); x.set_defaults(f=cmd_set)
    x = s.add_parser("validate"); x.add_argument("target"); x.set_defaults(f=cmd_validate)
    x = s.add_parser("preview"); x.add_argument("folder"); x.add_argument("--shot"); x.set_defaults(f=cmd_preview)
    x = s.add_parser("build"); x.add_argument("folder"); x.add_argument("-o", "--output"); x.add_argument("--shot"); x.add_argument("--refresh-preview", action="store_true"); x.set_defaults(f=cmd_build)
    x = s.add_parser("unpack"); x.add_argument("htz"); x.add_argument("folder"); x.set_defaults(f=cmd_unpack)
    a = p.parse_args()
    a.f(a)


if __name__ == "__main__":
    main()
