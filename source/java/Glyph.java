package com.wrakeeb.tftrack;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class Glyph extends Drawable {
    enum Mark { CAMERA, PHONE, CLOCK, PLUS, CALENDAR, NOTE, PERSON, PAUSE, PLAY, BELL,  ACTIVITY, APPS, SYSTEM, DISABLED, SEARCH, CLOSE, REFRESH, BATTERY, CHEVRON,
        BACK, PRESET, SELECT, CHECK, SQUARE, MORE, LINK, STOP, SLIDERS, RESTORE, TRASH, OPEN, PALETTE, SETTINGS, INFO, MOON, COPY, TROPHY, DISCORD, STAR, SAVED, EDIT, LIST, CARDS, TEAM, SHARE, CLOUD, GITHUB, TWITCH, VIDEO }

    private final Mark mark;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    Glyph(Mark mark, int color) {
        this.mark = mark;
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        canvas.save();
        canvas.translate(bounds.left, bounds.top);
        canvas.scale(bounds.width()/24f, bounds.height()/24f);
        switch (mark) {
            case TWITCH:
                line(canvas,3,2,22,2,22,14,16,20,11,20,7,23,7,20,3,20,3,2);
                line(canvas,11,7,11,12);line(canvas,16,7,16,12);break;
            case VIDEO:
                box(canvas,2,5,22,19,4);paint.setStyle(Paint.Style.FILL);
                line(canvas,10,8.5f,16,12,10,15.5f,10,8.5f);break;
            case STAR:case SAVED:
                if(mark==Mark.SAVED)paint.setStyle(Paint.Style.FILL);
                line(canvas,12,2,15,8.4f,22,9.3f,17,14.1f,18.3f,21,12,17.6f,5.7f,21,7,14.1f,2,9.3f,9,8.4f,12,2); break;
            case TEAM:canvas.drawCircle(9,8,3.5f,paint);canvas.drawArc(2,14,16,26,180,180,false,paint);canvas.drawArc(12,4,19,12,-70,145,false,paint);line(canvas,17,14,20,16,21,20);break;
            case CARDS:box(canvas,3,3,21,11,1.8f);box(canvas,3,14,21,21,1.8f);break;
            case SHARE:canvas.drawCircle(5,12,2.6f,paint);canvas.drawCircle(18,5,2.6f,paint);canvas.drawCircle(18,19,2.6f,paint);line(canvas,7,11,16,6);line(canvas,7,13,16,18);break;
            case CLOUD:canvas.drawArc(3,9,12,19,90,177,false,paint);canvas.drawArc(7,4,19,16,190,175,false,paint);canvas.drawArc(14,10,22,19,-80,170,false,paint);line(canvas,7,19,18,19);break;
            case LIST:for(int i=6;i<=18;i+=6){line(canvas,3,i,4,i);line(canvas,8,i,21,i);}break;
            case EDIT:line(canvas,4,16,17,3,21,7,8,20,3,21,4,16);line(canvas,14,6,18,10);break;
            case PHONE:
                Path ph = new Path(); ph.moveTo(3,4);ph.quadTo(3,3,4,3);ph.lineTo(8,3);ph.lineTo(10,8);ph.lineTo(7.5f,10.5f);ph.quadTo(9,14,13.5f,16.5f);ph.lineTo(16,14);ph.lineTo(21,16);ph.lineTo(21,20);ph.quadTo(21,21,20,21);ph.cubicTo(11,21,3,13,3,4);ph.close();canvas.drawPath(ph,paint); break;
            case CLOCK: canvas.drawCircle(12,12,9,paint);line(canvas,12,6.5f,12,12,16,14);break;
            case CAMERA:
                line(canvas,2,8,2,7,7,7,9,4,15,4,17,7,22,7,22,20,2,20,2,8);
                canvas.drawCircle(12,13,3.6f,paint);break;
            case PLUS:line(canvas,5,12,19,12);line(canvas,12,5,12,19);break;
            case CALENDAR:box(canvas,3,5,21,21,3);line(canvas,7,3,7,7);line(canvas,17,3,17,7);line(canvas,3,10,21,10);line(canvas,8,15,10,17,15,13);break;
            case NOTE:box(canvas,4,3,20,21,3);line(canvas,8,8,16,8);line(canvas,8,12,16,12);line(canvas,8,16,13,16);break;
            case PERSON:canvas.drawCircle(12,8,4,paint);canvas.drawArc(4,15,20,26,180,180,false,paint);break;
            case PAUSE:line(canvas,8,5,8,19);line(canvas,16,5,16,19);break;
            case PLAY:line(canvas,6,4,19,12,6,20,6,4);break;
            case BELL:line(canvas,4,17,6,13,6,9,7,6,10,4,14,4,17,6,18,9,18,13,20,17,4,17);line(canvas,10,20,12,21,14,20);break;
            case ACTIVITY:
                line(canvas,2.5f,12,7,12,9.5f,5,13.5f,19,16,12,21.5f,12); break;
            case APPS:
                box(canvas,3,3,10,10,1.4f); box(canvas,14,3,21,10,1.4f);
                box(canvas,3,14,10,21,1.4f); box(canvas,14,14,21,21,1.4f); break;
            case SYSTEM:
                line(canvas,12,3,20,6,20,12,18.5f,16,15,19,12,21,9,19,5.5f,16,4,12,4,6,12,3);
                line(canvas,9,12,11,14,15,10); break;
            case DISABLED:
                canvas.drawCircle(12,12,8.5f,paint); line(canvas,6.3f,17.7f,17.7f,6.3f); break;
            case SEARCH:
                canvas.drawCircle(10.5f,10.5f,5.5f,paint); line(canvas,14.5f,14.5f,20,20); break;
            case CLOSE:
                line(canvas,6,6,18,18); line(canvas,18,6,6,18); break;
            case REFRESH:
                canvas.drawArc(4,4,20,20,45,270,false,paint);
                line(canvas,20,4,20,10,14,10); break;
            case BATTERY:
                box(canvas,2.5f,7,19,17,2); line(canvas,22,10,22,14); line(canvas,6,12,13,12); break;
            case CHEVRON:
                line(canvas,9,6,15,12,9,18); break;
            case BACK:
                line(canvas,15,6,9,12,15,18); break;
            case PRESET:
                line(canvas,6,20,6,5,7.5f,3.5f,16.5f,3.5f,18,5,18,20,12,16,6,20); break;
            case SELECT:
                box(canvas,3.5f,3.5f,20.5f,20.5f,3);
                line(canvas,7.5f,12,10.5f,15,16.5f,9); break;
            case CHECK:
                line(canvas,6,12,10,16,18,8); break;
            case SQUARE:
                box(canvas,4,4,20,20,3); break;
            case MORE:
                canvas.drawCircle(5,12,1,paint); canvas.drawCircle(12,12,1,paint); canvas.drawCircle(19,12,1,paint); break;
            case LINK:
                line(canvas,10,5,6,5,3.5f,7.5f,3.5f,16.5f,6,19,10,19);
                line(canvas,14,5,18,5,20.5f,7.5f,20.5f,16.5f,18,19,14,19); line(canvas,8,12,16,12); break;
            case STOP:
                box(canvas,5,5,19,19,2); break;
            case SLIDERS:
                line(canvas,4,7,13,7); line(canvas,17,7,20,7); canvas.drawCircle(15,7,2,paint);
                line(canvas,4,17,7,17); line(canvas,11,17,20,17); canvas.drawCircle(9,17,2,paint); break;
            case RESTORE:
                canvas.drawArc(4,4,20,20,-145,290,false,paint); line(canvas,4,4,4,10,10,10); break;
            case TRASH:
                line(canvas,4.5f,6,19.5f,6); line(canvas,9,6,9,3.5f,15,3.5f,15,6);
                line(canvas,6.5f,9,7.5f,20,16.5f,20,17.5f,9); break;
            case PALETTE:
                canvas.drawRoundRect(3,4,21,20,3,3,paint);
                line(canvas,9,4,9,20);
                line(canvas,15,4,15,20);
                break;
            case TROPHY:
                line(canvas,6,3,18,3,18,9,17,12,14,15,10,15,7,12,6,9,6,3);
                line(canvas,6,5,2,5,3,10,7,12);line(canvas,18,5,22,5,21,10,17,12);
                line(canvas,12,15,12,20);line(canvas,7,21,17,21);break;
            case SETTINGS:
                canvas.drawCircle(12,12,3.3f,paint);
                line(canvas,10,2,14,2,14.8f,4.5f,16.6f,5.5f,19.2f,5,21.2f,8.5f,19.5f,10.5f,19.5f,13.5f,21.2f,15.5f,19.2f,19,16.6f,18.5f,14.8f,19.5f,14,22,10,22,9.2f,19.5f,7.4f,18.5f,4.8f,19,2.8f,15.5f,4.5f,13.5f,4.5f,10.5f,2.8f,8.5f,4.8f,5,7.4f,5.5f,9.2f,4.5f,10,2);break;
            case INFO:
                canvas.drawCircle(12,12,8.5f,paint);
                canvas.drawCircle(12,8.5f,.5f,paint);
                line(canvas,12,12,12,16);
                break;
            case MOON:
                line(canvas,13,4,9,5,6,8,5,12,6,16,9,19,13,20,17,18,20,14,16,15,12,13,10,9,13,4);
                break;
            case COPY:
                box(canvas,8,8,20,20,2);
                line(canvas,4,15,4,6,6,4,15,4);
                break;
            case GITHUB:
                canvas.drawCircle(12,12,8.5f,paint);
                line(canvas,10,8,6,12,10,16);
                line(canvas,14,8,18,12,14,16);
                break;
            case OPEN:
                line(canvas,13,4,20,4,20,11); line(canvas,20,4,10,14);
                line(canvas,10,5,5,5,4,6,4,19,5,20,18,20,19,19,19,14); break;
        }
        canvas.restore();
    }

    private void box(Canvas canvas, float left, float top, float right, float bottom, float radius) {
        canvas.drawRoundRect(left,top,right,bottom,radius,radius,paint);
    }

    private void line(Canvas canvas, float... coordinates) {
        Path path = new Path();
        path.moveTo(coordinates[0],coordinates[1]);
        for (int i=2;i<coordinates.length;i+=2) path.lineTo(coordinates[i],coordinates[i+1]);
        canvas.drawPath(path,paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
