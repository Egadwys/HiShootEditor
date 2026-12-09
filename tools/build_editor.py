#!/usr/bin/env python3
"""Gabungkan web/body.html menjadi app/src/main/assets/index.html (halaman mandiri untuk WebView)."""
from pathlib import Path

root = Path(__file__).resolve().parent.parent
src = (root / "web" / "body.html").read_text(encoding="utf-8")
cut = src.index("</style>") + len("</style>")
head, body = src[:cut], src[cut:]
html = ('<!doctype html>\n<html lang="id"><head><meta charset="utf-8">'
        '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">\n'
        + head + "\n</head><body>" + body + "</body></html>\n")
out = root / "app" / "src" / "main" / "assets" / "index.html"
out.parent.mkdir(parents=True, exist_ok=True)
out.write_text(html, encoding="utf-8")
print("ditulis", out, len(html) // 1024, "KB")
