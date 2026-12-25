'use strict';
// Print and on-screen preview use the very same 1-bit canvas. No grey is sent to the printer.
function surface(w,h){
  const c=document.createElement('canvas');c.width=w;c.height=h;return c
}
const ctx=c=>c.getContext('2d',{willReadFrequently:true})
const clamp=(x,a,b)=>Math.min(b,Math.max(a,x))
function place(src,w,h){
  let r=Math.min(w/src.width,h/src.height)
  return [Math.round(src.width*r),Math.round(src.height*r)]
}
function cropped(photo,mask){
  const w=photo.width,h=photo.height,c=surface(w,h),g=ctx(c)
  g.drawImage(photo,0,0)
  g.globalCompositeOperation='destination-in';g.drawImage(mask,0,0)
  const p=g.getImageData(0,0,w,h).data
  let l=w,r=0,t=h,b=0
  for(let y=0,i=3;y<h;y++)for(let x=0;x<w;x++,i+=4)if(p[i]>64){
     l=Math.min(l,x);r=Math.max(r,x);t=Math.min(t,y);b=Math.max(b,y)
  }
  if(l>=r||t>=b)return null
  const cut=surface(r-l+5,b-t+5)
  ctx(cut).drawImage(c,2-l,2-t)
  return cut
}
function diecut(src){
  let [w,h]=place(src,554,474),c=surface(w+50,h+50),g=ctx(c)
  for(let i=0;i<36;i++) g.drawImage(src,25+18*Math.sin(i*.174533),25+18*Math.cos(i*.174533),w,h)
  g.globalCompositeOperation='source-in';g.fillStyle='#fff';g.fillRect(0,0,c.width,c.height)
  g.globalCompositeOperation='source-over';g.drawImage(src,25,25,w,h)
  return c
}
function raster(src,w,h,style,level){
  const c=surface(w,h),g=ctx(c); g.imageSmoothingQuality='high';g.drawImage(src,0,0,w,h)
  const im=g.getImageData(0,0,w,h),p=im.data,n=w*h
  let a=new Float32Array(n),b=new Float32Array(n),hist=new Int32Array(256),tot=0
  for(let i=0;i<n;i++){
    let l=Math.round(.299*p[4*i]+.587*p[4*i+1]+.114*p[4*i+2])
    a[i]=l
    if(p[i*4+3]>140){hist[l]++;tot++}
  }
  function percentile(q){let s=0;for(let i=0;i<256;i++)if((s+=hist[i])>=tot*q)return i;return 255}
  const low=percentile(.04),high=Math.max(low+48,percentile(.965))
  // Edge-preserving smoothing before extracting internal linework.
  for(let j=0;j<2;j++){
    for(let y=0,i=0;y<h;y++)for(let x=0;x<w;x++,i++){
      let sum=0,k=0
      for(let v=-2;v<=2;v++)for(let u=-2;u<=2;u++){
        let t=i+v*w+u
        if(x+u>=0&&x+u<w&&y+v>=0&&y+v<h&&p[4*t+3]>127&&Math.abs(a[t]-a[i])<32){sum+=a[t];k++}
      }
      b[i]=k?sum/k:a[i]
    }
    const temp=a;a=b;b=temp
  }
  const inside=i=>i>=0&&i<n&&p[4*i+3]>125
  let ink=new Uint8Array(n),error=new Float32Array(n+2*w)
  for(let y=0,i=0;y<h;y++)for(let x=0;x<w;x++,i++){
    if(!inside(i))continue
    let boundary=x<3||x>=w-3||y<3||y>=h-3
    if(!boundary)for(const d of [3,-3,3*w,-3*w,2*w+2,2*w-2,-2*w+2,-2*w-2])if(!inside(i+d)){boundary=true;break}
    let tone=clamp((a[i]-low)/(high-low)*.8+.2*a[i]/255-.105*level,0,1)
    if(style==='photo'){
      const target=clamp(.08+.91*tone,0,1)+error[i]
      let v=target<.48?0:1,e=(target-v)/16
      error[i+1]+=e*7;error[i+w-1]+=e*3;error[i+w]+=e*5;error[i+w+1]+=e
      ink[i]=!v||boundary&&tone>.68
    }else{
      let edge=false
      if(!boundary){
        const ahead=Math.max(a[i+2],a[i-2],a[i+2*w],a[i-2*w])
        edge=ahead-a[i]>(style==='line'?20:29)
      }
      // A rotated halftone grid keeps large regions airy on thermal stock.
      const u=((x+y)%6)-3,v=((x-y+w*12)%6)-3,d=u*u+v*v
      const dots=tone<.08?true:tone<.27?d<=6:tone<.48?d<=3:tone<.69?d<=.5:false
      ink[i]=boundary||edge||(style==='line'?tone<.035:dots)
    }
  }
  for(let i=0;i<n;i++){p[i*4]=p[i*4+1]=p[i*4+2]=ink[i]?0:255;p[i*4+3]=255}
  g.putImageData(im,0,0);return c
}
function pointer(g,x,y,sw,sh){
  const dx=x>sw/2?1:-1,dy=y>sh*.64?1:-1
  const sx=clamp(x+dx*78,7,sw-7),sy=clamp(y+dy*32,5,sh-5)
  g.save();g.lineCap='round';g.lineJoin='round'
  for(const white of [true,false]){
    g.strokeStyle=white?'white':'black';g.lineWidth=white?11:5
    g.beginPath();g.moveTo(sx,sy);g.quadraticCurveTo(x+dx*22,sy-dy*6,x,y)
    g.moveTo(x+dx*19,y+dy*4);g.lineTo(x,y);g.lineTo(x-dx*2,y+dy*18);g.stroke()
  }
  g.restore()
}
// Vector example for teaching the name of one small part.
function gamepad(){
  const c=surface(600,326),g=ctx(c);g.scale(2,2)
  const shell=new Path2D('M11 124 Q14 78 34 32 Q40 12 61 12 L88 12 Q96 12 105 21 L195 21 Q204 12 212 12 L239 12 Q260 12 266 32 Q286 78 289 124 Q292 151 273 154 Q257 159 236 127 L217 102 L200 102 Q184 117 165 101 L115 101 Q96 117 80 101 L63 101 L43 132 Q22 161 13 142 Q9 136 11 124Z')
  g.fillStyle='white';g.fill(shell)
  g.save();g.clip(shell)
  for(let y=70;y<158;y+=3)for(let x=8+(y%2)*2;x<294;x+=4){
    if(x<55-(y-100)*.42||x>245+(y-100)*.42){g.fillStyle='black';g.fillRect(x,y,1.45,1.45)}
  }
  g.restore()
  g.strokeStyle='black';g.lineWidth=6;g.lineJoin='round';g.stroke(shell)
  const line=(s,k=3)=>{g.lineWidth=k;g.stroke(new Path2D(s))}
  const ball=(x,y,r,color,k=3)=>{g.beginPath();g.arc(x,y,r,0,7);g.fillStyle=color;g.fill();g.lineWidth=k;g.stroke()}
  line('M23 74 Q31 83 47 78 L71 101 M277 74 Q269 83 253 78 L229 101')
  for(let [x,y,r] of [[62,53,24],[197,86,21]]){
    ball(x,y,r,'white',4);ball(x,y,r-6,'white',2.5);ball(x,y,r-11,'black')
  }
  for(let [x,y] of [[228,36],[212,52],[228,68],[244,52]])ball(x,y,7,x===244?'black':'white',2.5)
  line('M80 84 H112 M96 68 V100',11)
  g.fillStyle='black';g.fillRect(101,48,12,5);g.fillRect(187,48,12,5)
  line('M136 75 H164',3)
  line('M134 39 H166 Q172 39 172 45 V55 Q172 60 166 60 H134 Q128 60 128 55 V45 Q128 39 134 39Z',3)
  for(let x=132;x<=168;x+=4)for(let y=43;y<58;y+=4)g.fillRect(x,y,1.4,1.4)
  line('M42 18 Q45 8 56 8 L87 8 Q95 8 98 15 M258 18 Q255 8 244 8 L213 8 Q205 8 202 15',5)
  return c
}
function thermal(card,subject,style,level,narrow){
  const out=surface(384,1300),g=ctx(out)
  g.fillStyle='white';g.fillRect(0,0,384,out.height);g.fillStyle='black'
  g.textAlign='center';g.textBaseline='middle'
  const type=(sz,mono=false)=>g.font=(mono?'bold '+sz+'px monospace':'900 '+sz+'px Nunito, sans-serif')
  function rows(str,sz,min,width,maxRows,isCn){
    if(!str)return 0
    const words=isCn?Array.from(str):str.split(/\s+/)
    let lines
    for(;;sz--){
      type(sz);lines=['']
      for(let word of words){
        let k=lines.length-1,added=lines[k]+(lines[k]&&!isCn?' ':'')+word
        if(lines[k]&&g.measureText(added).width>width)lines.push(word);else lines[k]=added
      }
      if(sz<=min||lines.length<=maxRows&&lines.every(l=>g.measureText(l).width<=width))break
    }
    const lineHeight=Math.ceil(sz*1.22)
    for(let line of lines){
      const pos=line.indexOf('_')
      if(pos>=0&&g.measureText(line).width<=width){
        const stem=line.slice(0,pos),gap=line.match(/_+/)[0],tail=line.slice(pos+gap.length)
        let x=192-g.measureText(line).width/2
        g.textAlign='left';g.fillText(stem,x,y+lineHeight*.52);x+=g.measureText(stem).width
        const len=g.measureText(gap).width
        g.fillRect(Math.round(x+1),y+Math.round(lineHeight*.87),Math.round(len-2),2)
        g.fillText(tail,x+len,y+lineHeight*.52);g.textAlign='center'
      }else g.fillText(line,192,y+lineHeight*.52,width)
      y+=lineHeight
    }
    return lines.length
  }
  g.fillRect(14,14,108,34);g.fillStyle='white';type(22);g.fillText('\u5355\u8bcd +1',67,33)
  g.fillStyle='black';type(19,true);g.textAlign='right';g.fillText(card.cat.toUpperCase()+' / '+('00'+card.seq).slice(-3),372,34,230)
  g.textAlign='center';g.fillRect(14,59,356,3)
  const [iw,ih]=place(subject,316,card.game?166:212)
  const left=Math.round((384-iw)/2),top=card.game?84:82
  g.drawImage(card.game?subject:raster(subject,iw,ih,style,level),left,top,iw,ih)
  if(card.arrow){g.save();g.translate(0,65);pointer(g,left+iw*card.arrow[0],top-65+ih*card.arrow[1],384,ih+29);g.restore()}
  let y=top+ih+8
  rows(card.q.replace(/_+/g,'_____'),26,19,352,2,false)
  y+=23
  for(let j=10;j<130;j+=14){g.fillRect(j,y,8,2);g.fillRect(384-j-8,y,8,2)}
  type(18);g.fillText('\u6cbf\u7ebf\u5f80\u540e\u6298',192,y+2)
  y+=20
  rows(card.en,56,27,354,1,false)
  rows(card.zh,28,20,350,1,true)
  y+=10;g.fillRect(14,y,356,2);y+=15
  rows(card.tr,23,18,354,2,true)
  y+=19
  const W=narrow?288:384,H=Math.round(y*W/384),c=surface(W,H),d=ctx(c)
  d.drawImage(out,0,0,384,y,0,0,W,H)
  const im=d.getImageData(0,0,W,H),p=im.data
  for(let i=0;i<p.length;i+=4)p[i]=p[i+1]=p[i+2]=p[i]<155?0:255
  d.putImageData(im,0,0)
  return c
}

