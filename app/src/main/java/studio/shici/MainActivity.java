package studio.shici;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.speech.tts.*;
import android.util.Base64;
import android.view.View;
import android.webkit.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends Activity {
    private WebView web;
    private Printer printer;
    private TextToSpeech voice;
    private boolean canSpeak;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static final String ORIGIN="https://wordcard.invalid/";
    private static final int PHOTO=41,PICK=42;
    private volatile boolean closed=false;
    @Override protected void onCreate(Bundle bundle){
        super.onCreate(bundle);
        worker.execute(()->AppleLink.clean(this));
        getWindow().setStatusBarColor(0xfffaf8ef);getWindow().setNavigationBarColor(0xfffaf8ef);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        printer=new Printer(this);
        web=new WebView(this);setContentView(web);
        WebSettings cfg=web.getSettings();cfg.setJavaScriptEnabled(true);cfg.setDomStorageEnabled(true);
        cfg.setAllowFileAccess(false);cfg.setAllowContentAccess(false);cfg.setTextZoom(100);
        cfg.setJavaScriptCanOpenWindowsAutomatically(false);
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(url.startsWith(ORIGIN)){
                    String name=url.substring(ORIGIN.length());
                    if(name.matches("[a-zA-Z0-9_-]+[.](html|js|css|jpg|png|ttf)")){
                        String type=name.endsWith(".html")?"text/html":name.endsWith(".js")?"application/javascript":
                            name.endsWith(".css")?"text/css":name.endsWith(".ttf")?"font/ttf":name.endsWith(".png")?"image/png":"image/jpeg";
                        try{return new WebResourceResponse(type,type.startsWith("text")||type.endsWith("javascript")?"UTF-8":null,getAssets().open(name));}
                        catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","UTF-8",404,"Missing",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
            }
        });
        web.setWebChromeClient(new WebChromeClient());
        web.addJavascriptInterface(new Actions(),"Terminal");
        web.loadUrl(ORIGIN+"index.html");
        voice=new TextToSpeech(this,status->runOnUiThread(()->{
            if(!closed && status==TextToSpeech.SUCCESS && voice!=null){
                canSpeak=voice.setLanguage(Locale.US)>=0;
                if(canSpeak){
                    Voice v=voice.getVoice();
                    if(v==null || v.isNetworkConnectionRequired()){
                        canSpeak=false;
                        Set<Voice> voices=voice.getVoices();
                        if(voices!=null)for(Voice local:voices)if(!local.isNetworkConnectionRequired() && "en".equals(local.getLocale().getLanguage())){
                            canSpeak=voice.setVoice(local)==TextToSpeech.SUCCESS;break;
                        }
                    }
                }
            }
        }));
    }
    @Override protected void onResume(){super.onResume();printer.connect();printer.check();}
    @Override public void onBackPressed(){js("back()");}
    @Override protected void onDestroy(){
        closed=true;worker.shutdownNow();printer.close();
        if(voice!=null)voice.shutdown();
        web.removeJavascriptInterface("Terminal");web.destroy();super.onDestroy();
    }
    void js(String code){runOnUiThread(()->{if(!closed)web.evaluateJavascript(code,null);});}
    void message(String fn,String text){js(fn+"("+JSONObject.quote(text)+")");}
    private void camera(){
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.CAMERA},PHOTO);
        else startActivityForResult(new Intent(this,Capture.class),PHOTO);
    }
    @Override public void onRequestPermissionsResult(int req,String[] permissions,int[] results){
        if(req==PHOTO && results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)camera();
        else message("toast","相机未授权，仍可从相册选一张图片");
    }
    public final class Actions {
        @JavascriptInterface public boolean detailMode(){
            return getSharedPreferences("image",MODE_PRIVATE).getBoolean("detail",true);
        }
        @JavascriptInterface public void setDetail(boolean value){
            getSharedPreferences("image",MODE_PRIVATE).edit().putBoolean("detail",value).apply();
        }
        @JavascriptInterface public void apple(){
            message("processing","等待 Mac 返回抠图…");
            worker.execute(()->{
                try{
                    if(currentPhoto==null)throw new IOException();
                    byte[] alpha=AppleLink.lift(MainActivity.this,currentPhoto,current.w*current.h);
                    if(alpha==null){message("failure","未收到结果。请连接 USB，打开 Mac 抠图助手后重试。");return;}
                    int[] gray=new int[alpha.length];
                    for(int i=0;i<gray.length;i++)gray[i]=0xff000000|((alpha[i]&255)*0x010101);
                    Bitmap map=Bitmap.createBitmap(gray,current.w,current.h,Bitmap.Config.ARGB_8888);
                    message("applyApple",data(map,true));map.recycle();
                }catch(Exception|OutOfMemoryError e){message("failure","Mac 未能提取主体，已保留本机结果");}
            });
        }
        @JavascriptInterface public void recognizeExample(){
            message("processing","正在定位物品…");
            worker.execute(()->{
                try(InputStream in=getAssets().open("mug.jpg")){
                    process(BitmapFactory.decodeStream(in));
                }catch(Exception | LinkageError | OutOfMemoryError e){
                    message("failure","本机未完成示例识别，请查看设备信息");
                }
            });
        }
        @JavascriptInterface public void refocus(int index,int l,int t,int r,int b){
            message("processing","正在重新抠图…");
            worker.execute(()->{
                try{
                    if(current==null)throw new IllegalStateException();
                    Finder.Box target;
                    if(index==-2)target=Finder.primary(choices);
                    else if(index>=0)target=choices.get(index);
                    else{
                        if(l<0||t<0||r>current.w||b>current.h||r-l<10||b-t<10)throw new IllegalArgumentException();
                        target=new Finder.Box(current.w,current.h,l,t,r,b,-1,1f);
                        float best=.54f;
                        int kind=-1;
                        for(Finder.Box opt:choices)if(opt.overlap(target)>best){
                            best=opt.overlap(target); kind=opt.kind;
                        }
                        if(kind>=0)target=new Finder.Box(current.w,current.h,l,t,r,b,kind,1f);
                    }
                    identify(current,choices,target,currentPhoto);
                }catch(Exception | LinkageError | OutOfMemoryError error){
                    message("failure","未能重新抠图，请换个范围");
                }
            });
        }
        @JavascriptInterface public void forget(){
            worker.execute(()->{current=null;choices=null;currentPhoto=null;});
        }
        @JavascriptInterface public void diagnostics(){printer.info();}
        @JavascriptInterface public void photo(boolean shoot){
            runOnUiThread(()->{
                if(shoot){camera();return;}
                try{startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PICK);}
                catch(ActivityNotFoundException e){message("toast","没有可用的相册，请使用拍照");}
            });
        }
        @JavascriptInterface public void speak(String s){
            runOnUiThread(()->{
                if(!canSpeak||s.length()>64||voice.speak(s,TextToSpeech.QUEUE_FLUSH,null,"word")==TextToSpeech.ERROR)
                    message("toast","本机尚无可用的离线英语语音包");
            });
        }
        @JavascriptInterface public void leave(){runOnUiThread(()->finish());}
        @JavascriptInterface public void status(){printer.check();}
        @JavascriptInterface public void print(String png){printer.submit(png);}
    }
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);
        if(code!=RESULT_OK)return;
        File capture=new File(getCacheDir(),"new-picture.jpg");
        Uri uri=req==PHOTO?Uri.fromFile(capture):data==null?null:data.getData();
        if(uri==null || (req!=PHOTO && !"content".equals(uri.getScheme()))){message("failure","请选择一张本地照片");return;}
        message("processing","正在定位物品…");
        worker.execute(()->{
            try{process(readPhoto(uri));}
            catch(Exception | LinkageError | OutOfMemoryError ex){message("failure","处理失败，请重拍或选择较小的图片");}
            finally{if(req==PHOTO)capture.delete();}
        });
    }
    private Bitmap readPhoto(Uri uri)throws IOException{
        ContentResolver content=getContentResolver();
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=content.openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outWidth<1||o.outHeight<1)throw new IOException();
        o.inJustDecodeBounds=false;o.inSampleSize=1;
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1650)o.inSampleSize*=2;
        Bitmap b;
        try(InputStream in=content.openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
        if(b==null)throw new IOException();
        int orient=1;
        try(InputStream in=content.openInputStream(uri)){
            orient=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
        }catch(IOException ignored){}
        Matrix mat=new Matrix();
        float scale=Math.min(1,800f/Math.max(b.getWidth(),b.getHeight()));
        mat.setScale(scale,scale);
        if(orient==3||orient==4)mat.postRotate(180);
        if(orient==5||orient==6)mat.postRotate(90);
        if(orient==7||orient==8)mat.postRotate(-90);
        if(orient==2||orient==4||orient==5||orient==7)mat.postScale(-1,1);
        Bitmap small=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),mat,true);
        if(b!=small)b.recycle();
        return small;
    }
    private String model(String name)throws IOException{
        File path=new File(getCodeCacheDir(),"v1-"+name);
        if(!path.exists()){
            File temp=File.createTempFile("net",".part",getCodeCacheDir());
            try(InputStream in=getAssets().open(name);OutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[32768];int n;
                while((n=in.read(buf))>0)out.write(buf,0,n);
            }
            if(!temp.renameTo(path))throw new IOException();
        }
        return path.getAbsolutePath();
    }
    private static String data(Bitmap b,boolean mask){
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        b.compress(mask?Bitmap.CompressFormat.PNG:Bitmap.CompressFormat.JPEG,94,bytes);
        return "data:image/"+(mask?"png":"jpeg")+";base64,"+Base64.encodeToString(bytes.toByteArray(),Base64.NO_WRAP);
    }
    private Vision current;
    private List<Finder.Box> choices;
    private String currentPhoto;
    private void process(Bitmap b)throws Exception{
        int w=b.getWidth(),h=b.getHeight();
        int[] px=new int[w*h];b.getPixels(px,0,w,0,0,w,h);
        String pic=data(b,false);b.recycle();
        Vision frame=new Vision(px,w,h);
        List<Finder.Box> boxes=Collections.emptyList();
        try{boxes=Finder.find(model("yolox_tiny.onnx"),frame);}
        catch(Exception|LinkageError ignored){}
        if(closed)return;
        identify(frame,boxes,Finder.primary(boxes),pic);
        current=frame;choices=boxes;currentPhoto=pic;
    }
    private void identify(Vision v,List<Finder.Box> boxes,Finder.Box target,String pic)throws Exception{
        int w=v.w,h=v.h;
        byte[] mask=null;
        boolean detail=getSharedPreferences("image",MODE_PRIVATE).getBoolean("detail",true);
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();
        ((ActivityManager)getSystemService(ACTIVITY_SERVICE)).getMemoryInfo(info);
        boolean enough=!info.lowMemory&&info.availMem>Math.max(info.threshold+340L*1024*1024,550L*1024*1024);
        Matte matteEngine=new Matte(v);
        Adaptive check=new Adaptive(v);
        if(detail&&enough){
            message("processing","正在精细抠图，约 15 秒…");
            try{mask=matteEngine.extract(model("u2net.onnx"),target);}
            catch(Exception|LinkageError|OutOfMemoryError ignored){}
        }
        if(closed)return;
        if(check.retry(mask,target)){
            message("processing",!detail?"正在快速抠图…":enough?"正在复查主体边缘…":"内存紧张，改用快速抠图…");
            try{
                byte[] alt=matteEngine.extract(model("u2netp.onnx"),target);
                if(check.preferSecond(mask,alt,target))mask=alt;
            }catch(Exception|LinkageError|OutOfMemoryError ignored){}
        }
        boolean usedCrop=false;
        if(mask==null){
            if(target==null){mask=new byte[w*h];Arrays.fill(mask,(byte)255);}
            else{
                mask=new byte[w*h];
                for(int y=target.y;y<target.b;y++)Arrays.fill(mask,y*w+target.x,y*w+target.r,(byte)255);
                usedCrop=true;
            }
        }
        if(closed)return;
        message("processing","正在辨认单词…");
        int kind=target==null?-1:target.kind;
        JSONArray ids=new JSONArray(),list=new JSONArray();
        for(Finder.Box box:boxes){
            list.put(new JSONArray().put(1000+box.kind).put(box.x).put(box.y).put(box.r).put(box.b));
        }
        float[] probs=null;
        // A confident detector knows the whole object, even when the classifier
        // on the crop sees only one key, a screen or part of a ruler.
        if(kind<0||!target.solid()||target.score<.62f){
            try{probs=v.classify(model("mobilenet.onnx"),mask);}catch(Exception|LinkageError ignored){}
        }
        boolean unsure=kind<0||target.score<.53f;
        if(kind==41 && probs!=null&&probs[504]>.27f)ids.put(504);
        if(kind>=0)ids.put(1000+kind);
        if(probs!=null){
            final float[] p=probs;
            Integer[] ranks=new Integer[p.length];for(int i=0;i<p.length;i++)ranks[i]=i;
            Arrays.sort(ranks,(i,j)->Float.compare(p[j],p[i]));
            if(kind<0)unsure=p[ranks[0]]<.40f||p[ranks[0]]<1.6f*p[ranks[1]];
            for(int i=0;i<12;i++)if(p[ranks[i]]>.015f)ids.put(ranks[i]);
        }
        if(kind<0)for(Finder.Box box:boxes)if(box.score>.24f)ids.put(1000+box.kind);
        String matte="";
        if(target!=null||!allOpaque(mask)){
            int[] gray=new int[w*h];
            for(int i=0;i<gray.length;i++)gray[i]=0xff000000|((mask[i]&255)*0x010101);
            Bitmap map=Bitmap.createBitmap(gray,w,h,Bitmap.Config.ARGB_8888);
            matte=data(map,true);map.recycle();
        }
        js("receive('"+pic+"','"+matte+"',"+ids+","+list+","+boxes.indexOf(target)+","+unsure+","+usedCrop+")");
    }
    boolean allOpaque(byte[] pixels){for(byte a:pixels)if((a&255)!=255)return false;return true;}
}
