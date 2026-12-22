package cn.shike.flipmoment;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import static cn.shike.flipmoment.Engine.*;

/** Android Canvas backend for the Rust frame. Geometry is expressed in dp. */
final class Glass extends View {
    final Engine e;
    final Palette theme;
    final float d;
    final Typeface rounded;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    final RectF rect=new RectF();
    final Bitmap normal,blur;
    final BitmapShader frosted;
    private Bitmap photo,previous;
    private BitmapShader photoBlur,photoSource,veil;
    private final Bitmap contrastMap=Bitmap.createBitmap(128,96,Bitmap.Config.ARGB_8888);
    private final int mist;
    private int fade=255;
    private final Matrix surface=new Matrix();
    private final Shader gloss=new LinearGradient(0,0,.72f,1,new int[]{0x1cffffff,0x04ffffff,0x00000000,0x0c000000},new float[]{0,.31f,.6f,1},Shader.TileMode.CLAMP);
    private final Shader rim=new LinearGradient(0,0,1,1,new int[]{0xc5ffffff,0x39ffffff,0x18ffffff,0x36ffffff,0x97ffffff},new float[]{0,.22f,.52f,.78f,1},Shader.TileMode.CLAMP);
    private final Bitmap grid=Bitmap.createBitmap(128,96,Bitmap.Config.ARGB_8888);
    private final int[] samples=new int[128*96];
    private final RectF cover=new RectF();
    private long transition;
    final String[] pairs=new String[60];
    final boolean light,trio;
    final Matrix matrix=new Matrix();
    final float[] src=new float[8],dst=new float[8];
    Shader sheen,edge;
    String start="",result="";
    long lastStart=-1,lastResult=-1;
    Glass(Context context,Engine state,Palette t,Typeface font,int level){
        super(context);e=state;theme=t;rounded=font;mist=Math.max(0,Math.min(100,level));d=getResources().getDisplayMetrics().density;
        light=Palette.light(t.bg);trio=t.trio();p.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<60;i++)pairs[i]=two(i);
        e.backdrop(t.bg,t.accent,light);
        normal=bitmap(0);blur=bitmap(2);frosted=new BitmapShader(blur,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        setContentDescription("翻页时钟，点按显示或隐藏操作按钮");
    }
    private Bitmap bitmap(int n){
        int[] colors=new int[128*96];e.data.position(12800+n*colors.length*4);e.data.asIntBuffer().get(colors);
        return Bitmap.createBitmap(colors,128,96,Bitmap.Config.ARGB_8888);
    }
    void wallpaper(Bitmap next){
        if(next==photo)return;
        previous=next==null?null:photo;photo=next;transition=android.os.SystemClock.uptimeMillis();
        updateBlur(getWidth()/d,getHeight()/d);invalidate();
    }
    private void fit(Bitmap image,float w,float h){
        float factor=Math.max(w/image.getWidth(),h/image.getHeight());
        float x=(w-image.getWidth()*factor)*.5f,y=(h-image.getHeight()*factor)*.5f;
        cover.set(x,y,w-x,h-y);
    }
    private void updateBlur(float w,float h){
        photoBlur=null;photoSource=null;if(photo==null||w<=0||h<=0)return;
        fit(photo,w,h);
        photoSource=new BitmapShader(photo,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        matrix.setScale(cover.width()/photo.getWidth(),cover.height()/photo.getHeight());
        matrix.postTranslate(cover.left,cover.top);photoSource.setLocalMatrix(matrix);
        Canvas target=new Canvas(grid);target.scale(128/w,96/h);
        p.setColor(Color.WHITE);p.setShader(null);target.drawBitmap(photo,null,cover,p);
        grid.getPixels(samples,0,128,0,0,128,96);e.blurPhoto(samples,mist);
        grid.setPixels(samples,0,128,0,0,128,96);
        photoBlur=new BitmapShader(grid,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        matrix.setScale(w/128,h/96);photoBlur.setLocalMatrix(matrix);
        // Dim only the bright parts of the glass; keep the wallpaper hue intact.
        for(int i=0;i<samples.length;i++){
            int pixel=samples[i];int l=(Color.red(pixel)*54+Color.green(pixel)*183+Color.blue(pixel)*19)>>8;
            int shade=14+mist/4+Math.max(0,l-100)*77/155;
            samples[i]=(shade<<24)|0x03080d;
        }
        contrastMap.setPixels(samples,0,128,0,0,128,96);
        veil=new BitmapShader(contrastMap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);veil.setLocalMatrix(matrix);
    }
    private void background(Canvas c){
        p.setColor(Color.WHITE);
        if(photo==null){
            if(theme==Palette.all[0]||trio)c.drawColor(theme.bg);
            else{rect.set(0,0,e.w,e.h);c.drawBitmap(normal,null,rect,p);}
            return;
        }
        float t=Math.min(1f,(android.os.SystemClock.uptimeMillis()-transition)/420f);
        fade=255;
        if(previous!=null&&t<1){
            fit(previous,e.w,e.h);c.drawBitmap(previous,null,cover,p);
            fade=Math.round(255*t*t*(3-2*t));p.setAlpha(fade);postInvalidateOnAnimation();
        }else previous=null;
        fit(photo,e.w,e.h);c.drawBitmap(photo,null,cover,p);p.setAlpha(255);
    }
    protected void onSizeChanged(int w,int h,int oldW,int oldH){
        float width=w/d,height=h/d;updateBlur(width,height);matrix.setScale(width/128,height/96);frosted.setLocalMatrix(matrix);
        sheen=new LinearGradient(0,0,width*.34f,height*.82f,new int[]{0x29ffffff,0x0affffff,0x01ffffff,0x0cffffff},null,Shader.TileMode.CLAMP);
        edge=new LinearGradient(0,0,width*.4f,height*.82f,new int[]{0x84ffffff,0x34ffffff,0x14ffffff,0x44ffffff},null,Shader.TileMode.CLAMP);
    }
    private int alpha(int color,int a){return (color&0xffffff)|(a<<24);}
    private void crystal(Canvas c,RectF area,float radius,boolean dock){
        // Keep the original sharp image visible under the aligned soft layer.
        p.setColor(Color.WHITE);p.setAlpha(mist*fade/100);p.setShader(photoBlur);
        c.drawRoundRect(area,radius,radius,p);p.setAlpha(255);
        p.setShader(veil);c.drawRoundRect(area,radius,radius,p);p.setShader(null);
        if(dock){p.setColor(0x26030a10);c.drawRoundRect(area,radius,radius,p);}
        surface.setScale(area.width(),area.height());surface.postTranslate(area.left,area.top);
        gloss.setLocalMatrix(surface);rim.setLocalMatrix(surface);
        p.setColor(Color.WHITE);p.setShader(gloss);c.drawRoundRect(area,radius,radius,p);
        p.setShader(rim);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(.65f,1.3f/d));
        c.drawRoundRect(area,radius,radius,p);p.setStyle(Paint.Style.FILL);p.setShader(null);
    }
    private void pane(Canvas c,RectF area,float radius,boolean dock){
        if(photoBlur!=null){crystal(c,area,radius,dock);return;}
        if(theme==Palette.all[0]||trio){
            p.setShader(null);p.setColor(dock?(trio?Palette.mix(theme.bg,theme.face,.16f):0xff202020):theme.face);
            c.drawRoundRect(area,radius,radius,p);return;
        }
        p.setColor(Color.WHITE);p.setShader(frosted);c.drawRoundRect(area,radius,radius,p);p.setShader(null);
        int tint=dock?alpha(theme.bg,light?118:78):alpha(theme.face,light?200:157);
        p.setColor(tint);c.drawRoundRect(area,radius,radius,p);
        p.setColor(Color.WHITE);p.setShader(sheen);c.drawRoundRect(area,radius,radius,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.85f);p.setShader(edge);c.drawRoundRect(area,radius,radius,p);
        p.setShader(null);p.setStyle(Paint.Style.FILL);
    }
    private void text(Canvas c,String msg,float x,float y,float size,float max,int color,Typeface type){
        if(max<=0||msg.isEmpty())return;
        p.setTypeface(type);p.setColor(photoBlur==null?color:alpha(Color.WHITE,Math.max(229,Color.alpha(color))));p.setTextSize(size);
        float width=p.measureText(msg);if(width>max)p.setTextSize(size*max/width);
        if(photoBlur!=null)p.setShadowLayer(3f,0,1,0xaa000000);
        c.drawText(msg,x,y-(p.ascent()+p.descent())*.5f,p);p.clearShadowLayer();
    }
    private void half(Canvas c,int value,boolean upper,float center,float mid,float w,float h,float radius,int shade,boolean page){
        c.save();c.clipRect(rect.left,upper?rect.top:mid,rect.right,upper?mid:rect.bottom);
        if(page){
            // Repaint the moving leaf with the aligned photo so the next digit cannot bleed through it.
            if(photoBlur!=null){p.setColor(Color.WHITE);p.setShader(photoSource);c.drawRoundRect(rect,radius,radius,p);p.setShader(null);}
            pane(c,rect,radius,false);
        }
        p.setColor(photoBlur==null?theme.digits:0xfcffffff);
        if(photoBlur!=null)p.setShadowLayer(Math.max(3,p.getTextSize()*.055f),0,p.getTextSize()*.015f,0x88000000);
        c.drawText(pairs[value],center,mid+p.getTextSize()*.35f,p);p.clearShadowLayer();
        if(shade!=0){p.setColor(shade<<24);c.drawRoundRect(rect,radius,radius,p);}
        c.restore();
    }
    private void tile(Canvas c,int index,int old,int now,float phase){
        float w=e.dim(5),h=e.dim(6),left=e.dim(7)+(w+e.dim(2))*index,top=e.dim(8);
        float mid=top+h*.5f,center=left+w*.5f,radius=Math.min(w,h)*.112f;
        rect.set(left,top,left+w,top+h);pane(c,rect,radius,false);
        p.setTypeface(rounded);p.setTextSize(e.digitSize());
        p.setTextScaleX(Math.min(1f,w*.79f/p.getTextSize()));
        boolean changing=phase<1 && old!=now;
        half(c,now,true,center,mid,w,h,radius,changing?(int)(Math.max(0,1-phase*2)*55)+6:6,false);
        half(c,changing?old:now,false,center,mid,w,h,radius,changing?(int)(Math.max(0,phase*2-1)*48):0,false);
        if(changing){
            boolean up=phase<.5f;float factor=Math.abs(1-2*phase),spread=w*.032f*(1-factor);
            float end=up?top:top+h,far=mid+(end-mid)*factor;
            if(factor>.009f){
                src[0]=dst[0]=src[6]=left;src[2]=dst[2]=src[4]=left+w;
                src[1]=dst[1]=src[3]=dst[3]=mid;src[5]=src[7]=end;
                dst[4]=left+w+spread;dst[6]=left-spread;dst[5]=dst[7]=far;
                matrix.setPolyToPoly(src,0,dst,0,4);c.save();c.concat(matrix);
                half(c,up?old:now,up,center,mid,w,h,radius,(int)((1-factor)*86),true);c.restore();
            }
        }
        p.setTextScaleX(1f);
        p.setColor(photoBlur==null?0x48000000:0x27000000);c.drawRect(left,mid-Math.max(.55f,w*.002f),left+w,mid,p);
        p.setColor(photoBlur==null?0x38ffffff:0x2bffffff);c.drawRect(left,mid,left+w,mid+.55f,p);
    }
    private void dock(Canvas c){
        float s=e.dim(0),width=e.dim(9),height=e.dim(10),x=(e.w-width)/2,y=e.dim(11),tw=e.dim(16),th=e.dim(17);
        float radius=Math.min(height/2,30*s);
        rect.set(x,y,x+width,y+height);pane(c,rect,radius,true);
        if(e.n(MODE)==0)return;
        if(e.get(START_TIME)!=lastStart){lastStart=e.get(START_TIME);start=e.date(lastStart).substring(11);lastResult=-1;}
        float center=x+tw/2;boolean has=e.n(COUNT)>0,paused=e.n(MODE)==2;
        float row=y+th/2-(has?10*s:0);float unit=Math.min(s,tw/318f);
        text(c,"起点  "+start,center-tw*.236f,row,14*unit,tw*.43f,alpha(theme.text,202),Typeface.DEFAULT);
        p.setColor(alpha(theme.text,68));c.drawRect(center-.5f,row-7*unit,center+.5f,row+7*unit,p);
        text(c,paused?"暂停":"已过",center+tw*.092f,row,13*unit,tw*.12f,theme.text,Typeface.DEFAULT);
        text(c,duration(e.get(LIVE)),center+tw*.305f,row,19*unit,tw*.31f,trio?theme.text:theme.accent,rounded);
        if(has){
            if(lastResult!=e.get(COUNT)){
                lastResult=e.get(COUNT);result="第 "+lastResult+" 次     时差  "+duration(e.get(15))+"     分段  +"+duration(e.get(14));
            }
            text(c,result,center,row+23*s,13.5f*s,tw*.91f,theme.text,Typeface.DEFAULT);
        }
    }
    private void dailyCard(Canvas c){
        e.updateHeading();float x=e.dim(1),y=e.dim(4),h=e.dim(3),w=e.headingWidth();
        float inset=Math.min(h*.27f,w*.07f),max=w-2*inset;
        rect.set(x,y+1,x+w,y+h-1);pane(c,rect,h*.32f,true);
        p.setTextAlign(Paint.Align.LEFT);
        p.setTypeface(Typeface.DEFAULT);p.setTextSize(h*.24f);
        boolean wrap=p.measureText(e.daily)>max*1.10f;
        text(c,e.heading,x+inset,y+h*(wrap?.226f:.31f),h*(wrap?.255f:.295f),max,theme.text,Typeface.DEFAULT);
        if(wrap){
            int cut=e.daily.offsetByCodePoints(0,e.daily.codePointCount(0,e.daily.length())/2);
            text(c,e.daily.substring(0,cut),x+inset,y+h*.52f,h*.218f,max,alpha(theme.text,216),Typeface.DEFAULT);
            text(c,e.daily.substring(cut),x+inset,y+h*.793f,h*.218f,max,alpha(theme.text,216),Typeface.DEFAULT);
        }else text(c,e.daily,x+inset,y+h*.713f,h*.255f,max,alpha(theme.text,216),Typeface.DEFAULT);
        p.setTextAlign(Paint.Align.CENTER);
    }
    protected void onDraw(Canvas c){
        c.save();c.scale(d,d);background(c);
        if(e.headerVisible())dailyCard(c);
        if(photo!=null&&e.headerVisible()){
            float side=e.toolSize(),right=e.w-e.dim(1)*.64f;
            rect.set(e.toolLeft(),e.toolY()+side*.08f,right,e.toolY()+side*.92f);
            pane(c,rect,side*.42f,true);
        }
        int a=(int)(Math.max(0,e.get(PREV))%86400),b=(int)(e.get(TIME)%86400);
        float t=e.n(PHASE)/10000f;
        tile(c,0,a/3600,b/3600,t);tile(c,1,a/60%60,b/60%60,t);tile(c,2,a%60,b%60,t);
        if(e.dockVisible())dock(c);
        c.restore();
    }
}
