"""Checks bundled fonts the way Minecraft will: every ttf provider must be real TrueType with the glyphs we use."""
import ctypes, ctypes.util, json, pathlib, sys
from fontTools.ttLib import TTFont

root = pathlib.Path(sys.argv[1])
ft = ctypes.CDLL(ctypes.util.find_library("freetype") or "libfreetype.so.6")
ft.FT_Get_Font_Format.restype = ctypes.c_char_p
library = ctypes.c_void_p()
ft.FT_Init_FreeType(ctypes.byref(library))
bad = 0
for definition in root.glob("assets/*/font/*.json"):
    for provider in json.loads(definition.read_text())["providers"]:
        if provider["type"] != "ttf":
            continue
        namespace, name = provider["file"].split(":")
        path = root / "assets" / namespace / "font" / name
        face = ctypes.c_void_p()
        error = ft.FT_New_Face(library, str(path).encode(), 0, ctypes.byref(face))
        fmt = None if error else ft.FT_Get_Font_Format(face)
        cmap = TTFont(path).getBestCmap() if not error else {}
        needed = "".join(chr(c) for c in range(32, 127)) + "ñáéíóú¿ЖжЯяЫы…›‹—"
        missing = [c for c in needed if ord(c) not in cmap]
        ok = fmt == b"TrueType" and not missing
        bad += not ok
        print(f"font {path.name}: format={fmt} missing={''.join(missing) or 'none'} {'OK' if ok else 'FAIL'}")
sys.exit(1 if bad else 0)
