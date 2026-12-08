"""
Crea la fuente del juego, «Balance Pixel»: Pixelify Sans con las cifras de VT323.

En Pixelify Sans el 5 se confunde con la S; VT323 tiene un trazo parecido y cifras muy claras.
Las dos fuentes tienen licencia SIL Open Font License 1.1 (docs/licencias), que permite
modificarlas siempre que la fuente resultante se distribuya con la misma licencia.

Uso: python3 tools/fuente_cifras.py  (necesita fontTools)
"""
from pathlib import Path

from fontTools.pens.recordingPen import DecomposingRecordingPen
from fontTools.pens.transformPen import TransformPen
from fontTools.pens.ttGlyphPen import TTGlyphPen
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer

RAIZ = Path(__file__).resolve().parent.parent
ORIGEN = RAIZ / "tools" / "fuentes"
DESTINO = RAIZ / "app" / "src" / "main" / "res" / "font" / "balance_pixel.ttf"
CIFRAS = "0123456789"


def alto(font: TTFont, glifo: str) -> int:
    g = font["glyf"][glifo]
    g.recalcBounds(font["glyf"])
    return g.yMax - g.yMin


def main() -> None:
    base = instancer.instantiateVariableFont(TTFont(ORIGEN / "PixelifySans.ttf"), {"wght": 400})
    cifras = TTFont(ORIGEN / "VT323-Regular.ttf")
    cmap_base = base.getBestCmap()
    cmap_cifras = cifras.getBestCmap()

    # Misma altura de cifra que la fuente base.
    escala = alto(base, cmap_base[ord("0")]) / alto(cifras, cmap_cifras[ord("0")])
    glyf = base["glyf"]
    for c in CIFRAS:
        destino = cmap_base[ord(c)]
        origen = cmap_cifras[ord(c)]
        rec = DecomposingRecordingPen(cifras.getGlyphSet())
        cifras.getGlyphSet()[origen].draw(rec)
        pen = TTGlyphPen(None)
        rec.replay(TransformPen(pen, (escala, 0, 0, escala, 0, 0)))
        glyf[destino] = pen.glyph()  # sin instrucciones de hinting de la otra fuente
        avance, _ = cifras["hmtx"][origen]
        glyf[destino].recalcBounds(glyf)
        base["hmtx"][destino] = (round(avance * escala), glyf[destino].xMin)

    # Nombre propio para la versión modificada.
    for rec in base["name"].names:
        if rec.nameID in (1, 4, 16):
            rec.string = "Balance Pixel"
        elif rec.nameID == 6:
            rec.string = "BalancePixel-Regular"
        elif rec.nameID == 3:
            rec.string = "BalancePixel-Regular;BalanceTycoon"
    base["name"].setName("Pixelify Sans con las cifras de VT323, para Balance Tycoon. SIL Open Font License 1.1.", 10, 3, 1, 0x409)
    DESTINO.parent.mkdir(parents=True, exist_ok=True)
    base.save(DESTINO)
    print(f"Escala de las cifras: {escala:.3f} → {DESTINO.relative_to(RAIZ)} ({DESTINO.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    main()
