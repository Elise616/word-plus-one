package studio.shici;
import java.util.*;

/** Run foreground extraction with margin for the selected object. */
final class Matte {
    private final Vision frame;
    private final int w,h,n;
    Matte(Vision v){frame=v;w=v.w;h=v.h;n=w*h;}
    byte[] extract(String model,Finder.Box box)throws Exception{
        if(box==null)return frame.extract(model);
        int dx=Math.max(9,Math.round(box.width()*.135f)),dy=Math.max(9,Math.round(box.height()*.135f));
        int left=Math.max(0,box.x-dx),top=Math.max(0,box.y-dy);
        int width=Math.min(w,box.r+dx)-left,height=Math.min(h,box.b+dy)-top;
        int[] pixels=new int[width*height];
        for(int y=0;y<height;y++)System.arraycopy(frame.rgb,(top+y)*w+left,pixels,y*width,width);
        byte[] m=new Vision(pixels,width,height).extract(model),out=new byte[n];
        if(m==null)return null;
        for(int y=0;y<height;y++)System.arraycopy(m,y*width,out,(top+y)*w+left,width);
        int pad=Math.max(3,Math.min(dx,dy)/(box.solid()?1:2));
        int l=box.x-pad,t=box.y-pad,r=box.r+pad,b=box.b+pad;
        for(int y=top;y<top+height;y++)for(int x=left;x<left+width;x++){
            if(x<l||x>r||y<t||y>b)out[y*w+x]=0;
        }
        return clean(out,box);
    }
    // Two-pass distance transform means large photos don't need a large convolution.
    int[] distance(boolean[] bits, boolean value){
        int[] d=new int[n];
        for(int i=0;i<n;i++){
            if(bits[i]==value)continue;
            int z=100000;
            if(i>=w)z=Math.min(z,d[i-w]+3);
            if(i%w!=0){z=Math.min(z,d[i-1]+3);if(i>=w)z=Math.min(z,d[i-w-1]+4);}
            if(i>=w && i%w!=w-1)z=Math.min(z,d[i-w+1]+4);
            d[i]=z;
        }
        for(int i=n-1;i>=0;i--){
            int z=d[i];
            if(i+w<n)z=Math.min(z,d[i+w]+3);
            if(i%w!=w-1){z=Math.min(z,d[i+1]+3);if(i+w<n)z=Math.min(z,d[i+w+1]+4);}
            if(i+w<n&&i%w!=0)z=Math.min(z,d[i+w-1]+4);
            d[i]=z;
        }
        return d;
    }
    int flood(boolean[] bits,boolean[] seen,int[] queue,int start,boolean value){
        int end=1;queue[0]=start;seen[start]=true;
        for(int t=0;t<end;t++){
            int k=queue[t];
            for(int d=0;d<4;d++){
                int j=k+(d==0?-1:d==1?1:d==2?-w:w);
                if(j>=0&&j<n&&!seen[j]&&bits[j]==value&&Math.abs(k%w-j%w)<=1){
                    queue[end++]=j;seen[j]=true;
                }
            }
        }
        return end;
    }
    byte[] clean(byte[] raw,Finder.Box box){
        boolean solid=box.solid();
        int area=box.width()*box.height(),side=Math.min(box.width(),box.height());
        boolean[] bits=new boolean[n],seen=new boolean[n];
        int[] q=new int[n];
        for(int i=0;i<n;i++)bits[i]=(raw[i]&255)>(solid?58:114);
        // Solid electronics have no through-holes. Never close a handle in a cup.
        if(solid){
            for(int i=0;i<n;i++)if(!bits[i]&&!seen[i]){
                int end=flood(bits,seen,q,i,false);boolean edge=false;
                for(int j=0;j<end&&!edge;j++){int k=q[j];edge=k<w||k>=n-w||k%w==0||k%w==w-1;}
                if(!edge)for(int j=0;j<end;j++)bits[q[j]]=true;
            }
        }
        int radius=solid?Math.max(2,Math.round(side*.025f)):0;
        if(solid){
            int[] d=distance(bits,false);
            for(int i=0;i<n;i++)bits[i]=d[i]>radius*3;
        }
        Arrays.fill(seen,false);
        int winner=-1;float best=0;
        for(int i=0;i<n;i++)if(bits[i]&&!seen[i]){
            int end=flood(bits,seen,q,i,true);float score=0;
            for(int j=0;j<end;j++){
                int x=q[j]%w,y=q[j]/w;
                if(x>=box.x&&x<box.r&&y>=box.y&&y<box.b)score++;
            }
            if(score>best){best=score;winner=i;}
        }
        if(winner<0||best<area*.018f)return null;
        if(solid){
            Arrays.fill(seen,false);flood(bits,seen,q,winner,true);
            int[] d=distance(seen,true);
            for(int i=0;i<n;i++)bits[i]=d[i]<=(radius+1)*3&&(raw[i]!=0||d[i]<=radius*3);
            // Close narrow notches between keys and across a glossy palm rest.
            int size=Math.max(2,Math.round(side*.018f))*3;
            d=distance(bits,true);for(int i=0;i<n;i++)bits[i]=d[i]<=size;
            d=distance(bits,false);for(int i=0;i<n;i++)bits[i]=d[i]>size;
            int sum=0;
            for(int i=0;i<n;i++)if(bits[i])sum++;
            if(sum<area*.17f)return null;
            for(int y=0,i=0;y<h;y++)for(int x=0;x<w;x++,i++){
                int a=bits[i]?4:0;
                if(bits[x==0?i:i-1])a++;if(bits[x==w-1?i:i+1])a++;
                if(bits[y==0?i:i-w])a++;if(bits[y==h-1?i:i+w])a++;
                raw[i]=(byte)Math.round(255*Math.max(0,Math.min(1,(a-1)/6f)));
            }
        } else {
            Arrays.fill(seen,false);
            for(int i=0;i<n;i++)if(bits[i]&&!seen[i]){
                int end=flood(bits,seen,q,i,true);
                if(end<.04f*best)for(int j=0;j<end;j++)bits[q[j]]=false;
            }
            int[] d=distance(bits,true);
            for(int i=0;i<n;i++)if(d[i]>5)raw[i]=0;
        }
        return raw;
    }
}
