import zipfile,json,pathlib,hashlib
from pathlib import Path
from release import version, code, name
art=f'FastShareDirect-v{version}.cs3'
if Path('build/release.txt').read_text() != f'{name}/{code}':
    raise ValueError('Run build.sh to rebuild the provider before packaging')
url='https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v11/'
desc=f"V{version} · Číslo verzie je opäť viditeľné v názve doplnku aj na kartách zdrojov."
def js(o):return json.dumps(o,indent=2,ensure_ascii=False)+'\n'
with zipfile.ZipFile(art,'w',compression=zipfile.ZIP_DEFLATED) as z:
    for fn,data in [('manifest.json',js(dict(name=name,version=code,pluginClassName='sk.fsd.v11.FastShare',requiresResources=False))),('classes.dex',Path('build/dex/classes.dex').read_bytes()),('LICENSE-QR.txt',Path('third-party/qr/QrCode.java').read_text().split('*/')[0]+'*/\n')]:
        z.writestr(zipfile.ZipInfo(fn),data,compress_type=zipfile.ZIP_DEFLATED)
    for fn in ["LICENSE","NOTICE"]:
        z.writestr(zipfile.ZipInfo(fn+"-codec.txt"),Path("third-party/codec/"+fn+".txt").read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
Path('repo.json').write_text(js(dict(name="NuvioCine",description=desc,manifestVersion=1,pluginLists=[url+'plugins.json'])))
Path('plugins.json').write_text(js([dict(name=name,internalName='FastShareDirectV11',version=code,description=desc,status=1,apiVersion=1,authors=['NuvioCine'],tvTypes=['Movie','TvSeries'],url=url+art,fileSize=Path(art).stat().st_size)]))
print(art,Path(art).stat().st_size,hashlib.sha256(Path(art).read_bytes()).hexdigest())
