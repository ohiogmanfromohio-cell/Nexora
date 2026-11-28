"""Converts a CFF (OpenType 'OTTO') font to TrueType outlines, the only kind Minecraft loads."""
import sys
from fontTools.pens.cu2quPen import Cu2QuPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont, newTable

font = TTFont(sys.argv[1])
order = font.getGlyphOrder()
glyph_set = font.getGlyphSet()
glyf = newTable("glyf")
glyf.glyphOrder = order
glyf.glyphs = {}
for name in order:
    pen = TTGlyphPen(glyph_set)
    glyph_set[name].draw(Cu2QuPen(pen, max_err=font["head"].unitsPerEm / 1000, reverse_direction=True))
    glyf.glyphs[name] = pen.glyph()
font["loca"] = newTable("loca")
font["glyf"] = glyf
for table in ("CFF ", "VORG"):
    if table in font:
        del font[table]
for g in glyf.glyphs.values():
    g.recalcBounds(glyf)
hmtx = font["hmtx"]
for name, g in glyf.glyphs.items():
    hmtx[name] = (hmtx[name][0], getattr(g, "xMin", 0))
maxp = newTable("maxp")
maxp.tableVersion = 0x00010000
for field in ("maxZones", "maxTwilightPoints", "maxStorage", "maxFunctionDefs", "maxInstructionDefs",
              "maxStackElements", "maxSizeOfInstructions", "maxComponentElements"):
    setattr(maxp, field, 0)
maxp.maxZones = 1
maxp.maxComponentDepth = 0
maxp.numGlyphs = len(order)
font["maxp"] = maxp
post = font["post"]
post.formatType = 2.0
post.extraNames = []
post.mapping = {}
post.glyphOrder = order
font.sfntVersion = "\x00\x01\x00\x00"
font.save(sys.argv[2])
