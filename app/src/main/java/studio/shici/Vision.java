package studio.shici;

import ai.onnxruntime.*;
import java.nio.*;
import java.util.*;

/** Same CPU pipeline on the terminal and in the desktop smoke test. */
final class Vision {
    final int[] rgb;
    final int w,h;
    Vision(int[] pixels,int width,int height) {
        rgb=pixels; w=width; h=height;
    }
    private int at(int x,int y) {
        return Math.min(h-1,Math.max(0,y))*w+Math.max(0,Math.min(w-1,x));
    }
    private static float clamp(float v){return Math.max(0,Math.min(1,v));}
    int sample(float x,float y) {
        float xx=Math.max(0,x), yy=Math.max(0,y);int i=(int)xx,j=(int)yy;
        float dx=xx-i,dy=yy-j;
        int p=rgb[at(i,j)],q=rgb[at(i+1,j)],r=rgb[at(i,j+1)],s=rgb[at(i+1,j+1)],val=0;
        for(int shift=0;shift<=16;shift+=8){
            float a=(p>>shift&255)*(1-dx)+(q>>shift&255)*dx;
            float b=(r>>shift&255)*(1-dx)+(s>>shift&255)*dx;
            val|=Math.round(a*(1-dy)+b*dy)<<shift;
        }
        return val;
    }

    private float[] infer(String path,int size,float cx,float cy,float sx,float sy, byte[] mask) throws OrtException {
        OrtEnvironment env=OrtEnvironment.getEnvironment();
        int n=size*size;
        FloatBuffer buf=ByteBuffer.allocateDirect(n*12).order(ByteOrder.nativeOrder()).asFloatBuffer();
        float scale=255;
        if(mask==null) {
            int mx=1;
            for(int p:rgb) mx=Math.max(mx,Math.max(p&255,Math.max(p>>8&255,p>>16&255)));
            scale=mx;
        }
        for(int y=0,k=0;y<size;y++)for(int x=0;x<size;x++,k++) {
            float px=cx+((x+.5f)/size-.5f)*sx,py=cy+((y+.5f)/size-.5f)*sy;
            int xx=(int)px, yy=(int)py;
            int i=at(xx,yy), p=sample(px-.5f,py-.5f);
            float f=mask==null ? 1 : xx<0||yy<0||xx>=w||yy>=h?0:.16f+.84f*(mask[i]&255)/255f;
            float bg=(1-f)*.87f;
            if(size==1024){
                buf.put(k,(p>>16&255)/scale-.5f);
                buf.put(k+n,(p>>8&255)/scale-.5f);
                buf.put(k+2*n,(p&255)/scale-.5f);
            }else{
                buf.put(k,(((p>>16&255)/scale*f+bg)-.485f)/.229f);
                buf.put(k+n,(((p>>8&255)/scale*f+bg)-.456f)/.224f);
                buf.put(k+2*n,(((p&255)/scale*f+bg)-.406f)/.225f);
            }
        }
        try(OrtSession.SessionOptions opt=new OrtSession.SessionOptions()) {
            opt.setIntraOpNumThreads(2);
            opt.setInterOpNumThreads(1);
            opt.setCPUArenaAllocator(false);
            opt.setMemoryPatternOptimization(false);
            try(OrtSession session=env.createSession(path,opt);
                OnnxTensor tensor=OnnxTensor.createTensor(env,buf,new long[]{1,3,size,size});
                OrtSession.Result result=session.run(Collections.singletonMap(session.getInputNames().iterator().next(),tensor),
                    Collections.singleton(session.getOutputNames().iterator().next()))) {
                FloatBuffer b=((OnnxTensor)result.get(0)).getFloatBuffer();
                float[] values=new float[b.remaining()]; b.get(values); return values;
            }
        }
    }

