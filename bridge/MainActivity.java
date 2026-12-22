package cn.shike.flipmoment;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.provider.Settings;
import android.util.Base64;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import java.util.*;
import static cn.shike.flipmoment.Engine.*;

/** System window, input, preferences and Android widget bindings for the native core. */
public final class MainActivity extends Activity {
    private static final int ERASE=30, APPLY=31, PICK=40, SWITCH=41, DURATION=42, PHOTO_SELECT=230;
    private Album album;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable tick=new Runnable(){public void run(){frame(TICK);}};
    private FrameLayout root;
    private SharedPreferences prefs;
    private Engine e;
    private Palette theme,clockTheme;
    private Glass glass;
    private Typeface font;
    private float scale,density;
    private int chosen,custom,controlKey=-1;
    private boolean running,pressed;
    private static final String SESSION="flipmoment.task.timer";
    private int dp(float x){return Math.round(x*density);}
    private int ink(float level){return Palette.mix(theme.bg,theme.text,level);}
    private int fill(float level){return ink(level);}
    private int contrast(int c){return Palette.light(c)?0xff111820:Color.WHITE;}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);density=getResources().getDisplayMetrics().density;
        prefs=getSharedPreferences("moment",MODE_PRIVATE);
        chosen=prefs.getInt("theme",0);custom=prefs.getInt("custom",0xff375f72);
        theme=clockTheme=chosen<0?Palette.custom(custom):Palette.all[chosen];
        font=Typeface.createFromAsset(getAssets(),"clock.ttf");
        long boot=-1;try{boot=Settings.Global.getInt(getContentResolver(),"boot_count",-1);}catch(RuntimeException ignore){}
        e=new Engine(boot);e.zoom(prefs.getInt("fontPercent",100)-100);
        try{if(prefs.contains("frost"))e.restore(Base64.decode(prefs.getString("frost",""),Base64.NO_WRAP));else e.migrate(prefs.getString("timing",""));}catch(IllegalArgumentException ignored){}
        album=new Album(this,prefs,e);
        long now=SystemClock.elapsedRealtime(),wall=System.currentTimeMillis();
        e.send(OPEN,now,wall);
        if(saved!=null)e.restoreTask(saved.getLongArray(SESSION),now,wall);
        e.zone=TimeZone.getDefault();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|WindowManager.LayoutParams.FLAG_FULLSCREEN);
        root=new FrameLayout(this){protected void onSizeChanged(int w,int h,int ow,int oh){
            super.onSizeChanged(w,h,ow,oh);if(w>0&&h>0){e.w=w/density;e.h=h/density;controlKey=-1;post(tick);}
        }};
        root.setBackgroundColor(theme.bg);setContentView(root);immersive();
    }
    private void immersive(){getWindow().getDecorView().setSystemUiVisibility(5894);}
    public void onWindowFocusChanged(boolean f){super.onWindowFocusChanged(f);if(f)immersive();}
    private final java.util.concurrent.ExecutorService quoteIO=java.util.concurrent.Executors.newSingleThreadExecutor();
    private java.util.concurrent.Future<?> request;
    private int generation;
    private long requestedDay=Long.MIN_VALUE;
    private void refreshQuote(final long day){
        requestedDay=day;
        final int token=++generation;
        if(request!=null)request.cancel(true);
        if(prefs.getLong("quoteDay",Long.MIN_VALUE)==day)e.setQuote(day,prefs.getString("quoteText",""));
        request=quoteIO.submit(new Runnable(){public void run(){
            final String answer=Quote.get();
            if(answer==null||Thread.currentThread().isInterrupted())return;
            handler.post(new Runnable(){public void run(){
                if(generation!=token||isDestroyed())return;
                e.setQuote(day,answer);prefs.edit().putLong("quoteDay",day).putString("quoteText",answer).apply();
                if(glass!=null&&e.headerVisible())glass.invalidate();
            }});
        }});
    }
    @Override protected void onSaveInstanceState(Bundle out){
        super.onSaveInstanceState(out);
        long[] timer=e.taskTimer();
        if(timer!=null)out.putLongArray(SESSION,timer);
    }
    @Override protected void onStart(){
        super.onStart();long wall=System.currentTimeMillis();
        refreshQuote((wall+TimeZone.getDefault().getOffset(wall))/86400000L);
    }
    @Override protected void onStop(){
        ++generation;if(request!=null)request.cancel(true);super.onStop();
    }
    protected void onResume(){super.onResume();running=true;e.zone=TimeZone.getDefault();controlKey=-1;frame(RESUME);}
    protected void onPause(){running=false;album.leave();handler.removeCallbacks(tick);pressed=false;super.onPause();}
    protected void onDestroy(){++generation;quoteIO.shutdownNow();album.close();root.removeCallbacks(tick);handler.removeCallbacks(tick);super.onDestroy();}
    public void onBackPressed(){
        if(e.n(PAGE)!=0)act(BACK);
        else if(e.n(BAR)==0)act(TAP);
        else if(!moveTaskToBack(true))super.onBackPressed();
    }
    private void save(){prefs.edit().putString("frost",Base64.encodeToString(e.save(),Base64.NO_WRAP)).remove("timing").apply();}
    private void act(int action){dispatch(action,SystemClock.elapsedRealtime(),System.currentTimeMillis());}
    private void dispatch(int action,long now,long wall){
        if(action==SMALLER||action==LARGER){
            e.zoom(action==SMALLER?-5:5);prefs.edit().putInt("fontPercent",e.fontPercent).apply();
        }
        if(action==PICK){choosePhotos();return;}
        if(action==DURATION){editInterval();return;}
        if(action==SWITCH){album.setEnabled(!album.active());action=WALLPAPERS;}
        if(action==ERASE){
            new AlertDialog.Builder(this).setTitle("清空记录？").setMessage("将删除全部时差记录和当前起点。")
              .setNegativeButton("取消",null).setPositiveButton("清空",new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){act(CLEAR);}}).show();return;
        }
        if(action==CUSTOM)custom=clockTheme.bg;
        if(action>=100||action==APPLY){
            if(album.active())album.setEnabled(false);
            chosen=action==APPLY?-1:action-100;theme=clockTheme=chosen<0?Palette.custom(custom):Palette.all[chosen];
            prefs.edit().putInt("theme",chosen).putInt("custom",custom).apply();glass=null;action=HOME;
        }
        int orientation=e.send(action,now,wall);if(orientation>0)setRequestedOrientation(orientation);
        if(action>=DOCK&&action<=CLEAR)save();
        controlKey=-1;frame(TICK);
    }
    private void frame(int event){
        handler.removeCallbacks(tick);if(!running||root.getWidth()<=0)return;
        e.send(event,SystemClock.elapsedRealtime(),System.currentTimeMillis());scale=e.dim(0);
        long localDay=e.get(TIME)/86400L;
        if(requestedDay!=localDay)refreshQuote(localDay);
        int page=e.n(PAGE);
        theme=page==0?clockTheme:Palette.SETTINGS;
        if(page!=0){
            if(controlKey!=-2){album.leave();root.removeAllViews();root.setBackgroundColor(theme.bg);panel();controlKey=-2;}return;
        }
        if(glass==null){glass=new Glass(this,e,theme,font,prefs.getInt("mist",48));bind(glass,TAP);}
        album.render(glass);
        boolean showDock=e.dockVisible();
        int key=e.n(BAR)+(showDock?2:0)+4*e.n(MODE)+(e.n(COUNT)>0?32:0);
        if(controlKey!=key && !pressed){
            controlKey=key;
            if(glass.getParent()!=root){root.removeAllViews();root.setBackgroundColor(clockTheme.bg);root.addView(glass,-1,-1);}
            else if(root.getChildCount()>1)root.removeViews(1,root.getChildCount()-1);
            if(e.headerVisible())toolbar();
            if(showDock)timerControls();
        }
        glass.invalidate();handler.postDelayed(tick,e.get(DELAY));
    }
    private void toolbar(){
        float size=e.toolSize(),x=e.toolLeft();
        icon(Glyph.SMALLER,"缩小翻页数字，当前 "+e.fontPercent+"%",x,SMALLER);
        icon(Glyph.LARGER,"放大翻页数字，当前 "+e.fontPercent+"%",x+size,LARGER);
        icon(Glyph.HISTORY,"计时记录",x+size*2,HISTORY);
        icon(Glyph.COLORS,"更换背景",x+size*3,THEMES);
        icon(e.dockVisible()?10:11,e.dockVisible()?"隐藏计时栏":"显示计时栏",x+4*size,DOCK);
        icon(Glyph.ROTATE,e.w>=e.h?"切换为竖屏":"切换为横屏",x+5*size,ROTATE);
        icon(Glyph.EXPAND,"收起右上角工具栏",x+6*size,TAP);
    }
    private void timerControls(){
        boolean active=e.n(MODE)>0,paused=e.n(MODE)==2;
        button(Glyph.FLAG,active?"重新记录":"记录时刻",START,0,!active,true);
        button(paused?9:8,paused?"继续计时":"暂停计时",PAUSE,1,paused,active);
        button(Glyph.WATCH,"记录本次时差",MARK,2,active&&!paused,active&&!paused);
        if(e.n(COUNT)>0){View v=new View(this);v.setContentDescription("查看分段记录");bind(v,HISTORY);place(v,(e.w-e.dim(9))/2,e.dim(11),e.dim(16),e.dim(17));}
    }
    private void button(int glyph,String name,int action,int index,boolean selected,boolean enabled){
        float side=e.dim(12);int bg=selected?theme.accent:ink(.16f);
        if(album.active())bg=selected?0xdfffffff:0x38000000;
        ImageView b=image(glyph,name,side,album.active()?(selected?0xff172029:Color.WHITE):(selected?contrast(bg):theme.text),action);
        ripple(b,bg,side/2);b.setEnabled(enabled);if(!enabled)b.setAlpha(.42f);
        place(b,e.dim(14)+index*(side+e.dim(13)),e.dim(15),side,side);
    }
    private ImageView image(int glyph,String name,float size,int color,int action){
        ImageView b=new ImageView(this);b.setContentDescription(name);int pad=dp(size*.27f);
        b.setPadding(pad,pad,pad,pad);b.setScaleType(ImageView.ScaleType.FIT_XY);b.setImageDrawable(new Glyph(glyph,color,dp(size)-pad*2));bind(b,action);return b;
    }
    private void icon(int glyph,String name,float x,int action){
        boolean home=e.n(PAGE)==0;
        float side=home?e.toolSize():e.dim(3);boolean on=action==DOCK&&e.dockVisible();
        int color=album.active()&&e.n(PAGE)==0?(on?0xffbcf4ff:Color.WHITE):(on?theme.accent:ink(.86f));
        ImageView b=image(glyph,name,side,color,action);
        if((action==SMALLER&&e.fontPercent<=60)||(action==LARGER&&e.fontPercent>=130)){b.setAlpha(.36f);b.setEnabled(false);}
        ripple(b,0,side*.5f);place(b,x,home?e.toolY():e.dim(4),side,side);
    }
    private void bind(View v,final int action){
        final long[] contact=new long[2];
        v.setOnTouchListener(new View.OnTouchListener(){public boolean onTouch(View b,MotionEvent event){
            int id=event.getActionMasked();
            if(id==MotionEvent.ACTION_DOWN){pressed=true;long lag=Math.max(0,SystemClock.uptimeMillis()-event.getEventTime());contact[0]=SystemClock.elapsedRealtime()-lag;contact[1]=System.currentTimeMillis()-lag;}
            else if(id==MotionEvent.ACTION_UP||id==MotionEvent.ACTION_CANCEL){pressed=false;if(id==MotionEvent.ACTION_CANCEL)contact[1]=0;}
            return false;
        }});
        v.setOnClickListener(new View.OnClickListener(){public void onClick(View b){
            if(action>=START&&action<=PAUSE&&contact[1]!=0)dispatch(action,contact[0],contact[1]);else act(action);contact[1]=0;
        }});v.setFocusable(true);
    }
    private TextView label(String text,float size,int color){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(TypedValue.COMPLEX_UNIT_DIP,size*scale);v.setTextColor(color);
        v.setGravity(Gravity.CENTER);v.setIncludeFontPadding(false);v.setSingleLine(true);v.setPadding(0,0,0,0);return v;
    }
    private GradientDrawable shape(int color,float radius){GradientDrawable bg=new GradientDrawable();bg.setColor(color);bg.setCornerRadius(dp(radius));return bg;}
    private void ripple(View v,int color,float radius){v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x378c9ba9),shape(color,radius),shape(Color.WHITE,radius)));}
    private void place(View v,float x,float y,float w,float h){
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(Math.max(1,dp(w)),Math.max(1,dp(h)));lp.leftMargin=dp(x);lp.topMargin=dp(y);root.addView(v,lp);
    }
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER);return l;}
    private void weight(LinearLayout row,View v,float factor){row.addView(v,new LinearLayout.LayoutParams(0,-1,factor));}
    private void add(LinearLayout box,View item,float height){box.addView(item,new LinearLayout.LayoutParams(-1,dp(height*scale)));}
    private void panel(){
        int page=e.n(PAGE);float bar=e.dim(3)+e.dim(4),edge=Math.min(e.w*.04f,34*scale);
        icon(Glyph.BACK,"返回",edge*.5f,BACK);
        place(label(page==1?"计时记录":page==2?"选择主题":page==4?"背景壁纸":"自定背景",17,theme.text),e.w/2-70*scale,e.dim(4),140*scale,e.dim(3));
        if(page==4){
            TextView done=label("完成",15,theme.accent);bind(done,HOME);ripple(done,0,18);
            place(done,e.w-edge*.5f-60*scale,e.dim(4),60*scale,e.dim(3));
        }
        if(page==1 && (e.n(MODE)!=0||e.n(ROWS)>0)){
            TextView clear=label("清空",15,theme.accent);bind(clear,ERASE);ripple(clear,0,18);place(clear,e.w-edge*.5f-60*scale,e.dim(4),60*scale,e.dim(3));
        }
        float w=Math.min(e.w-edge*2,(page==3?490:840)*scale);
        ScrollView scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(0,dp(12),0,dp(32));
        scroll.addView(content,new ScrollView.LayoutParams(-1,-2));place(scroll,(e.w-w)/2,bar,w,e.h-bar);
        if(page==1)history(content,w);else if(page==2)colors(content,w);else if(page==4)photos(content,w);else custom(content);
    }
    private void history(LinearLayout box,float width){
        if(e.n(ROWS)==0){
            add(box,label(e.n(MODE)>0?"起点  "+e.date(e.get(START_TIME)):"还没有计时记录",16,theme.text),84);
            add(box,label("旗帜设起点，中间暂停或继续，秒表记录时差",13,ink(.72f)),36);return;
        }
        float sz=Math.min(15,width/(25*scale));LinearLayout head=row();
        weight(head,label("按下时刻",13,ink(.7f)),1.14f);weight(head,label("分段用时",13,ink(.7f)),1);weight(head,label("累计时差",13,ink(.7f)),1);add(box,head,42);
        long prev=-1;
        for(int i=0;i<e.n(ROWS);i++){
            int p=12+5*i;String start=e.date(e.get(p)),end=e.date(e.get(p+1));
            if(e.get(p)!=prev){TextView title=label("起点    "+start,13,ink(.8f));title.setBackground(shape(fill(.09f),10));add(box,title,36);prev=e.get(p);}
            LinearLayout line=row();boolean same=start.substring(0,10).equals(end.substring(0,10));
            TextView v=label("",sz*.93f,theme.text);v.setSingleLine(false);
            v.setText("第 "+e.get(p+4)+" 次\n"+(same?"":end.substring(0,10)+"\n")+end.substring(11));
            weight(line,v,1.14f);weight(line,label("+"+duration(e.get(p+2)),sz*.91f,ink(.76f)),1);weight(line,label(duration(e.get(p+3)),sz,theme.accent),1);add(box,line,same?56:72);
        }
        add(box,label("仅保存在本机 · 保留最近 300 条",12,ink(.62f)),46);
    }
    private String intervalName(){
        int t=album.seconds;
        return t%3600==0?t/3600+" 小时":t%60==0?t/60+" 分钟":t+" 秒";
    }
    private void choosePhotos(){
        if(album.importing)return;
        if(album.size()>=Album.MAX){message("已满 30 张，请先点缩略图移除壁纸");return;}
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{startActivityForResult(intent,PHOTO_SELECT);}catch(ActivityNotFoundException ex){
            try{intent.setAction(Intent.ACTION_GET_CONTENT);startActivityForResult(intent,PHOTO_SELECT);}catch(ActivityNotFoundException ignored){message("未找到系统选图器");}
        }
    }
    private void message(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
    @Override protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(code!=PHOTO_SELECT)return;
        if(result!=RESULT_OK||data==null)return;
        LinkedHashSet<android.net.Uri> chosenUris=new LinkedHashSet<android.net.Uri>();
        ClipData clip=data.getClipData();
        if(clip!=null)for(int i=0;i<clip.getItemCount();i++)chosenUris.add(clip.getItemAt(i).getUri());
        chosenUris.add(data.getData());chosenUris.remove(null);
        if(chosenUris.isEmpty()){message("没有可用的图片");return;}
        album.load(new ArrayList<android.net.Uri>(chosenUris),new Album.Result(){public void done(int imported,int skipped){
            message(imported==0?"无法导入，请换一张本地图片":"已添加 "+imported+" 张壁纸"+(skipped>0?"，跳过 "+skipped+" 张":""));
            if(e.n(PAGE)==4)act(WALLPAPERS);else if(e.n(PAGE)==2)act(THEMES);else if(running)frame(TICK);
        }});
        act(WALLPAPERS);
    }
    private void editInterval(){
        final EditText amount=new EditText(this);amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);amount.setSingleLine(true);
        amount.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(5)});
        final Spinner unit=new Spinner(this);String[] units={"秒","分钟","小时"};
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,units);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);unit.setAdapter(adapter);
        int id=album.seconds%3600==0?2:album.seconds%60==0?1:0;
        final int[] factor={1,60,3600};unit.setSelection(id);amount.setText(String.valueOf(album.seconds/factor[id]));amount.selectAll();
        LinearLayout input=row();input.setPadding(dp(22),0,dp(22),0);
        input.addView(amount,new LinearLayout.LayoutParams(0,dp(56),1));input.addView(unit,new LinearLayout.LayoutParams(dp(106),dp(56)));
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle("轮播间隔").setMessage("每张壁纸的显示时长：1 秒至 24 小时").setView(input).setNegativeButton("取消",null).setPositiveButton("保存",null).create();
        dialog.show();dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            int seconds=0;try{seconds=Integer.parseInt(amount.getText().toString())*factor[unit.getSelectedItemPosition()];}catch(NumberFormatException ignored){}
            if(seconds<1||seconds>86400){amount.setError("请设置 1 秒至 24 小时");return;}
            album.interval(seconds);dialog.dismiss();act(WALLPAPERS);
        }});
    }
    private void photoMenu(final int index){
        if(album.importing)return;
        new AlertDialog.Builder(this).setTitle("壁纸 "+(index+1)).setItems(new String[]{"从这张开始显示","从轮播列表移除（保留相册原图）"},new DialogInterface.OnClickListener(){
            public void onClick(DialogInterface dialog,int which){
                if(which==0){album.first(index);act(HOME);}else{album.remove(index);act(WALLPAPERS);}
            }
        }).show();
    }
    private TextView photoAction(String name,int action,boolean primary){
        TextView v=label(name,15,primary?contrast(theme.accent):theme.text);ripple(v,primary?theme.accent:fill(.12f),15);bind(v,action);return v;
    }
    private void photos(LinearLayout box,float w){
        album.resetPreviews();int n=album.size();
        LinearLayout actions=row();add(box,actions,48);
        TextView choose=photoAction(album.importing?"正在导入…":"添加壁纸（可多选）",PICK,true);choose.setEnabled(!album.importing);weight(actions,choose,1.5f);
        if(n>0){actions.addView(new View(this),dp(10*scale),1);weight(actions,photoAction(album.active()?"关闭壁纸":"启用壁纸",SWITCH,false),1);}
        add(box,new View(this),10);add(box,photoAction("轮播间隔      "+intervalName()+"    ›",DURATION,false),48);
        add(box,new View(this),8);
        LinearLayout effect=row();add(box,effect,50);
        final TextView strength=label("玻璃雾度  "+prefs.getInt("mist",48)+"%",14,theme.text);
        effect.addView(strength,dp(114*scale),-1);
        final SeekBar mist=new SeekBar(this);mist.setMax(100);mist.setProgress(prefs.getInt("mist",48));
        mist.setContentDescription("玻璃雾度，向左更通透，向右更朦胧");
        mist.setThumbTintList(ColorStateList.valueOf(theme.accent));mist.setProgressTintList(ColorStateList.valueOf(theme.accent));weight(effect,mist,1);
        mist.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int level,boolean user){
                strength.setText("玻璃雾度  "+level+"%");
                if(user){prefs.edit().putInt("mist",level).apply();glass=null;}
            }
        });
        if(n==0){
            add(box,label("选一张固定显示，多张按顺序轮播",15,theme.text),62);
            add(box,label("最多 30 张 · 只更换时钟背景",13,ink(.72f)),26);return;
        }
        String state=album.active()?(n==1?"固定显示":"顺序轮播"):"已关闭";
        add(box,label(state+"   ·   "+n+" 张   ·   点图片可设为首张或移除",Math.min(13,w/(24*scale)),ink(.8f)),46);
        int cols=w/scale>620?4:w/scale>430?3:2;
        float h=(w/scale-10*(cols-1))/cols*.62f;
        for(int i=0;i<n;i+=cols){
            LinearLayout strip=row();add(box,strip,h);
            for(int j=0;j<cols;j++){
                final int index=i+j;if(j!=0)strip.addView(new View(this),dp(10*scale),1);
                if(index>=n){weight(strip,new View(this),1);continue;}
                FrameLayout tile=new FrameLayout(this);tile.setBackground(shape(fill(.12f),14*scale));tile.setClipToOutline(true);
                ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);tile.addView(image,-1,-1);album.thumbnail(image,index);
                TextView badge=label(String.valueOf(index+1),12,Color.WHITE);badge.setBackground(shape(0xa0000000,16*scale));
                FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(28*scale),dp(26*scale));lp.leftMargin=lp.topMargin=dp(7*scale);tile.addView(badge,lp);
                tile.setContentDescription("管理壁纸 "+(index+1));tile.setOnClickListener(new View.OnClickListener(){public void onClick(View v){photoMenu(index);}});weight(strip,tile,1);
            }
            add(box,new View(this),10);
        }
    }
    private void colors(LinearLayout box,float w){
        String summary=album.active()?(album.size()==1?"单张":"轮播 "+album.size()+" 张"):"选择图片";
        add(box,photoAction("背景壁纸      "+summary+"    ›",WALLPAPERS,true),50);add(box,new View(this),10);
        TextView picker=label("自定背景颜色",15,theme.text);ripple(picker,fill(.12f),15);bind(picker,CUSTOM);add(box,picker,48);
        if(album.active())add(box,label("选择配色将暂时关闭壁纸，已选图片会保留",13,ink(.72f)),36);
        paletteGroup(box,w,"三色系列",10,Palette.all.length);
        paletteGroup(box,w,"基础配色",0,10);
    }
    private void paletteGroup(LinearLayout box,float w,String title,int start,int end){
        TextView section=label(title,15,theme.text);section.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);add(box,new View(this),12);add(box,section,30);
        int columns=w/scale>600?3:2;
        float height=Math.min(134,Math.max(103,w/scale/columns*.57f));
        for(int i=start;i<end;i+=columns){
            add(box,new View(this),12); LinearLayout line=row();add(box,line,height);
            for(int j=0;j<columns;j++){
                if(j>0)line.addView(new View(this),dp(11*scale),1);
                if(i+j>=end){weight(line,new View(this),1);continue;}
                final Palette t=Palette.all[i+j];boolean selected=chosen==i+j;
                LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);
                GradientDrawable bg=shape(t.bg,16*scale);bg.setStroke(dp(selected?2:1),selected?theme.accent:ink(.2f));card.setBackground(bg);
                LinearLayout example=row();int side=dp((height-40)*scale*.78f);
                for(int k=0;k<2;k++){
                    FrameLayout sample=new FrameLayout(this);sample.setBackground(shape(t.face,8*scale));
                    sample.addView(label(k==0?"07":"17",side/density/scale*.55f,t.digits),-1,-1);
                    View seam=new View(this);seam.setBackgroundColor(0x27000000);sample.addView(seam,new FrameLayout.LayoutParams(-1,Math.max(1,dp(.6f)),Gravity.CENTER));
                    if(k!=0)example.addView(new View(this),dp(5*scale),1);example.addView(sample,side,side);
                }
                add(card,example,height-38);
                LinearLayout caption=row();caption.addView(label(t.name+(selected?"  ✓":""),14,t.text));
                if(t.trio()){
                    for(int color:new int[]{t.bg,t.face,t.third()}){
                        View dot=new View(this);GradientDrawable fill=shape(color,10);fill.setStroke(Math.max(1,dp(.6f)),0x80ffffff);dot.setBackground(fill);
                        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(10*scale),dp(10*scale));lp.leftMargin=dp((color==t.bg?8:3)*scale);caption.addView(dot,lp);
                    }
                }
                add(card,caption,29);
                card.setContentDescription(t.name+(selected?"，已选":""));bind(card,100+i+j);weight(line,card,1);
            }
        }
    }
    private void custom(LinearLayout box){
        final TextView sample=label("",21,theme.text);add(box,sample,96);
        final SeekBar[] bars=new SeekBar[3];
        for(int i=0;i<3;i++){
            LinearLayout line=row();add(box,line,64);String name=new String[]{"红","绿","蓝"}[i];
            line.addView(label(name,15,theme.text),dp(40*scale),-1);
            bars[i]=new SeekBar(this);bars[i].setMax(255);bars[i].setProgress((custom>>(16-8*i))&255);bars[i].setContentDescription(name);
            bars[i].setProgressTintList(ColorStateList.valueOf(theme.accent));bars[i].setThumbTintList(ColorStateList.valueOf(theme.accent));weight(line,bars[i],1);
        }
        SeekBar.OnSeekBarChangeListener change=new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){} public void onStopTrackingTouch(SeekBar b){}
            public void onProgressChanged(SeekBar b,int v,boolean user){
                custom=Color.rgb(bars[0].getProgress(),bars[1].getProgress(),bars[2].getProgress());
                sample.setText(String.format(Locale.US,"#%06X",custom&0xffffff));sample.setTextColor(contrast(custom));
                GradientDrawable col=shape(custom,16*scale);col.setStroke(dp(1),ink(.25f));sample.setBackground(col);
            }
        };
        for(SeekBar b:bars)b.setOnSeekBarChangeListener(change);change.onProgressChanged(null,0,false);
        TextView ok=label("使用此颜色",16,contrast(theme.accent));ripple(ok,theme.accent,26*scale);bind(ok,APPLY);add(box,ok,52);
    }
}
