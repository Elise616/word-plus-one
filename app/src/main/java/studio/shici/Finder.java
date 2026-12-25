package studio.shici;
import ai.onnxruntime.*;
import java.nio.*;
import java.util.*;

/** Classify and locate objects in the intact frame. Model uses BGR, top-left letterboxing
 *  and stride-relative box coordinates (YOLOX ONNX reference). */
final class Finder {
    static final int S=416, N=S*S;
    static final class Box {
        final int x,y,r,b,kind;
        final float score,priority;
        Box(int w,int h,int l,int t,int right,int bottom,int id,float confidence){
            x=Math.max(0,l);y=Math.max(0,t);r=Math.min(w,right);b=Math.min(h,bottom);
            score=confidence;kind=id;
            double u=(x+r)*.5/w-.5,v=(y+b)*.5/h-.5;
            double area=(double)(r-x)*(b-y)/(w*h);
            // Prefer objects near the aim point. Large background furniture and people
            // should not overwhelm a handheld item in the centre of the viewfinder.
            float prior=kind==60?.36f:kind==0?.59f:kind==56||kind==57?.83f:1f;
            priority=(float)(prior*score*(.57+.43*Math.sqrt(Math.max(0,area)))*Math.exp(-3.4*(u*u+v*v)));
        }
        int width(){return r-x;}
        int height(){return b-y;}
        boolean solid(){return kind==63||kind==64||kind==65||kind==66||kind==67||kind==62||kind==73;}
        float overlap(Box o){
            int inter=Math.max(0,Math.min(r,o.r)-Math.max(x,o.x))*Math.max(0,Math.min(b,o.b)-Math.max(y,o.y));
            return (float)inter/(width()*height()+o.width()*o.height()-inter+1);
        }
    }
    private static void detect(OrtSession net,Vision v, List<Box> boxes,boolean turn)throws OrtException{
        int w=turn?v.h:v.w,h=turn?v.w:v.h;
        float ratio=(float)S/Math.max(w,h);
        FloatBuffer buf=ByteBuffer.allocateDirect(12*N).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for(int y=0,k=0;y<S;y++)for(int x=0;x<S;x++,k++){
            int rgb=0x727272;
            if(x<(int)(w*ratio)&&y<(int)(h*ratio)){
                float u=(x+.5f)/ratio-.5f,t=(y+.5f)/ratio-.5f;
                rgb=turn?v.sample(t,v.h-1-u):v.sample(u,t);
            }
            buf.put(k,rgb&255);buf.put(k+N,rgb>>8&255);buf.put(k+2*N,rgb>>16&255);
        }
        try(OnnxTensor data=OnnxTensor.createTensor(OrtEnvironment.getEnvironment(),buf,new long[]{1,3,S,S});
            OrtSession.Result result=net.run(Collections.singletonMap("images",data))){
            FloatBuffer a=((OnnxTensor)result.get(0)).getFloatBuffer();
            int k=0;
            for(int stride:new int[]{8,16,32}){
                int rows=S/stride;
                for(int y=0;y<rows;y++)for(int x=0;x<rows;x++,k+=85){
                    float obj=a.get(k+4);
                    if(obj<.18f)continue;
                    int kind=0;
                    for(int j=1;j<80;j++)if(a.get(k+5+j)>a.get(k+5+kind))kind=j;
                    float score=obj*a.get(k+5+kind);
                    if(score<.20f)continue;
                    float f=stride/ratio;
                    float cx=(x+a.get(k))*f,cy=(y+a.get(k+1))*f;
                    float dx=(float)Math.exp(a.get(k+2))*f/2,dy=(float)Math.exp(a.get(k+3))*f/2;
                    int l=Math.round(cx-dx),t=Math.round(cy-dy),r=Math.round(cx+dx),b=Math.round(cy+dy);
                    Box q=turn?new Box(v.w,v.h,t,v.h-r,b,v.h-l,kind,score*.95f):
                        new Box(w,h,l,t,r,b,kind,score);
                    if(q.width()>12&&q.height()>12&&q.width()*q.height()>.006*w*h)boxes.add(q);
                }
            }
        }
    }
    static List<Box> find(String model,Vision v)throws OrtException{
        ArrayList<Box> raw=new ArrayList<>(),picked=new ArrayList<>();
        try(OrtSession.SessionOptions opt=new OrtSession.SessionOptions()){
            opt.setIntraOpNumThreads(2);opt.setInterOpNumThreads(1);opt.setCPUArenaAllocator(false);
            try(OrtSession net=OrtEnvironment.getEnvironment().createSession(model,opt)){
                detect(net,v,raw,false);
                float best=0;for(Box box:raw)best=Math.max(box.priority,best);
                if(best<.34f&&v.h>v.w*1.15f)detect(net,v,raw,true);
            }
        }
        raw.sort((a,b)->Float.compare(b.priority,a.priority));
        for(Box q:raw){
            boolean duplicate=false;
            for(Box b:picked)if(q.overlap(b)>(q.kind==b.kind?.45f:.8f)){duplicate=true;break;}
            if(!duplicate)picked.add(q);
            if(picked.size()>=7)break;
        }
        return picked;
    }
    static Box primary(List<Box> choices){
        if(choices.isEmpty())return null;
        Box box=choices.get(0);
        return box.score>=.42f&&box.priority>=.205f?box:null;
    }
}
