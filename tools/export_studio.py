"""Rebuild the portable card layout preview. No inference or printing in this browser demo."""
import base64
from pathlib import Path
project=Path(__file__).resolve().parents[1]
base=project/'app/src/main/assets'
def encode(file,kind):
    return 'data:'+kind+';base64,'+base64.b64encode((base/file).read_bytes()).decode('ascii')
def read(name):
    return (base/name).read_text(encoding='utf-8')
text=read('index.html')
style=read('style.css').replace('Nunito.ttf',encode('Nunito.ttf','font/ttf'))
text=text.replace('<link rel="stylesheet" href="style.css">','<style>'+style+'</style>')
for f in ('ink.js','words.js','app.js'):
    text=text.replace('<script src="'+f+'"></script>','<script>'+read(f)+'</script>')
for f,t in [('mug.jpg','image/jpeg'),('mug-mask.png','image/png')]:
    text=text.replace("'"+f+"'","'"+encode(f,t)+"'")
target=project/'build/Card-Studio.html'
target.parent.mkdir(parents=True,exist_ok=True)
target.write_text(text,encoding='utf-8')
print('Saved '+str(target))
