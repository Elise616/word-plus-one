package studio.shici;
import java.io.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.*;
import java.nio.file.*;
public class Smoke {
 public static void main(String[] args)throws Exception{
   String root="app/src/main/assets/";
   BufferedImage src=ImageIO.read(new File(args[0]));
   int w=src.getWidth(),h=src.getHeight();
   float factor=Math.min(1f,800f/Math.max(w,h));w=Math.round(w*factor);h=Math.round(h*factor);
   BufferedImage photo=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
   java.awt.Graphics2D g=photo.createGraphics();
   g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);
   g.drawImage(src,0,0,w,h,null);g.dispose();
   ImageIO.write(photo,"jpg",new File(root+"mug.jpg"));
   photo=ImageIO.read(new File(root+"mug.jpg"));
   Vision v=new Vision(photo.getRGB(0,0,w,h,null,0,w),w,h);
   long t=System.nanoTime();byte[] mask=v.extract(root+"u2netp.onnx");
   if(mask==null)throw new IOException("No foreground");
   float[] p=v.classify(root+"mobilenet.onnx",mask);
   System.out.println("Size "+w+"x"+h+", handle opening alpha "+(mask[(int)(h*.45)*w+(int)(w*.76)]&255)+", body alpha "+(mask[(int)(h*.45)*w+(int)(w*.45)]&255));
   System.out.println((System.nanoTime()-t)/1e6+" ms");
   Integer[] ids=new Integer[1000];for(int i=0;i<ids.length;i++)ids[i]=i;
   Arrays.sort(ids,(a,b)->Float.compare(p[b],p[a]));
   for(int i=0;i<7;i++)System.out.println(ids[i]+" "+p[ids[i]]);
   BufferedImage m=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
   for(int i=0;i<mask.length;i++) m.setRGB(i%w,i/w,(mask[i]&255)*0x010101);
   ImageIO.write(m,"png",new File(root+"mug-mask.png"));
 }
}

