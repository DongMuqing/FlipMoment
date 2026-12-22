package cn.shike.flipmoment;

import java.nio.*;
import java.text.SimpleDateFormat;
import java.util.*;

/** Platform adapter: native-order snapshot, local time and the 1.x migration. */
final class Engine {
    static {System.loadLibrary("moment");}
    static final int TICK=0,OPEN=1,TAP=2,DOCK=3,START=4,MARK=5,PAUSE=6,CLEAR=7,ROTATE=8,HISTORY=9,THEMES=10,CUSTOM=11,HOME=12,BACK=13,RESUME=14,WALLPAPERS=15;
    static final int PHOTO_COUNT=1550,INTERVAL=1551,PHOTO=1552,NEXT_PHOTO=1553;
    static final int SMALLER=16,LARGER=17;
    int fontPercent=100;
    void zoom(int change){fontPercent=Math.max(60,Math.min(130,fontPercent+change));}
    float digitSize(){
        float width=dim(5),height=dim(6);
        float nominal=Math.min(width*(height>width*1.2f?.69f:.58f),height*.64f);
        return nominal*fontPercent/100f;
    }
    float toolSize(){return Math.min(dim(3),(w-2*dim(1)*.64f)/7f);}
    float toolLeft(){return w-dim(1)*.64f-7*toolSize();}
    boolean stacked(){return toolLeft()-dim(1)<195*dim(0);}
    float toolY(){return dim(4)+(stacked()?dim(3)+4*dim(0):0);}
    float headingWidth(){return Math.min((daily.length()>21?400:286)*dim(0),(stacked()?w-dim(1):toolLeft()-8*dim(0))-dim(1));}
    void album(int size,int seconds,int first){
        put(PHOTO_COUNT,size);put(INTERVAL,seconds);put(PHOTO,first);put(NEXT_PHOTO,0);
    }
    static final int MODE=0,START_TIME=1,COUNT=5,ROWS=6,BAR=1512,LIVE=1514,TIME=1515,PREV=1516,PHASE=1518,DELAY=1519,PAGE=1520;
    private static final int SHOW_DOCK=1521;
    // Do not import a bare VISIBLE flag in a View subclass: View.VISIBLE is zero (MODE).
    boolean dockVisible(){return get(SHOW_DOCK)==1;}
    boolean headerVisible(){return get(BAR)==1 && get(PAGE)==0;}
    private static final String[] LINES={
        "不赶路的时候，也能看见风景。","把今天过成喜欢的样子。","山有回音，路有下一程。","先做五分钟，再决定要不要继续。",
        "一页一页读，书就薄了。","春天从一小片新绿开始。","慢一点，听听窗外的声音。","给今天留一段空白。",
        "晚霞不催人，落日自有时。","星星也需要夜色。","把远方拆成脚下的一步。","抬起头，云正好经过。",
        "把心放在眼前这一件事上。","每次出发，都算数。","在平常日子里收集好消息。","小事做久了，也有回响。",
        "走过的路，会变成你的地图。","雨天也有适合雨天的事。","别忘了给自己放个小假。","花开有时，等待也有意义。",
        "今天试一条没走过的路。","灯亮起来，夜就有了温度。","把喜欢的事写进日程。","一杯热茶，也是一段好时光。",
        "收好昨天，腾出双手接住今天。","先把第一行写下来。","风会停，潮水也会回来。","有些答案在散步的路上。",
        "光从叶缝里，落进寻常日子。","日子缓缓，心里有光。","专心做事，安心休息。","别急，种子也在忙着生长。"
    };
    private long calendarDay=Long.MIN_VALUE;
    String heading="",daily="";
    private long quoteDay=Long.MIN_VALUE;
    private String remote="";
    void setQuote(long day,String line){
        if(line==null||line.isEmpty())return;
        quoteDay=day;remote=line;calendarDay=Long.MIN_VALUE;
    }
    void updateHeading(){
        long day=get(TIME)/86400L;if(day==calendarDay)return;
        calendarDay=day;
        SimpleDateFormat format=new SimpleDateFormat("dd/MMM/yyyy   EEEE",Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC")); // TIME already includes the device's local offset.
        heading=format.format(new Date(day*86400000L));
        daily=day==quoteDay?remote:LINES[(int)((day%LINES.length+LINES.length)%LINES.length)];
    }
    final ByteBuffer data=ByteBuffer.allocateDirect(163840).order(ByteOrder.nativeOrder());
    final SimpleDateFormat stamp=new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS",Locale.US);
    final long boot;
    TimeZone zone=TimeZone.getDefault();
    float w=720,h=360;
    Engine(long boot){this.boot=boot;stamp.setTimeZone(TimeZone.getTimeZone("GMT"));stamp.setLenient(false);}
    static native int step(ByteBuffer state,int event,long now,long local,long epoch,long boot,float w,float h);
    int send(int action,long mono,long wall){
        int result=step(data,action,mono,wall+zone.getOffset(wall),wall,boot,w,h);
        if(result<0)throw new IllegalStateException("JNI state");return result;
    }
    long get(int i){return data.getLong(i*8);}
    int n(int i){return (int)get(i);}
    float dim(int i){return get(1530+i)/100f;}
    void put(int i,long v){data.putLong(i*8,v);}
    String date(long local){return stamp.format(new Date(local)).substring(0,22);}
    static String two(long n){return n<10?"0"+n:Long.toString(n);}
    static String duration(long ms){long t=ms/10;return (t>=360000?two(t/360000)+":":"")+two(t/6000%60)+":"+two(t/100%60)+"."+two(t%100);}
    // A task-scoped Bundle may survive background process reclamation, not task removal.
    long[] taskTimer(){
        if(n(MODE)==0)return null;
        long[] state=new long[9];
        for(int i=0;i<state.length;i++)state[i]=get(i);
        return state;
    }
    boolean restoreTask(long[] state,long now,long wall){
        if(state==null||state.length!=9||(state[MODE]!=1&&state[MODE]!=2))return false;
        if(state[ROWS]!=get(ROWS)||state[COUNT]<0||state[2]<0||now<state[2])return false;
        if(boot>=0&&state[7]>=0 ? boot!=state[7] : Math.abs(wall-now-state[8])>60000L)return false;
        if(state[COUNT]>0&&(n(ROWS)==0||state[START_TIME]!=get(12)||state[4]!=get(15)||state[COUNT]!=get(16)))return false;
        for(int i=0;i<state.length;i++)if(i!=ROWS)put(i,state[i]);
        send(RESUME,now,wall);return true;
    }
    byte[] save(){
        // Keep the 2.x binary layout, but never persist live or paused timer fields.
        byte[] out=new byte[1512*8];
        ByteBuffer snapshot=data.duplicate();
        snapshot.position(ROWS*8);snapshot.get(out,ROWS*8,8);
        snapshot.position(9*8);snapshot.get(out,9*8,out.length-9*8);
        return out;
    }
    void restore(byte[] bytes){if(bytes.length==1512*8){data.position(0);data.put(bytes);}}
    long parse(String s)throws Exception{return stamp.parse(s+"0").getTime();}
    void migrate(String text){
        if(text.isEmpty())return;
        try{
            String[] rows=text.split("\n"),a=rows[0].split("\\|");int len=Math.min(300,rows.length-1);
            if(!a[0].isEmpty()){
                put(0,1);put(1,parse(a[0]));put(2,Long.parseLong(a[2]));put(4,Long.parseLong(a[4]));
                put(5,Long.parseLong(a[5]));put(7,Long.parseLong(a[3]));put(8,Long.parseLong(a[1])-get(2));
            }
            put(6,len);String group="";int number=0;
            for(int i=len;i>=1;i--){
                String[] r=rows[i].split("\\|");int p=12+5*(i-1);
                if(!group.equals(r[0])){number=0;group=r[0];}
                number=r.length>4?Integer.parseInt(r[4]):group.equals(a[0])?n(5)-i+1:number+1;
                put(p,parse(r[0]));put(p+1,parse(r[1]));put(p+2,Long.parseLong(r[2]));put(p+3,Long.parseLong(r[3]));put(p+4,number);
            }
            put(11,0x46524f535432L);
        }catch(Exception ignored){put(11,0);}
    }
    void backdrop(int bg,int accent,boolean light){step(data,20,bg,accent,light?1:0,0,w,h);}
    void blurPhoto(int[] pixels,int mist){
        data.position(12800);data.asIntBuffer().put(pixels);
        step(data,21,mist,0,0,0,w,h);
        data.position(12800+128*96*8);data.asIntBuffer().get(pixels);
    }
}
