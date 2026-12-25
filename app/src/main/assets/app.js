'use strict'
const $=id=>document.getElementById(id), native=window.Terminal
const paths={
 print:'M6 9V3H18V9M6 17H3V9H21V17H18M6 14H18V21H6ZM17 11.5H18',
 sound:'M4 9H7L12 5V19L7 15H4ZM16 9Q19 12 16 15M19 6Q25 12 19 18',
 camera:'M3 7H7L9 4H15L17 7H21Q22 7 22 9V18Q22 20 20 20H4Q2 20 2 18V9Q2 7 3 7ZM16 13A4 4 0 1 1 8 13A4 4 0 1 1 16 13Z',
 pen:'M5 15L16 4Q18 2 20 4T20 8L9 19L3 21ZM14 6L18 10',
 photo:'M3 5Q3 3 5 3H19Q21 3 21 5V19Q21 21 19 21H5Q3 21 3 19ZM4 17L9 12L13 16L17 11L21 15M16 7H16.1',
 book:'M12 6Q8 3 3 5V19Q8 17 12 20Q16 17 21 19V5Q16 3 12 6V20',
 star:'M12 2L15 8L22 9L17 14L18 21L12 18L6 21L7 14L2 9L9 8Z',
 cut:'M8 4L8 10M4 8H10M16 14V20M14 16H20M3 20L20 3M16 4L20 8',
 x:'M6 6L18 18M6 18L18 6',left:'M15 5L8 12L15 19',arrow:'M3 5Q16 3 19 18M11 14L19 19L21 10',
 save:'M12 3V15M7 10L12 15L17 10M4 16V21H20V16',
 game:'M5 5H17Q19 5 19 7V19Q19 21 17 21H5Q3 21 3 19V7Q3 5 5 5ZM8 2H20Q22 2 22 4V16M7 11H15M7 15H12'
}
function icon(i){return '<svg aria-hidden="true" class="i" viewBox="0 0 24 24"><path d="'+paths[i]+'"/></svg>'}
function label(id,i,text){$(id).innerHTML=icon(i)+text}
document.querySelectorAll('[data-i]').forEach(b=>b.innerHTML=icon(b.dataset.i)+b.textContent)
let page='home',modal='',toastId,card,photo,mask,subject,output,held=false,style='dots',level=0,narrow=false,pending=false
let activeSource=false,objects=[],activeBox=-1,selection=null,selected=-1,from=null,localMask=null,appleMode=false
const only=(ids,id)=>ids.forEach(i=>$(i).hidden=i!==id)
function go(id){page=id;only(['home','printPage','library','fix','objects'],id);$('toast').hidden=true}
function dialog(id=''){modal=id;$('shade').hidden=!id;only(['busy','editor','choose'],id);if(id)$(id).scrollTop=0}
function toast(msg){$('toast').textContent=msg;$('toast').hidden=false;clearTimeout(toastId);toastId=setTimeout(()=>$('toast').hidden=true,3200)}
function load(src){return new Promise((ok,fail)=>{const im=new Image();im.onload=()=>ok(im);im.onerror=fail;im.src=src})}
function copy(c){let d=surface(c.width,c.height);ctx(d).drawImage(c,0,0);return d}
function put(id,c){$(id).textContent='';$(id).appendChild(c)}
const lessons={
  bottle:['DAILY','Put the cap on the ___.','把瓶盖拧上。'],
  mug:['KITCHEN','My ___ is full of coffee.','我的马克杯里装满了咖啡。'],
  thumbstick:['GAMING','The left ___ is drifting.','左摇杆在漂移。'],
  cup:['KITCHEN','This ___ is still warm.','这个杯子还是温的。'],
  joystick:['GAMING','Move the ___ to the left.','把摇杆向左推。'],
  cat:['PETS','The ___ is asleep.','猫睡着了。'],dog:['PETS','The ___ can swim.','这只狗会游泳。'],
  apple:['FRUIT','I picked an ___ today.','我今天摘了一个苹果。'],banana:['FRUIT','Peel the ___ first.','先剥开香蕉。'],
  orange:['FRUIT','This ___ is sweet.','这个橙子很甜。'],lemon:['FRUIT','Cut the ___ in half.','把柠檬切成两半。'],
  strawberry:['FRUIT','Try this ___.','尝尝这颗草莓。'],book:['STUDY','Open your ___.','打开你的书。'],
  keyboard:['DESK','I type on a ___.','我用键盘打字。'],mouse:['DESK','Click the ___ twice.','双击鼠标。'],
  phone:['DAILY','My ___ is ringing.','我的手机响了。'],pen:['STUDY','Can I borrow your ___?','我能借你的笔吗？'],
  umbrella:['DAILY','Take your ___ with you.','带上你的雨伞。'],chair:['HOME','Sit on the ___.','坐在椅子上。'],
  bicycle:['TRAVEL','I ride my ___ to school.','我骑自行车上学。'],clock:['HOME','Look at the ___.','看那座钟。'],
  camera:['DAILY','The ___ is in my bag.','相机在我的包里。'],teapot:['KITCHEN','Fill the ___ with water.','把茶壶装满水。'],
  'water bottle':['DAILY','Where is my ___?','我的水瓶在哪里？'],backpack:['SCHOOL','My ___ is heavy.','我的背包很重。'],
  'teddy bear':['TOYS','I hug my ___.','我抱着我的泰迪熊。'],pizza:['FOOD','We shared a ___.','我们分吃了一个披萨。'],
  laptop:['DESK','Close the ___.','合上笔记本电脑。'],bowl:['KITCHEN','The ___ is empty.','这个碗是空的。']
}
function lesson(en,zh){
  let row=lessons[en.toLowerCase()]
  return row?{cat:row[0],q:row[1],tr:row[2]}:{cat:'DAILY',q:'Can you find the ___?',tr:'你能找到'+zh+'吗？'}
}
let originalMask
async function material(pic,mat){
  const [im,m]=await Promise.all([load(pic),mat?load(mat):Promise.resolve(null)])
  const c=surface(im.width,im.height),g=ctx(c)
  if(m){
    g.drawImage(m,0,0,c.width,c.height)
    let data=g.getImageData(0,0,c.width,c.height),p=data.data
    for(let i=0;i<p.length;i+=4)p[i+3]=p[i]
    g.putImageData(data,0,0)
  }else g.fillRect(0,0,c.width,c.height)
  photo=im;mask=c;originalMask=copy(c)
}
async function sample(game){
  dropSource()
  dialog()
  if(game){photo=mask=originalMask=null}
  else await material('mug.jpg','mug-mask.png')
  let en=game?'thumbstick':'mug',zh=game?'手柄摇杆':'马克杯'
  card={en,zh,seq:game?1:2,arrow:game?[.20,.21]:null,game,options:[],...lesson(en,zh)}
  home()
}
function home(){
  dialog();go('home');held=false
  subject=card.game?gamepad():cropped(photo,mask)
  if(!subject){mask=copy(originalMask);subject=cropped(photo,mask)}
  put('picture',diecut(subject))
  $('idnum').textContent=card.cat+' / '+String(card.seq).padStart(3,'0')
  $('english').textContent=card.en||'选个单词';$('chinese').textContent=card.zh||'识别结果不确定'
  $('sound').hidden=!card.en
  $('english').style.fontSize=clamp(374/(card.en.length*.58+2.2),19,47)+'px'
  $('sentence').textContent=card.en?card.q.replace(/_+/g,'____'):'可编辑词条，或重新选择主体'
  $('focus').hidden=!activeSource
  $('alternatives').hidden=!(card.options.length>1&&!card.id)
  $('touchup').hidden=!!card.game
  label('keep','star',card.id?'已收藏':'收藏')
  $('keep').style.color=card.id?'#3156de':''
  if(window.innerWidth>=740)preview()
}
function preview(){
  output=thermal(card,subject,style,level,narrow)
  put('roll',output)
  if(window.innerWidth>=740)put('sideRoll',copy(output))
  $('sideWidth').textContent=$('paper').textContent=narrow?'40 mm':'58 mm'
  $('dark').textContent=['浅色','标准','深色'][level+1]
  $('modes').style.visibility=card.game?'hidden':'visible';$('dark').style.visibility=card.game?'hidden':'visible'
  document.querySelectorAll('[data-mode]').forEach(b=>b.className=b.dataset.mode===style?'selected':'')
  if(native){$('device').textContent='检查打印机…';native.status()}
  else $('device').textContent=output.width+' 点宽 · 电脑样张，实机可直接打印'
}
function exportPNG(){const a=document.createElement('a');a.href=output.toDataURL();a.download='Card-'+card.seq+'.png';a.click()}
function printPage(){if(!card.en||!card.zh){edit();return}go('printPage');$('roll').className='';preview()}
$('preview').onclick=printPage
$('roll').onclick=()=>$('roll').classList.toggle('big')
$('paper').onclick=()=>{narrow=!narrow;preview();toast(narrow?'40 mm 窄版仅供排版预览':'适用 57 或 58 mm 连续热敏纸')}
$('dark').onclick=()=>{level=level===1?-1:level+1;preview()}
document.querySelectorAll('[data-mode]').forEach(b=>b.onclick=()=>{style=b.dataset.mode;preview()})
$('download').onclick=exportPNG
if(!native){label('send','save','保存黑白样张');label('take','camera','查看原图');label('gallery','print','纸卡')}
$('send').onclick=()=>{
 if(!native){exportPNG();return}
 if(narrow){toast('当前为窄版预览。请用 57/58 mm 连续票据纸打印。');return}
 if(pending)return
 pending=true;$('send').disabled=true;native.print(output.toDataURL().split(',')[1])
}
function printFeedback(msg){pending=false;$('send').disabled=false;$('device').textContent=msg;toast(msg)}
function printerState(msg){if(page==='printPage'&&!pending)$('device').textContent=msg}
function source(){
 if(card.game){toast('这张示例采用手绘线稿');return}
 held=!held;put('picture',held?photo:diecut(subject))
}
$('picture').onclick=source
$('take').onclick=()=>native?native.photo(true):card.game?sample(false):source()
$('gallery').onclick=()=>native?native.photo(false):printPage()
$('samples').onclick=()=>dialog('choose')
if(native){
  $('analyzeDemo').hidden=$('info').hidden=false
  $('analyzeDemo').onclick=()=>native.recognizeExample()
  $('info').onclick=()=>native.diagnostics()
}
function deviceInfo(text){$('details').textContent=text;$('details').hidden=false}
$('example1').onclick=()=>sample(true);$('example2').onclick=()=>sample(false)
$('sound').onclick=()=>{
 if(native)native.speak(card.en)
 else if(window.speechSynthesis){let u=new SpeechSynthesisUtterance(card.en);u.lang='en-US';u.rate=.85;speechSynthesis.cancel();speechSynthesis.speak(u)}
 else toast('当前设备没有英语语音包')
}
function receive(pic,mat,ids,boxes=[],index=-1,unsure=false,cropOnly=false){
  material(pic,mat).then(()=>{
    activeSource=!!(native&&native.refocus);objects=boxes;activeBox=index;appleMode=false;localMask=null
    const opts=[]
    for(const i of ids)if(WORDS[i]&&!opts.some(p=>p[0]===WORDS[i][0]))opts.push(WORDS[i])
    let [en,zh]=(!unsure&&opts[0])||['','']
    card={seq:nextSeq(),en,zh,options:opts,arrow:null,...lesson(en,zh)}
    home()
    if(!en){edit();toast('识别不确定，请点选词条或手动填写')}
    else if(cropOnly)toast('只保留了框选区域，可重新选主体或修边')
    else if(!mat)toast('未能自动抠图，可点修边手动擦除背景')
  }).catch(()=>failure('照片解析失败，请重试'))
}
function failure(message){dialog();toast(message)}
function processing(msg){$('progress').textContent=msg;$('scope').textContent=msg.includes('Mac')?'仅通过 USB 发送到你的 Mac':'照片只在这台设备上处理';dialog('busy')}
function nextSeq(){return Math.max(3,Number(localStorage.getItem('seq')||3))}
function updateFields(row){
  $('eCat').value=row.cat;$('eQ').value=row.q;$('eTr').value=row.tr
}
let arrow
function edit(){
  arrow=card.arrow
  $('eWord').value=card.en;$('eZH').value=card.zh;updateFields(card)
  $('choices').textContent=''
  for(const [en,zh] of card.options.slice(0,4)){
    const b=document.createElement('button');b.type='button';b.textContent=en+' · '+zh
    b.onclick=()=>{$('eWord').value=en;$('eZH').value=zh;updateFields(lesson(en,zh))}
    $('choices').appendChild(b)
  }
  dialog('editor')
}
$('eWord').onchange=()=>{
 let en=$('eWord').value.trim().toLowerCase()
 let found=WORDS.find(v=>v[0].toLowerCase()===en)
 if(found)$('eZH').value=found[1]
 else if(en==='thumbstick')$('eZH').value='手柄摇杆'
 if(en!==card.en.toLowerCase())$('regen').click()
}
$('eZH').onchange=()=>{if($('eQ').value==='Can you find the ___?')$('regen').click()}
$('regen').onclick=()=>updateFields(lesson($('eWord').value.trim(),$('eZH').value.trim()))
$('editor').onsubmit=e=>{
  e.preventDefault()
  const [en,zh,cat,q,tr]=['eWord','eZH','eCat','eQ','eTr'].map(k=>$(k).value.trim())
  if(!en||!zh||!cat||!q||!tr){toast('请填好单词、释义和例句');return}
  if(!q.includes('_')){toast('请在例句中用 ___ 代替答案');return}
  card={...card,en,zh,cat:cat.toUpperCase(),q,tr,arrow,id:null};home()
}
for(let i of ['english','chinese','sentence','edit','alternatives'])$(i).onclick=edit
$('shade').onclick=e=>{if(e.target===$('shade')&&modal!=='busy')dialog()}
document.querySelectorAll('.close').forEach(b=>b.onclick=()=>dialog())
// Keep only confirmed stickers. The original photo is never saved to the word book.
let dbPromise
function database(){
  if(!dbPromise)dbPromise=new Promise((ok,bad)=>{
    const r=indexedDB.open('stickers',1)
    r.onupgradeneeded=()=>r.result.createObjectStore('cards',{keyPath:'id'})
    r.onsuccess=()=>ok(r.result);r.onerror=()=>bad(r.error)
  })
  return dbPromise
}
async function db(action,key){
  const d=await database()
  return new Promise((ok,bad)=>{
    const t=d.transaction('cards','readwrite'),r=t.objectStore('cards')[action](key)
    t.oncomplete=()=>ok(r.result);t.onerror=t.onabort=()=>bad(t.error)
  })
}
$('keep').onclick=async()=>{
 if(card.id)return book()
 if(!card.en||!card.zh){edit();return}
 try{
   const item={...card,id:Date.now(),pic:card.game?'':subject.toDataURL()}
   await db('put',item);card.id=item.id;localStorage.setItem('seq',Math.max(nextSeq(),card.seq+1))
   label('keep','star','已收藏');$('keep').style.color='#3156de';$('alternatives').hidden=true;toast('已存入这台设备的单词本')
 }catch(e){toast('单词本无法写入，请检查可用空间')}
}
async function book(){
 try{
   const rows=(await db('getAll',null)).reverse()
   go('library');$('total').textContent=rows.length+' 张'
   $('cards').innerHTML=rows.length?'':'<p>点词卡上的「收藏」，下次就能从这里重印。</p>'
   for(const row of rows){
      const item=document.createElement('article'),b=document.createElement('button'),del=document.createElement('button')
      const i=document.createElement('img'),text=document.createElement('span'),en=document.createElement('b')
      i.src=row.game?gamepad().toDataURL():row.pic
      en.textContent=row.en;text.appendChild(en);text.appendChild(document.createTextNode(row.zh));b.append(i,text)
      del.innerHTML=icon('x');del.setAttribute('aria-label','删除')
      b.onclick=async()=>{dropSource();if(!row.game)await material(row.pic,null);card=row;home()}
      del.onclick=async()=>{if(confirm('从单词本删除「'+row.en+'」？')){await db('delete',row.id);if(card.id===row.id){card.id=null;label('keep','star','收藏')}book()}}
      item.append(b,del);$('cards').appendChild(item)
   }
 }catch(e){toast('当前环境无法打开单词本')}
}
$('book').onclick=book
let pointing=false,draft,eraser=true,last,stack=[],pointerValue
const work=$('work'),brush=ctx(work)
function draw(){
  brush.clearRect(0,0,work.width,work.height)
  if(pointing){
    brush.fillStyle='#fff';brush.fillRect(0,0,work.width,work.height)
    brush.drawImage(subject,0,0)
    if(pointerValue){
      brush.save()
      brush.scale(work.width/340,work.width/340)
      pointer(brush,pointerValue[0]*340,pointerValue[1]*340*work.height/work.width,340,340*work.height/work.width);brush.restore()
    }
  }else{
    brush.drawImage(photo,0,0)
    brush.globalCompositeOperation='destination-in';brush.drawImage(draft,0,0)
    brush.globalCompositeOperation='destination-over';brush.globalAlpha=.19;brush.drawImage(photo,0,0)
    brush.globalAlpha=1;brush.globalCompositeOperation='source-over'
  }
}
function fixing(point){
  pointing=point;stack=[];last=null;pointerValue=arrow
  if(!point)draft=copy(mask)
  const s=point?subject:draft
  work.width=s.width;work.height=s.height
  $('fixTitle').textContent=point?'标出位置':'修整贴纸'
  $('instructions').textContent=point?'点一下要考的部位，箭头就会指向它。':'浅色区域不会打印。用手指涂抹来调整轮廓。'
  $('fixTools').hidden=point;$('clearArrow').hidden=!point
  dialog();go('fix');draw()
}
$('touchup').onclick=()=>fixing(false);$('point').onclick=()=>fixing(true)
$('fixOK').onclick=()=>{
  if(pointing){arrow=pointerValue;go('home');dialog('editor')}
  else if(!cropped(photo,draft))toast('需要保留一部分主体')
  else{mask=draft;card.arrow=null;card.id=null;home()}
}
$('clearArrow').onclick=()=>{pointerValue=null;draw()}
$('remove').onclick=$('restore').onclick=e=>{
  eraser=e.currentTarget===$('remove')
  $('remove').classList.toggle('blue',eraser);$('restore').classList.toggle('blue',!eraser)
}
$('undo').onclick=()=>{if(stack.length){draft=stack.pop();draw()}}
$('reset').onclick=()=>{stack=[];draft=copy(originalMask);draw()}
function stroke(e){
  const r=work.getBoundingClientRect(),x=clamp((e.clientX-r.left)/r.width,0,1),y=clamp((e.clientY-r.top)/r.height,0,1)
  if(pointing){pointerValue=[x,y];draw();return}
  const d=ctx(draft),xx=x*work.width,yy=y*work.height
  d.globalCompositeOperation=eraser?'destination-out':'source-over'
  d.strokeStyle='white';d.lineWidth=Number($('brush').value)*work.width/r.width;d.lineCap='round'
  d.beginPath();d.moveTo(last?last[0]:xx+.1,last?last[1]:yy);d.lineTo(xx,yy);d.stroke()
  last=[xx,yy];draw()
}
work.onpointerdown=e=>{
  work.setPointerCapture(e.pointerId);last=null
  if(!pointing){stack.push(copy(draft));if(stack.length>4)stack.shift()}
  stroke(e)
}
work.onpointermove=e=>{if(work.hasPointerCapture(e.pointerId))stroke(e)}
work.onpointerup=work.onpointercancel=()=>last=null
function back(){
 if(modal){if(modal!=='busy')dialog();return}
 if(page==='fix'&&pointing){go('home');dialog('editor');return}
 if(page!=='home'){go('home');return}
 if(native)native.leave()
}
document.querySelectorAll('.back').forEach(b=>b.onclick=back)
document.onkeydown=e=>{if(e.key==='Escape')back()}
async function start(){
 if(document.fonts){await document.fonts.load('900 26px Nunito').catch(()=>{})}
 await sample(false)
}
start().catch(e=>toast('样卡加载失败，请重开应用'))

