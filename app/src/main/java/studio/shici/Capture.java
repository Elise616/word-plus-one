package studio.shici;

import android.app.Activity;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.List;

@SuppressWarnings("deprecation")
public final class Capture extends Activity implements TextureView.SurfaceTextureListener {
    private Camera cam;
    private TextureView texture;
    private FrameLayout area;
    private boolean taking;
    private TextView shutter;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String t,int size){
        TextView v=new TextView(this);v.setTextColor(Color.WHITE);v.setGravity(Gravity.CENTER);
        v.setTextSize(size);v.setText(t);return v;
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(0xff111626);
        setContentView(root);
        root.addView(text("对准一个物品，四周留一点空白",16),-1,dp(65));
        area=new FrameLayout(this);area.setBackgroundColor(Color.BLACK);
        texture=new TextureView(this);texture.setSurfaceTextureListener(this);area.addView(texture);
        root.addView(area,new LinearLayout.LayoutParams(-1,0,1));
        FrameLayout actions=new FrameLayout(this);root.addView(actions,-1,dp(112));
        TextView cancel=text("取消",17);cancel.setOnClickListener(v->finish());
        actions.addView(cancel,new FrameLayout.LayoutParams(dp(96),-1,Gravity.LEFT));
        shutter=text("",20);shutter.setContentDescription("拍照");
        GradientDrawable bg=new GradientDrawable();bg.setShape(GradientDrawable.OVAL);bg.setStroke(dp(5),Color.WHITE);bg.setColor(0xffffcf45);
        shutter.setBackground(bg);shutter.setOnClickListener(v->shot());
        actions.addView(shutter,new FrameLayout.LayoutParams(dp(72),dp(72),Gravity.CENTER));
        texture.setOnClickListener(v->{try{if(cam!=null&&!taking)cam.autoFocus((ok,c)->{});}catch(RuntimeException ignored){}});
    }
    @Override protected void onResume(){super.onResume();if(texture.isAvailable())open();}
    @Override protected void onPause(){release();super.onPause();}
    private void release(){
        if(cam!=null){try{cam.stopPreview();}catch(RuntimeException ignored){}cam.release();cam=null;}
    }
    private void error(){
        Toast.makeText(this,"相机不可用，请关闭占用摄像头的应用或从相册选图",Toast.LENGTH_LONG).show();
        finish();
    }
    private void open(){
        if(cam!=null || isFinishing())return;
        try{
            int id=0;Camera.CameraInfo info=new Camera.CameraInfo();
            for(int i=0;i<Camera.getNumberOfCameras();i++){
                Camera.getCameraInfo(i,info);
                if(info.facing==Camera.CameraInfo.CAMERA_FACING_BACK){id=i;break;}
            }
            Camera.getCameraInfo(id,info);
            cam=Camera.open(id);
            int rotation=(info.orientation+360-getWindowManager().getDefaultDisplay().getRotation()*90)%360;
            cam.setDisplayOrientation(rotation);
            Camera.Parameters p=cam.getParameters();
            Camera.Size pic=p.getPictureSize();
            double best=Double.MAX_VALUE;
            for(Camera.Size s:p.getSupportedPictureSizes()){
                double score=Math.abs(s.width-1600)+1600*Math.abs((double)s.width/s.height-4.0/3.0);
                if(score<best){best=score;pic=s;}
            }
            Camera.Size prev=p.getPreviewSize();best=Double.MAX_VALUE;
            for(Camera.Size s:p.getSupportedPreviewSizes()){
                double score=Math.abs(s.width-960)+4000*Math.abs((double)s.width/s.height-(double)pic.width/pic.height);
                if(score<best){best=score;prev=s;}
            }
            p.setPictureSize(pic.width,pic.height);p.setPreviewSize(prev.width,prev.height);p.setRotation(rotation);
            p.setJpegQuality(93);
            List<String> focus=p.getSupportedFocusModes();
            if(focus!=null&&focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            cam.setParameters(p);
            int w=rotation%180==0?prev.width:prev.height,h=rotation%180==0?prev.height:prev.width;
            float scale=Math.min((float)area.getWidth()/w,(float)area.getHeight()/h);
            texture.setLayoutParams(new FrameLayout.LayoutParams(Math.round(w*scale),Math.round(h*scale),Gravity.CENTER));
            cam.setPreviewTexture(texture.getSurfaceTexture());cam.startPreview();taking=false;shutter.setAlpha(1);
        }catch(IOException|RuntimeException ex){release();error();}
    }
    private void shot(){
        if(taking||cam==null)return;
        taking=true;shutter.setAlpha(.4f);
        try{
            cam.takePicture(null,null,(bytes,camera)->{
                if(bytes==null){error();return;}
                try(FileOutputStream out=openTemp()){out.write(bytes);}
                catch(IOException ex){error();return;}
                setResult(RESULT_OK);finish();
            });
        }catch(RuntimeException ex){error();}
    }
    private FileOutputStream openTemp()throws IOException{return new FileOutputStream(new File(getCacheDir(),"new-picture.jpg"));}
    public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){open();}
    public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){}
    public void onSurfaceTextureUpdated(SurfaceTexture t){}
    public boolean onSurfaceTextureDestroyed(SurfaceTexture t){release();return true;}
}

