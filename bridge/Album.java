package cn.shike.flipmoment;

import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.*;
import android.widget.ImageView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

/** App-private reduced copies only. No persistent access to the user's photo library. */
final class Album {
    static final int MAX=30;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Context context;
    private final File directory;
    private final SharedPreferences prefs;
    private final Engine engine;
    private final ArrayList<String> names=new ArrayList<String>();
    private String requested="",displayed="";
    private Bitmap current;
    private volatile int serial=0,previewGeneration=0;
    private volatile boolean closed;
    private boolean enabled;
    int seconds;
    boolean importing;
    Album(Context c,SharedPreferences p,Engine state){
        context=c.getApplicationContext();prefs=p;engine=state;
        directory=context.getDir("wallpaper",Context.MODE_PRIVATE);
        for(String id:prefs.getString("photos","").split(",")){
            if(id.matches("[a-f0-9-]{36}\\.jpg")&&new File(directory,id).isFile()&&names.size()<MAX)names.add(id);
        }
        seconds=Math.max(1,Math.min(86400,prefs.getInt("seconds",30)));
        enabled=prefs.getBoolean("wallpaperOn",true)&&!names.isEmpty();
        engine.album(enabled?names.size():0,seconds,0);
    }
    int size(){return names.size();}
    boolean active(){return enabled&&!names.isEmpty();}
    void setEnabled(boolean value){enabled=value&&size()>0;commit();}
    void first(int i){if(i<0||i>=size())return;Collections.rotate(names,-i);enabled=true;commit();}
    void interval(int value){seconds=Math.max(1,Math.min(86400,value));commit();}
    void remove(int i){
        if(i<0||i>=size())return;
        String id=names.remove(i);if(names.isEmpty())enabled=false;
        commit();discard(new File(directory,id));
    }
    private void commit(){
        StringBuilder list=new StringBuilder();for(String name:names){if(list.length()>0)list.append(',');list.append(name);}
        prefs.edit().putString("photos",list.toString()).putInt("seconds",seconds).putBoolean("wallpaperOn",enabled).apply();
        serial++;requested="";engine.album(active()?size():0,seconds,0);
        if(!active()||!names.contains(displayed)){current=null;displayed="";}
    }
    private void discard(File file){
        try{if(file.getCanonicalFile().getParentFile().equals(directory.getCanonicalFile()))file.delete();}catch(IOException ignore){}
    }
    void close(){closed=true;serial++;previewGeneration++;current=null;}
    void leave(){serial++;requested="";previewGeneration++;}
    void resetPreviews(){previewGeneration++;}
    void thumbnail(final ImageView v,int i){
        final File file=new File(directory,names.get(i));final int gen=previewGeneration;
        IO.execute(new Runnable(){public void run(){
            if(closed||gen!=previewGeneration)return;
            final Bitmap thumb=decode(file,240);
            main.post(new Runnable(){public void run(){if(!closed&&gen==previewGeneration&&thumb!=null)v.setImageBitmap(thumb);}});
        }});
    }
    void render(final Glass view){
        if(!active()){view.wallpaper(null);return;}
        final int idx=engine.n(Engine.PHOTO);if(idx<0||idx>=size())return;
        final String name=names.get(idx);view.wallpaper(current);
        if(name.equals(requested))return;
        requested=name;final int gen=++serial;
        if(name.equals(displayed)&&current!=null)return;
        final int edge=Math.max(1280,Math.min(2560,Math.max(view.getResources().getDisplayMetrics().widthPixels,view.getResources().getDisplayMetrics().heightPixels)));
        IO.execute(new Runnable(){public void run(){
            if(closed||gen!=serial)return;
            final Bitmap photo=decode(new File(directory,name),edge);
            main.post(new Runnable(){public void run(){
                if(closed||gen!=serial||engine.n(Engine.PAGE)!=0)return;
                if(photo!=null){displayed=name;current=photo;view.wallpaper(photo);view.invalidate();}
            }});
        }});
    }
    private static Bitmap decode(File file,int max){
        try{
            BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),opt);
            if(opt.outWidth<1||opt.outHeight<1)return null;
            int largest=Math.max(opt.outWidth,opt.outHeight);opt.inSampleSize=1;
            while(largest/opt.inSampleSize>max*1.3 || (long)opt.outWidth*opt.outHeight/opt.inSampleSize/opt.inSampleSize>6300000L)opt.inSampleSize*=2;
            opt.inJustDecodeBounds=false;opt.inPreferredConfig=Bitmap.Config.ARGB_8888;
            return BitmapFactory.decodeFile(file.getPath(),opt);
        }catch(OutOfMemoryError err){return null;}catch(RuntimeException ex){return null;}
    }
    private String importOne(Uri uri)throws Exception{
        if(!ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()))return null;
        File temp=File.createTempFile("load-",".tmp",directory);File output=null;Bitmap raw=null,rotated=null;boolean complete=false;
        try{
            try(InputStream in=context.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(temp)){
                if(in==null)return null;byte[] bytes=new byte[32768];int total=0,n;
                while((n=in.read(bytes))!=-1){total+=n;if(total>64*1024*1024||closed)return null;out.write(bytes,0,n);}
            }
            raw=decode(temp,2560);if(raw==null)return null;
            int angle=1;try{angle=new ExifInterface(temp.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}catch(Exception ignore){}
            Matrix m=new Matrix();
            switch(angle){
                case 2:m.setScale(-1,1);break;case 3:m.setRotate(180);break;case 4:m.setScale(1,-1);break;
                case 5:m.setRotate(90);m.postScale(-1,1);break;case 6:m.setRotate(90);break;
                case 7:m.setRotate(-90);m.postScale(-1,1);break;case 8:m.setRotate(-90);break;
            }
            float f=Math.min(1,2560f/Math.max(raw.getWidth(),raw.getHeight()));m.postScale(f,f);
            rotated=Bitmap.createBitmap(raw,0,0,raw.getWidth(),raw.getHeight(),m,true);
            output=new File(directory,UUID.randomUUID().toString()+".jpg");
            try(OutputStream out=new BufferedOutputStream(new FileOutputStream(output))){if(!rotated.compress(Bitmap.CompressFormat.JPEG,92,out))return null;}
            complete=true;return output.getName();
        }finally{
            if(rotated!=null&&rotated!=raw)rotated.recycle();if(raw!=null)raw.recycle();
            discard(temp);if(!complete&&output!=null)discard(output);
        }
    }
    interface Result{void done(int imported,int skipped);}
    void load(final List<Uri> choices,final Result result){
        if(importing)return;importing=true;final int free=MAX-size();
        IO.execute(new Runnable(){public void run(){
            final ArrayList<String> fresh=new ArrayList<String>();
            for(Uri uri:choices){
                if(closed||fresh.size()>=free)break;
                try{String id=importOne(uri);if(id!=null)fresh.add(id);}catch(Exception ignore){}catch(OutOfMemoryError ignore){}
            }
            main.post(new Runnable(){public void run(){
                if(closed){for(String name:fresh)discard(new File(directory,name));return;}
                importing=false;if(!fresh.isEmpty()){names.addAll(fresh);enabled=true;commit();}
                result.done(fresh.size(),choices.size()-fresh.size());
            }});
        }});
    }
}
