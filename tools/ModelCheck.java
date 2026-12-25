package studio.shici;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.List;
import javax.imageio.ImageIO;

/** Run the shipped inference code on the provided sample, without touching the assets. */
public final class ModelCheck {
    public static void main(String[] argv) throws Exception {
        String a = "app/src/main/assets/";
        BufferedImage image = ImageIO.read(new File(a+"mug.jpg"));
        int w=image.getWidth(), h=image.getHeight();
        Vision frame = new Vision(image.getRGB(0,0,w,h,null,0,w),w,h);
        List<Finder.Box> boxes=Finder.find(a+"yolox_tiny.onnx",frame);
        Finder.Box target=Finder.primary(boxes);
        if(target==null || target.kind!=41)throw new AssertionError("Expected the sample cup");
        System.out.println("YOLOX-Tiny: cup, score "+target.score);
        Matte matte=new Matte(frame);
        for (String model:new String[]{"u2net","u2netp"}){
            byte[] mask=matte.extract(a+model+".onnx",target);
            if(mask==null||mask.length!=w*h)throw new AssertionError("Bad mask "+model);
            BufferedImage output=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
            int filled=0;
            for(int i=0;i<mask.length;i++){
                int alpha=mask[i]&255;
                if(alpha>127)filled++;
                output.setRGB(i%w,i/w,(alpha<<24)|(frame.rgb[i]&0xffffff));
            }
            if(filled<w*h*.05||filled>w*h*.95)throw new AssertionError("Unexpected foreground area");
            float[] labels=frame.classify(a+"mobilenet.onnx",mask);
            if(labels.length!=1000||!Float.isFinite(labels[504]))throw new AssertionError("Bad labels");
            int best=0;
            for(int j=1;j<labels.length;j++)if(labels[j]>labels[best])best=j;
            System.out.printf("%s: %.1f%% foreground, MobileNetV2 top ID %d, mug score %.3f%n",
                    model,filled*100.0/(w*h),best,labels[504]);
            File out=new File("build/model-check/mug-"+model+".png");
            out.getParentFile().mkdirs();
            ImageIO.write(output,"png",out);
            System.out.println("Saved "+out.getPath());
        }
    }
}
