package studio.shici;
import android.content.Context;
import android.util.Base64;
import java.io.*;
import java.util.UUID;

/** No Internet permission or persistent copy. Only stages an explicitly requested frame. */
final class AppleLink {
    static File root(Context context)throws IOException{
        File ext=context.getExternalFilesDir(null);
        if(ext==null)throw new IOException();
        File dir=new File(ext,"cutout");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        return dir;
    }
    static void clean(Context context){
        try{
            File[] list=root(context).listFiles();
            if(list!=null)for(File f:list)if(f.getName().matches("[0-9a-f-]{36}[.]jpg([.](tmp|part|mask))?"))f.delete();
        }catch(IOException ignored){}
    }
    static byte[] lift(Context context,String image,int count)throws Exception{
        File dir=root(context);
        String id=UUID.randomUUID().toString()+".jpg";
        File photo=new File(dir,id),tmp=new File(dir,id+".tmp"),mask=new File(dir,id+".mask"),part=new File(dir,id+".part");
        try{
            try(FileOutputStream file=new FileOutputStream(tmp)){file.write(Base64.decode(image.substring(image.indexOf(',')+1),Base64.DEFAULT));}
            if(!tmp.renameTo(photo))throw new IOException();
            for(int i=0;i<80;i++){
                if(mask.isFile()){
                    if(mask.length()!=count)throw new IOException();
                    byte[] data=new byte[count];
                    try(DataInputStream input=new DataInputStream(new FileInputStream(mask))){input.readFully(data);}
                    return data;
                }
                Thread.sleep(200);
            }
            return null;
        }finally{
            photo.delete();tmp.delete();mask.delete();part.delete();
        }
    }
}
