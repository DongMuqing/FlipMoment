package cn.shike.flipmoment;

import android.graphics.*;
import android.graphics.drawable.Drawable;

final class Glyph extends Drawable {
    static final int FLAG=1, WATCH=2, HISTORY=3, COLORS=4, EXPAND=5, BACK=6, ROTATE=7, SMALLER=12, LARGER=13;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    final int id;
    Glyph(int type,int color,int side){
        id=type;setBounds(0,0,side,side);p.setColor(color);p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
    }
    public void draw(Canvas c){
        c.save();Rect b=getBounds();c.translate(b.left,b.top); c.scale(b.width()/24f,b.height()/24f);
        Path a=new Path();
        switch(id){
            case SMALLER:case LARGER:
                c.drawLine(4,12,20,12,p);if(id==LARGER)c.drawLine(12,4,12,20,p);break;
            case FLAG:
                a.moveTo(5,21);a.lineTo(5,4);a.cubicTo(11,0,13,8,20,4);a.lineTo(20,14);a.cubicTo(13,18,11,10,5,14);break;
            case WATCH:
                c.drawCircle(12,13.5f,8,p);c.drawLine(10,2,14,2,p);c.drawLine(18,7.5f,20,5.5f,p);c.drawLine(12,13.5f,15.5f,10,p);break;
            case HISTORY:
                c.drawArc(new RectF(3,3,21,21),206,304,false,p);a.moveTo(3,4);a.lineTo(3,9);a.lineTo(8,9);a.moveTo(12,7.5f);a.lineTo(12,12.5f);a.lineTo(15.5f,14.5f);break;
            case COLORS:
                a.moveTo(12,21.5f);a.cubicTo(-1,21.5f,-1,2.5f,12,2.5f);a.cubicTo(22,2.5f,25,15,18,15);a.lineTo(15.5f,15);a.cubicTo(11,15,18,21.5f,12,21.5f);
                p.setStyle(Paint.Style.FILL);c.drawCircle(7,12,1.4f,p);c.drawCircle(10,7.8f,1.4f,p);c.drawCircle(15.5f,8.2f,1.4f,p);p.setStyle(Paint.Style.STROKE);break;
            case ROTATE:
                c.save();c.rotate(-38,12,12);c.drawRoundRect(new RectF(7,4,17,20),1.8f,1.8f,p);c.drawLine(11,17,13,17,p);c.restore();
                c.drawArc(new RectF(2,2,22,22),-86,72,false,p);a.moveTo(18,8);a.lineTo(22,10);a.lineTo(23,6);
                c.drawArc(new RectF(2,2,22,22),94,72,false,p);a.moveTo(6,16);a.lineTo(2,14);a.lineTo(1,18);break;
            case 8: // pause
                p.setStrokeWidth(3.4f);c.drawLine(8,5,8,19,p);c.drawLine(16,5,16,19,p);p.setStrokeWidth(1.8f);break;
            case 9: // resume
                a.moveTo(6,4);a.quadTo(6,2,8,3.2f);a.lineTo(21,11);a.quadTo(22.5f,12,21,13);a.lineTo(8,20.8f);a.quadTo(6,22,6,20);a.close();
                p.setStyle(Paint.Style.FILL);c.drawPath(a,p);c.restore();return;
            case 10:case 11: // open eye = timer shown, crossed eye = timer hidden
                a.moveTo(1.5f,12);a.cubicTo(7,2,17,2,22.5f,12);
                a.cubicTo(17,22,7,22,1.5f,12);a.close();
                c.drawCircle(12,12,3.3f,p);
                if(id==11)c.drawLine(3.5f,3.5f,20.5f,20.5f,p);
                break;
            case EXPAND:
                for(int i=0;i<4;i++){c.drawLine(4,9,4,4,p);c.drawLine(4,4,9,4,p);c.rotate(90,12,12);}break;
            case BACK:
                a.moveTo(10,5);a.lineTo(3,12);a.lineTo(10,19);a.moveTo(3,12);a.lineTo(21,12);break;
        }
        c.drawPath(a,p);c.restore();
    }
    public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
}
