package cn.shike.flipmoment;
import static cn.shike.flipmoment.Engine.*;
import java.util.TimeZone;
class NativeCheck {
    static long epoch=1704153599500L;
    static void ok(boolean b,String message){if(!b)throw new AssertionError(message);}
    static void send(Engine e,int id,long t){e.send(id,t,epoch+t);}
    static void layout(Engine e,int width,int height){
        e.w=width;e.h=height;send(e,TICK,20100);
        float w=e.dim(5),h=e.dim(6),x=e.dim(7),y=e.dim(8),dw=e.dim(9),dy=e.dim(11);
        ok(w>0&&h>0&&x>=0&&y>=0&&Math.abs(2*x+3*w+2*e.dim(2)-width)<.1,"cards");
        float titleEnd=e.dim(1)+e.headingWidth(),topEnd=e.dim(4)+e.dim(3);
        ok(topEnd<=y+.05,"heading overlaps clock: "+width+"x"+height);
        if(e.n(BAR)==1){
            ok(e.toolLeft()>=0 && e.toolLeft()+7*e.toolSize()<=width+.01,"toolbar bounds");
            ok(e.toolY()+e.toolSize()<=y+.05,"toolbar overlaps clock: "+width+"x"+height);
            ok(titleEnd<=e.toolLeft() || topEnd<=e.toolY(),"heading and toolbar overlap");
        }
        if(!e.dockVisible())ok(Math.abs(2*y+h-height)<.1,"not centered");
        else {
            ok(y+h<=dy+.1 && dw<=width && dy+e.dim(10)<height,"dock collision "+width+" "+height);
            ok(e.dim(15)>=dy && e.dim(14)>=(width-dw)/2-.02 && e.dim(14)+e.dim(12)*3+e.dim(13)*2<=(width+dw)/2+.1,"button bounds");
            ok(e.dim(15)+e.dim(12)<=dy+e.dim(10)+.1,"buttons below dock");
        }
    }
    static void sameSize(){
        Engine base=new Engine(8),wall=new Engine(8);
        send(base,OPEN,0);send(wall,OPEN,0);wall.album(4,30,0);
        int checks=0;
        for(int action:new int[]{TICK,START,MARK,PAUSE,TAP,DOCK,TAP}){
            send(base,action,1000+checks);send(wall,action,1000+checks);
            for(int w:new int[]{320,360,412,540,720,800,1280,1600})for(int h:new int[]{280,360,420,720,800,1280,1600}){
                base.w=wall.w=w;base.h=wall.h=h;send(base,TICK,1000+checks);send(wall,TICK,1000+checks);
                for(int j=0;j<18;j++)ok(base.dim(j)==wall.dim(j),"wallpaper changed geometry "+j);
                checks++;
            }
        }
        System.out.println("Matching wallpaper and normal layout: "+checks+" cases");
    }
    static void wallpaper(){
        Engine a=new Engine(9);send(a,OPEN,0);send(a,THEMES,10);send(a,WALLPAPERS,20);
        ok(a.n(PAGE)==4,"wallpaper page");send(a,BACK,30);ok(a.n(PAGE)==2,"back to themes");
        a.album(3,30,0);send(a,HOME,100);send(a,START,200);send(a,TICK,30099);
        ok(a.n(PHOTO)==0&&a.n(BAR)==0,"first photo full interval");
        send(a,TICK,30100);ok(a.n(PHOTO)==1&&a.n(LIVE)==29900,"rotation during timing");
        send(a,PAUSE,30200);send(a,TICK,60100);ok(a.n(PHOTO)==2&&a.n(LIVE)==30000,"pause does not pause album");
        send(a,TICK,90100);ok(a.n(PHOTO)==0,"wrap");send(a,TICK,150100);ok(a.n(PHOTO)==2,"dropped frames");
        send(a,THEMES,150200);send(a,WALLPAPERS,150201);a.album(2,1,0);send(a,HOME,151000);send(a,TICK,152000);
        ok(a.n(PHOTO)==1,"one second");send(a,RESUME,200000);send(a,TICK,200999);ok(a.n(PHOTO)==1,"resume on same image");
        a.album(1,1,0);send(a,TICK,300000);ok(a.get(NEXT_PHOTO)==0&&a.n(PHOTO)==0,"single image");
        a.album(30,86400,0);send(a,TICK,400000);ok(a.get(NEXT_PHOTO)==86800000L,"24 hours");
        a.album(0,30,0);send(a,TICK,400001);ok(a.get(NEXT_PHOTO)==0,"disable");
        int[] image=new int[128*96];java.util.Arrays.fill(image,0xff000000);image[48*128+64]=0xffffffff;
        a.blurPhoto(image,48);ok(image[0]==0xff000000&&image[48*128+64]!=0xffffffff&&a.n(LIVE)==30000,"photo blur and timer isolated");
        java.util.Arrays.fill(image,0xff56789a);a.blurPhoto(image,48);ok(image[123]==0xff56789a,"flat image");
        System.out.println("Wallpaper tests passed: picker route, intervals, rotation, blur, timer isolation");
    }
    static void header(){
        Engine e=new Engine(3);e.zone=TimeZone.getTimeZone("GMT+08:00");
        java.util.Calendar calendar=java.util.Calendar.getInstance(e.zone,java.util.Locale.US);
        calendar.clear();calendar.set(2026,3,25,23,59,59);long t=calendar.getTimeInMillis();
        e.send(OPEN,1,t);e.updateHeading();String line=e.daily;
        ok(e.heading.equals("25/Apr/2026   Saturday")&&!line.isEmpty(),"English date and weekday: "+e.heading);
        e.send(TICK,1001,t+1000);e.updateHeading();ok(e.heading.equals("26/Apr/2026   Sunday")&&!e.daily.equals(line),"midnight rollover");
        e.send(TICK,2001,t+2000);String next=e.daily;e.updateHeading();ok(next.equals(e.daily),"stable daily quote");
        float w=e.dim(5),h=e.dim(6),original=e.digitSize();e.zoom(-999);ok(e.fontPercent==60&&e.digitSize()<original,"minimum size");
        float last=e.digitSize();for(int i=0;i<14;i++){e.zoom(5);ok(e.digitSize()>last,"zoom step");last=e.digitSize();}
        e.zoom(200);ok(e.fontPercent==130&&e.digitSize()>original&&e.dim(5)==w&&e.dim(6)==h,"maximum size");
        e.send(LARGER,4500,t+4500);e.send(TICK,8000,t+8000);ok(e.n(BAR)==1,"zoom extends toolbar");
        e.send(TICK,9500,t+9500);ok(!e.headerVisible(),"toolbar timeout after zoom");
        long day=e.get(TIME)/86400L;e.setQuote(day,"在线句子");e.updateHeading();
        ok(!e.headerVisible()&&e.daily.equals("在线句子"),"response must not reopen hidden header");
        e.send(TAP,9600,t+9600);ok(e.headerVisible()&&e.daily.equals("在线句子"),"tap reveals both");
        e.send(TICK,14600,t+14600);ok(!e.headerVisible()&&e.dockVisible(),"5s hides date and controls only");
        e.send(RESUME,15000,t+15000);ok(e.headerVisible(),"resume shows header");
        e.send(TICK,16000,t+86405000L);e.updateHeading();ok(!e.daily.equals("在线句子"),"yesterday's cache expired");
        System.out.println("Header: date, weekday, midnight, quote and zoom passed");
    }
    static void taskLifetime(){
        for(boolean pause:new boolean[]{false,true}){
            Engine live=new Engine(9);send(live,OPEN,100);send(live,START,200);send(live,MARK,1200);
            if(pause)send(live,PAUSE,1400);
            long originalStart=live.get(START_TIME);
            byte[] records=live.save();long[] task=live.taskTimer();
            // The existing Activity returns, or Android recreates it in the same task.
            send(live,RESUME,61400);
            Engine restored=new Engine(9);restored.restore(records);send(restored,OPEN,61400);
            ok(restored.restoreTask(task,61400,epoch+61400),"task restoration");
            for(Engine e:new Engine[]{live,restored}){
                ok(e.n(MODE)==(pause?2:1)&&e.n(LIVE)==(pause?1200:61200),"background time including sleep");
                ok(e.n(COUNT)==1&&e.n(ROWS)==1&&e.get(START_TIME)==originalStart,"keep current split and start");
                if(pause)send(e,PAUSE,61400);
                send(e,MARK,61900);
                ok(e.n(COUNT)==2&&e.n(14)==(pause?700:60700)&&e.n(15)==(pause?1700:61700),"split after return");
            }
            Engine fresh=new Engine(9);fresh.restore(records);send(fresh,OPEN,61400);
            ok(!fresh.restoreTask(null,61400,epoch+61400)&&fresh.n(MODE)==0&&fresh.n(LIVE)==0&&fresh.n(COUNT)==0&&fresh.n(ROWS)==1,"swiped task must not resume");
            Engine reboot=new Engine(10);reboot.restore(records);send(reboot,OPEN,61400);
            ok(!reboot.restoreTask(task,61400,epoch+61400),"ignore timer from previous boot");
        }
        System.out.println("Task lifetime: warm resume, system restore, paused/running splits, task removal and reboot passed");
    }
    static void freshSession(){
        for(boolean pause:new boolean[]{false,true}){
            Engine a=new Engine(9);send(a,OPEN,100);send(a,START,200);send(a,MARK,1200);
            send(a,DOCK,1300);if(pause)send(a,PAUSE,1400);
            send(a,ROTATE,1500);send(a,THEMES,1600);send(a,WALLPAPERS,1700);send(a,RESUME,1800);send(a,HOME,1900);
            ok(a.n(MODE)==(pause?2:1)&&a.n(LIVE)==(pause?1200:1700),"internal UI must not reset timer");
            byte[] legacy=new byte[1512*8];a.data.position(0);a.data.get(legacy);
            Engine upgrade=new Engine(9);upgrade.restore(legacy);
            Engine cold=new Engine(9);cold.restore(a.save());
            ok(cold.n(MODE)==0&&cold.n(COUNT)==0&&cold.get(START_TIME)==0,"live state not persisted");
            for(Engine reopened:new Engine[]{a,upgrade,cold}){
                send(reopened,OPEN,2000);send(reopened,RESUME,2100);send(reopened,TICK,6000);
                ok(reopened.n(MODE)==0&&reopened.get(LIVE)==0&&reopened.get(START_TIME)==0&&reopened.n(COUNT)==0,"new launch starts idle");
                ok(!reopened.dockVisible()&&reopened.n(ROWS)==1&&reopened.get(15)==1000,"history and dock preference survive");
                send(reopened,DOCK,6100);send(reopened,MARK,6200);ok(reopened.n(ROWS)==1,"no mark until fresh start");
                send(reopened,START,6300);send(reopened,MARK,6750);
                ok(reopened.n(ROWS)==2&&reopened.n(16)==1&&reopened.n(14)==450&&reopened.n(15)==450,"first new split starts at zero");
            }
        }
        System.out.println("Fresh session: warm return, cold launch, legacy upgrade, paused/running timers and retained history passed");
    }
    public static void main(String[] args){
        taskLifetime();freshSession();header();
        sameSize();wallpaper();
        Engine test=new Engine(1);int[] stripe=new int[128*96];
        for(int j=0;j<stripe.length;j++)stripe[j]=(j%128<64)?0xff000000:0xffffffff;
        int[] clear=stripe.clone(),medium=stripe.clone(),soft=stripe.clone();
        test.blurPhoto(clear,0);test.blurPhoto(medium,48);test.blurPhoto(soft,100);
        ok(java.util.Arrays.equals(stripe,clear),"zero mist must keep detail");
        ok((medium[63]&255)>0&&(medium[63]&255)<(soft[63]&255),"adjustable optical blur");
        TimeZone.setDefault(TimeZone.getTimeZone("GMT"));Engine e=new Engine(9);send(e,OPEN,0);send(e,TICK,4999);ok(e.n(BAR)==1,"early hide");
        float idleY=e.dim(15);send(e,TICK,5000);
        ok(e.n(BAR)==0&&e.dockVisible()&&e.dim(15)==idleY,"5s: only toolbar hides");
        send(e,TAP,5100);ok(e.n(BAR)==1,"tap");send(e,TAP,5150);
        send(e,START,5200);send(e,MARK,6770);
        ok(e.n(BAR)==0&&e.dockVisible(),"timer does not reopen toolbar");
        float runningY=e.dim(15),runningHeight=e.dim(10);
        send(e,PAUSE,7200);send(e,TICK,12200);
        ok(e.dim(15)==runningY&&e.dim(10)==runningHeight&&e.n(COUNT)==1,"paused dock stable");
        ok(e.n(LIVE)==2000&&e.n(BAR)==0&&e.dockVisible(),"pause and auto-hide");
        send(e,MARK,12400);ok(e.n(COUNT)==1,"paused mark");
        send(e,TAP,12500);send(e,DOCK,12600);ok(!e.dockVisible()&&e.n(MODE)==2,"explicit hide on pause");
        send(e,DOCK,12700);ok(e.dockVisible()&&e.n(MODE)==2&&e.n(LIVE)==2000&&e.n(COUNT)==1,"restore paused dock");
        Engine r=e;send(r,RESUME,14000);ok(r.n(MODE)==2&&r.n(LIVE)==2000,"in-session pause survives resume");
        send(r,PAUSE,15000);send(r,MARK,16740);ok(r.n(14)==2170&&r.n(15)==3740&&r.n(16)==2,"split excludes pauses");
        send(r,DOCK,18000);send(r,TICK,18770);ok(r.n(LIVE)==5770&&!r.dockVisible(),"hidden timer");
        send(r,DOCK,19000);send(r,PAUSE,19500);send(r,PAUSE,20000);send(r,MARK,20100);ok(r.n(LIVE)==6600&&r.n(COUNT)==3,"repeated pause");
        Engine old=new Engine(9);old.migrate("2024-01-01 23:59:59.50|1704153599500|0|9|1570|1\n2024-01-01 23:59:59.50|2024-01-02 00:00:01.07|1570|1570|1");send(old,OPEN,2000);
        ok(old.n(COUNT)==0&&old.n(LIVE)==0&&old.n(MODE)==0&&old.n(ROWS)==1&&old.n(14)==1570&&old.date(old.get(13)).equals("2024-01-02 00:00:01.07"),"1.1 migration preserves history only");
        send(old,START,2050);
        for(int i=0;i<305;i++)send(old,MARK,2100+i*100);ok(old.n(ROWS)==300&&old.n(16)==305&&old.n(1511)==6,"300 rows");
        Engine reset=new Engine(10);reset.restore(old.save());send(reset,OPEN,60000);ok(reset.n(MODE)==0&&reset.n(ROWS)==300,"reboot");
        int count=0;
        for(int k=0;k<4;k++){
            if(k==1)send(r,DOCK,20100);if(k==2)send(r,TAP,20100);
            if(k==3){send(r,TAP,20100);send(r,DOCK,20100);send(r,TAP,20100);}
            ok(r.n(BAR)==(k<2?1:0)&&r.dockVisible()==(k==0||k==3),"toolbar and dock independent");
            for(int w=280;w<=1600;w+=8)for(int h=240;h<=1600;h+=8){layout(r,w,h);count++;}
        }
        r.backdrop(0xff000000,0xff9bd8ff,false);ok(r.data.getInt(12800)!=r.data.getInt(12800+128*96*8),"blur");
        send(r,CLEAR,22000);ok(r.n(COUNT)==0&&r.n(ROWS)==0,"clear");
        System.out.println("Rust JNI: timer, migration, blur, controls and "+count+" geometries passed");
    }
}
