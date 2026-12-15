import sys, os
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
src, outdir, fam = sys.argv[1], sys.argv[2], sys.argv[3]
os.makedirs(outdir, exist_ok=True)
for w, name in ((400, "regular"), (500, "medium"), (600, "semibold")):
    f = TTFont(src)
    st = instancer.instantiateVariableFont(f, {"wght": w}, updateFontNames=False)
    st.save(os.path.join(outdir, f"{fam}-{name}.ttf"))
    print(fam, name, os.path.getsize(os.path.join(outdir, f"{fam}-{name}.ttf")))
