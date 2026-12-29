import collections
import sys
import zipfile

p = sys.argv[1] if len(sys.argv) > 1 else r'deploy\SkillHub-2.2.0-release.apk'
z = zipfile.ZipFile(p)


def group(name):
    if name.startswith('classes') and name.endswith('.dex'):
        return 'dex'
    if name.startswith('res/'):
        return 'res/'
    if name.startswith('lib/'):
        return 'lib/'
    if name.startswith('assets/'):
        return 'assets/'
    if name.startswith('META-INF/'):
        return 'META-INF/'
    if name == 'resources.arsc':
        return 'resources.arsc'
    if name == 'AndroidManifest.xml':
        return 'AndroidManifest.xml'
    return 'other'


raw = collections.Counter()
packed = collections.Counter()
for i in z.infolist():
    g = group(i.filename)
    raw[g] += i.file_size
    packed[g] += i.compress_size

total_raw = sum(raw.values())
total_packed = sum(packed.values())
print(f'{"group":22s} {"raw":>12s} {"%raw":>6s} {"packed":>12s} {"%packed":>8s}')
for g in sorted(raw, key=lambda k: -packed[k]):
    print(f'{g:22s} {raw[g]:>12,} {raw[g]/total_raw*100:5.1f}% '
          f'{packed[g]:>12,} {packed[g]/total_packed*100:7.1f}%')
print(f'{"TOTAL":22s} {total_raw:>12,} {"":6s} {total_packed:>12,}')
