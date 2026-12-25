package studio.shici;
import java.util.*;

final class Adaptive {
    private final Vision v;
    Adaptive(Vision frame){v=frame;}
    // Measure the support inside the requested rectangle. Do not penalize slender
    // subjects in general scenes or require a straight keyboard to fill its box.
    private float support(byte[] mask,Finder.Box box){
        if(mask==null)return -1;
        int left=box==null?0:box.x,top=box==null?0:box.y;
        int right=box==null?v.w:box.r,bottom=box==null?v.h:box.b;
        int width=right-left,height=bottom-top;
        int count=0,x0=right,y0=bottom,x1=left,y1=top;
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++){
            if((mask[y*v.w+x]&255)<128)continue;
            count++;x0=Math.min(x,x0);y0=Math.min(y,y0);
            x1=Math.max(x,x1);y1=Math.max(y,y1);
        }
        if(count==0)return 0;
        float fill=(float)count/(width*height);
        if(box==null)return fill;
        float reach=Math.min((float)(x1-x0+1)/width,(float)(y1-y0+1)/height);
        return .7f*fill+.3f*reach;
    }
    boolean retry(byte[] mask,Finder.Box box){
        if(mask==null)return true;
        if(box==null)return support(mask,null)<.075f;
        if(!box.solid())return false;
        return support(mask,box)<(box.kind==66?.44f:.65f);
    }
    boolean preferSecond(byte[] first,byte[] second,Finder.Box box){
        if(second==null)return false;
        if(first==null)return true;
        if(box==null)return support(second,null)>.15f && support(second,null)<.92f;
        return support(second,box)>support(first,box)+.10f;
    }
}