function dropSource(){
  if(activeSource&&native)native.forget()
  activeSource=false;objects=[];localMask=null;appleMode=false;activeBox=-1
}
const targets=$('targets')
function markBox(){
  let s=targets.width/320,g=ctx(targets)
  g.drawImage(photo,0,0)
  if(selection){
    const [id,x,y,r,b]=selection
    g.save();g.fillStyle='#101d387d'
    g.beginPath();g.rect(0,0,targets.width,targets.height);g.rect(x,y,r-x,b-y);g.fill('evenodd')
    g.strokeStyle='#ffce34';g.lineWidth=s*2.7;g.strokeRect(x,y,r-x,b-y)
    g.restore()
  }
  $('again').disabled=!!selection&&(selection[3]-selection[1]<10||selection[4]-selection[2]<10)
  $('again').textContent=!selection?'自动选主体并重抠':'重新抠图'+(selection&&selection[0]>=0?' · '+WORDS[selection[0]][1]:'')
  Array.from($('list').children).forEach((b,i)=>b.classList.toggle('blue',selected===i))
}
function pickBox(i){
  selected=i;selection=objects[i]||null;markBox()
}
function updateQuality(){
  $('quality').hidden=!(native&&native.detailMode)
  if(!$('quality').hidden)$('quality').textContent=native.detailMode()?'精细模式 · 切换':'快速模式 · 切换'
}
$('quality').onclick=()=>{
  native.setDetail(!native.detailMode());updateQuality()
  toast('重新抠图和接下来的照片将使用'+(native.detailMode()?'精细':'快速')+'模式')
}
$('focus').onclick=()=>{
  updateQuality()
  $('list').textContent=''
  objects.forEach(([id],i)=>{
    const b=document.createElement('button');b.className='small'
    b.textContent=(i+1)+' '+WORDS[id][1];b.onclick=()=>pickBox(i);$('list').appendChild(b)
  })
  targets.width=photo.width;targets.height=photo.height
  $('apple').textContent=appleMode?'恢复本机抠图':'用 Mac 抠图'
  go('objects');pickBox(activeBox<0&&objects.length?0:activeBox)
}
$('turn').onclick=()=>pickBox(-1)
function pointAt(e){
  const rect=targets.getBoundingClientRect()
  return [Math.round(clamp((e.clientX-rect.left)/rect.width,0,1)*targets.width),Math.round(clamp((e.clientY-rect.top)/rect.height,0,1)*targets.height)]
}
targets.onpointerdown=e=>{targets.setPointerCapture(e.pointerId);from=pointAt(e)}
targets.onpointermove=e=>{
  if(!from||!targets.hasPointerCapture(e.pointerId))return
  const [x,y]=pointAt(e),[a,b]=from
  if(Math.max(Math.abs(x-a),Math.abs(y-b))<targets.width*.027)return
  selected=-1;selection=[-1,Math.min(x,a),Math.min(y,b),Math.max(a,x),Math.max(b,y)];markBox()
}
targets.onpointerup=e=>{
  if(!from)return
  const [x,y]=pointAt(e),[a,b]=from;from=null
  if(Math.max(Math.abs(x-a),Math.abs(y-b))<targets.width*.027){
    let best=Infinity,index=-1
    objects.forEach(([id,l,t,r,d],i)=>{
      if(l<=x&&x<=r&&t<=y&&y<=d&&(r-l)*(d-t)<best){index=i;best=(r-l)*(d-t)}
    })
    if(index>=0)pickBox(index);else toast('这里没有检测框，请拖动手指框选')
  }
}
targets.onpointercancel=()=>{from=null}
$('again').onclick=()=>{
  if(!native)return
  if(selection)native.refocus(selected,...selection.slice(1))
  else native.refocus(-2,0,0,0,0)
}
$('apple').onclick=()=>{
  if(appleMode){
    mask=copy(localMask);originalMask=copy(mask);appleMode=false;card.id=null;card.arrow=null;home()
  }else if(native&&confirm('请先用 USB 连接这台 Mac，打开 AppleVision.command。将本张照片发送到已连接的 Mac，由 Apple Vision 提取整张图的前景。继续吗？'))native.apple()
}
async function applyApple(data){
  try{
    const im=await load(data),c=surface(photo.width,photo.height),g=ctx(c)
    g.drawImage(im,0,0)
    const arr=g.getImageData(0,0,c.width,c.height)
    for(let i=0;i<arr.data.length;i+=4)arr.data[i+3]=arr.data[i]
    g.putImageData(arr,0,0)
    if(!cropped(photo,c))throw Error()
    localMask=copy(mask);mask=c;originalMask=copy(mask);appleMode=true
    card.id=null;card.arrow=null;home();toast('已使用 Apple Vision 抠图')
  }catch(err){failure('未检测到主体，已保留本机结果')}
}
