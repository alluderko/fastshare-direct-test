import zipfile,json,pathlib,hashlib
from pathlib import Path
art='FastShareDirect-v10.cs3'
url='https://raw.githubusercontent.com/alluderko/fastshare-direct-test/main/v10/'
name='FastShare Direct V10'
desc='Test QR, lokálnych nastavení a vyhľadávania. Bez prihlásenia a prehrávania.'
def js(o):return json.dumps(o,indent=2,ensure_ascii=False)+'\n'
with zipfile.ZipFile(art,'w',compression=zipfile.ZIP_DEFLATED) as z:
    for fn,data in [('manifest.json',js(dict(name=name,version=10,pluginClassName='sk.fsd.v10.FastShare',requiresResources=False))),('classes.dex',Path('build/dex/classes.dex').read_bytes()),('LICENSE-QR.txt',Path('third-party/qr/QrCode.java').read_text().split('*/')[0]+'*/\n')]:
        z.writestr(zipfile.ZipInfo(fn),data,compress_type=zipfile.ZIP_DEFLATED)
Path('repo.json').write_text(js(dict(name=name,description=desc,manifestVersion=1,pluginLists=[url+'plugins.json'])))
Path('plugins.json').write_text(js([dict(name=name,internalName='FastShareDirectV10',version=10,description=desc,status=1,apiVersion=1,authors=['FastShare Direct'],tvTypes=['Movie','TvSeries'],url=url+art,fileSize=Path(art).stat().st_size)]))
print(art,Path(art).stat().st_size,hashlib.sha256(Path(art).read_bytes()).hexdigest())
