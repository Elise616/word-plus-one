package studio.shici;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.*;
import android.util.Base64;
import com.sunmi.peripheral.printer.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

final class Printer {
    private final Context app;
    private final MainActivity page;
    private final ExecutorService jobs=Executors.newSingleThreadExecutor();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private volatile SunmiPrinterService service;
    private boolean bound;
    private final AtomicBoolean printing=new AtomicBoolean(false);
    private final InnerPrinterCallback link=new InnerPrinterCallback(){
        protected void onConnected(SunmiPrinterService s){service=s;check();}
        protected void onDisconnected(){service=null;page.message("printerState","内置打印机已断开");}
    };
    Printer(MainActivity page){this.page=page;app=page.getApplicationContext();}
    void connect(){
        if(bound)return;
        try{bound=InnerPrinterManager.getInstance().bindService(app,link);}
        catch(Exception ignored){bound=false;}
    }
    void close(){
        if(bound)try{InnerPrinterManager.getInstance().unBindService(app,link);}catch(Exception ignored){}
        jobs.shutdownNow();handler.removeCallbacksAndMessages(null);
    }
    private String issue(SunmiPrinterService s)throws Exception{
        if(s==null)return "未连接商米内置打印机";
        int state=s.updatePrinterState();
        switch(state){
            case 1:break;
            case 2:return "打印机准备中，请稍候";
            case 3:return "打印机通信异常";
            case 4:return "缺纸，请装入 57/58 mm 热敏卷纸";
            case 5:return "打印头过热，请稍候";
            case 6:return "请合上纸仓盖";
            case 9:return "未检测到黑标，请检查打印模式";
            case 505:return "未检测到内置打印机";
            default:return "打印机暂不可用 · "+state;
        }
        try{int m=s.getPrinterMode();if(m==2||m==1)return "请在商米打印设置中切换到票据模式";}
        catch(RemoteException ignored){}
        return null;
    }
    void info(){
        jobs.submit(()->{
            StringBuilder text=new StringBuilder(Build.MANUFACTURER+" "+Build.MODEL+" · Android "+Build.VERSION.RELEASE);
            SunmiPrinterService s=service;
            if(s==null)text.append("\n未连接商米内置打印服务");
            else{
                try{text.append("\n打印服务 "+s.getServiceVersion());}catch(Exception ignored){}
                try{
                    int mode=s.getPrinterMode();
                    text.append(" · "+(mode==0?"普通票据":mode==2?"标签模式":mode==1?"黑标模式":"模式未知"));
                }catch(Exception ignored){}
                try{
                    String problem=issue(s);
                    text.append("\n"+(problem==null?"打印机已就绪":problem));
                }catch(Exception e){text.append("\n暂时无法读取打印机状态");}
            }
            text.append("\nV2s 票据规格为 58 mm，最大卷径 40 mm。\n纸仓刻度不能测量当前纸卷。");
            page.message("deviceInfo",text.toString());
        });
    }
    void check(){
        if(jobs.isShutdown())return;
        jobs.submit(()->{
            try{String err=issue(service);page.message("printerState",err==null?"内置打印机已就绪 · 58 mm 票据":err);}
            catch(Exception e){page.message("printerState","无法读取打印机状态");}
        });
    }
    void submit(String encoded){
        if(!printing.compareAndSet(false,true))return;
        final AtomicBoolean done=new AtomicBoolean(false);
        class Result extends InnerResultCallback{
            void end(String msg){
                if(done.compareAndSet(false,true)){printing.set(false);page.message("printFeedback",msg);}
            }
            public void onRunResult(boolean ok){if(!ok)end("打印机未接受，请检查纸仓");}
            public void onReturnString(String s){}
            public void onRaiseException(int code,String msg){end("打印异常 · "+code+"，请先检查出纸情况");}
            public void onPrintResult(int code,String msg){end(code==0?"打印完成，请沿虚线往后折":"打印机返回 "+code+"，请检查纸仓");}
        }
        Result cb=new Result();
        jobs.submit(()->{
            boolean transaction=false;
            SunmiPrinterService s=service;
            try{
                String problem=issue(s);
                if(problem!=null){cb.end(problem);return;}
                if(encoded.length()>650000)throw new IllegalArgumentException();
                byte[] bytes=Base64.decode(encoded,Base64.DEFAULT);
                Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length);
                if(image==null||image.getWidth()!=384||image.getHeight()>1300)throw new IllegalArgumentException();
                s.enterPrinterBuffer(true);transaction=true;
                s.setAlignment(0,null);
                for(int y=0;y<image.getHeight();y+=220){
                    Bitmap band=Bitmap.createBitmap(image,0,y,384,Math.min(220,image.getHeight()-y));
                    s.printBitmap(band,null);
                }
                s.lineWrap(3,null);
                s.exitPrinterBufferWithCallback(true,cb);transaction=false;
                handler.postDelayed(()->cb.end("已提交，未收到完成回执，请先检查出纸"),12000);
            }catch(Exception ex){
                if(transaction)try{s.exitPrinterBuffer(false);}catch(Exception ignored){}
                cb.end("打印通信中断，请先检查出纸情况");
            }
        });
    }
}

