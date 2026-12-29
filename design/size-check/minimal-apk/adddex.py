import os
import zipfile

work = os.path.dirname(os.path.abspath(__file__))
base = os.path.join(work, 'out', 'base.apk')
dex = os.path.join(work, 'out', 'dex', 'classes.dex')

with zipfile.ZipFile(base, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')

print('added classes.dex', os.path.getsize(dex), 'bytes')