    byte[] extract(String path) throws OrtException {
        int s=path.endsWith("isnet.onnx")?1024:320;
        float[] p=infer(path,s,w*.5f,h*.5f,w,h,null);
        float lo=1,hi=0;
        for(float v:p){lo=Math.min(lo,v);hi=Math.max(hi,v);}
        if(hi-lo<.12f || hi<.25f)return null;
        for(int i=0;i<p.length;i++)p[i]=clamp((p[i]-lo)/(hi-lo));
        // Reject isolated flecks without filling the negative spaces inside an object.
        boolean[] seen=new boolean[p.length];
        int[] queue=new int[p.length];
        for(int start=0;start<p.length;start++) {
            if(seen[start] || p[start]<.31f)continue;
            int end=1; queue[0]=start; seen[start]=true;
            for(int t=0;t<end;t++){
                int i=queue[t];
                for(int d=0;d<4;d++){
                    int j=i+(d==0?-1:d==1?1:d==2?-s:s);
                    if(j>=0 && j<p.length && !seen[j] && p[j]>=.31f && Math.abs(i%s-j%s)<=1){
                        seen[j]=true; queue[end++]=j;
                    }
                }
            }
            if(end<65) for(int t=0;t<end;t++)p[queue[t]]=0;
        }
        byte[] raw=new byte[w*h],out=new byte[w*h];
        for(int y=0,k=0;y<h;y++)for(int x=0;x<w;x++,k++) {
            float fx=Math.max(0,(x+.5f)*s/w-.5f),fy=Math.max(0,(y+.5f)*s/h-.5f);
            int ix=Math.min((int)fx,s-2),iy=Math.min((int)fy,s-2),i=iy*s+ix;
            float tx=clamp(fx-ix),ty=clamp(fy-iy);
            float a=(p[i]*(1-tx)+p[i+1]*tx)*(1-ty)+(p[i+s]*(1-tx)+p[i+s+1]*tx)*ty;
            raw[k]=(byte)Math.round(255*a);
        }
        // Edge-aware refinement. Local foreground/background colours guide uncertain pixels.
        int step=Math.max(1,Math.max(w,h)/300),count=0;
        for(int y=0,k=0;y<h;y++)for(int x=0;x<w;x++,k++) {
            float a=(raw[k]&255)/255f;
            if(a<.02f)continue;
            if(a<.985f){
                int fr=0,fg=0,fb=0,br=0,bg=0,bb=0,nf=0,nb=0;
                for(int dy=-4;dy<=4;dy++)for(int dx=-4;dx<=4;dx++) {
                    int j=at(x+dx*step,y+dy*step),m=raw[j]&255,c=rgb[j];
                    if(m>=222){fr+=c>>16&255;fg+=c>>8&255;fb+=c&255;nf++;}
                    if(m<=33){br+=c>>16&255;bg+=c>>8&255;bb+=c&255;nb++;}
                }
                if(nf>2 && nb>2) {
                    int c=rgb[k]; br/=nb;bg/=nb;bb/=nb;
                    float r=fr/nf-br,g=fg/nf-bg,b=fb/nf-bb;
                    float d=r*r+g*g+b*b;
                    float t=clamp((r*((c>>16&255)-br)+g*((c>>8&255)-bg)+b*((c&255)-bb))/(d+1));
                    float weight=.82f*clamp(d/6500f)*clamp(5*Math.min(a,1-a));
                    a+=(t-a)*weight;
                }
            }
            float t=clamp((a-.23f)/.55f);
            out[k]=(byte)Math.round(255*t*t*(3-2*t));
            if(t>.5f) count++;
        }
        if(count<.005f*w*h || count>.988f*w*h)return null;
        // A light separable blur followed by a soft threshold removes single-pixel
        // fringe without closing up handles or losing antialiasing on a diagonal.
        for(int y=0,i=0;y<h;y++)for(int x=0;x<w;x++,i++){
            int total=(out[at(x-2,y)]&255)+4*(out[at(x-1,y)]&255)+6*(out[i]&255)
                +4*(out[at(x+1,y)]&255)+(out[at(x+2,y)]&255);
            raw[i]=(byte)((total+8)/16);
        }
        for(int y=0,i=0;y<h;y++)for(int x=0;x<w;x++,i++){
            int total=(raw[at(x,y-2)]&255)+4*(raw[at(x,y-1)]&255)+6*(raw[i]&255)
                +4*(raw[at(x,y+1)]&255)+(raw[at(x,y+2)]&255);
            out[i]=(byte)Math.round(255*clamp((total/16f-65)/125));
        }
        return out;
    }
    float[] classify(String path,byte[] mask) throws OrtException {
        int left=w,top=h,right=0,bottom=0;
        for(int y=0,k=0;y<h;y++)for(int x=0;x<w;x++,k++) {
            if((mask[k]&255)<128)continue;
            left=Math.min(left,x);right=Math.max(right,x);top=Math.min(top,y);bottom=Math.max(bottom,y);
        }
        float size=Math.max(1,Math.max(right-left+1,bottom-top+1))*1.13f;
        float[] p=infer(path,224,(left+right)*.5f,(top+bottom)*.5f,size,size,mask);
        float max=-Float.MAX_VALUE,sum=0;
        for(float v:p)max=Math.max(v,max);
        for(int i=0;i<p.length;i++){p[i]=(float)Math.exp(p[i]-max);sum+=p[i];}
        for(int i=0;i<p.length;i++)p[i]/=sum;
        return p;
    }
}

