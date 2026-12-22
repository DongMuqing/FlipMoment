package cn.shike.flipmoment;

import java.io.*;
import java.net.URL;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

/** Read only the Chinese line. Failure is non-fatal and never replaces a good local value. */
final class Quote {
    static final String ENDPOINT="https://dddn.net/api.php";
    static String parse(String body){
        try {
            JSONObject response=new JSONObject(body);
            if(!response.optBoolean("ok",false)||response.optInt("code",0)!=200)return null;
            Object value=response.getJSONObject("data").opt("zh");
            if(!(value instanceof String))return null;
            String text=((String)value).replaceAll("[\\s\\p{Cc}]+"," ").trim();
            if(text.length()==0||text.length()>256||text.indexOf('<')>=0||text.indexOf('\ufffd')>=0)return null;
            return text;
        }catch(Exception badData){return null;}
    }
    static String get(){
        HttpsURLConnection c=null;
        try{
            c=(HttpsURLConnection)new URL(ENDPOINT).openConnection();
            c.setConnectTimeout(2200);c.setReadTimeout(2200);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");c.setRequestProperty("Cache-Control","no-cache");
            if(c.getResponseCode()!=200||c.getContentLength()>16384)return null;
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[1024];int n;
                while((n=in.read(buf))!=-1){if(out.size()+n>16384||Thread.currentThread().isInterrupted())return null;out.write(buf,0,n);}
                return parse(out.toString("UTF-8"));
            }
        }catch(IOException|SecurityException ignored){return null;}
        finally{if(c!=null)c.disconnect();}
    }
}
