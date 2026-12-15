package com.wrakeeb.tftrack;

import android.animation.*;
import android.graphics.*;
import android.view.*;
import android.view.animation.PathInterpolator;
import android.widget.*;
import java.util.function.IntConsumer;

final class Motion {
    static final PathInterpolator EASE=new PathInterpolator(.2f,.76f,.16f,1);
    static int blend(int a,int b,float f){return Color.argb(255,Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*f),Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*f),Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*f));}
    static void enter(View v,float distance){
        if(!ValueAnimator.areAnimatorsEnabled())return;
        v.animate().cancel();v.setTranslationY(distance);v.setAlpha(.16f);
        v.animate().alpha(1).translationY(0).setDuration(345).setInterpolator(EASE).start();
    }
    static void present(FrameLayout stage,View next,boolean navigate,boolean returning,float dp){
        View previous=stage.getChildCount()>0?stage.getChildAt(stage.getChildCount()-1):null;
        for(int i=stage.getChildCount()-1;i>=0;i--){
            View v=stage.getChildAt(i);v.animate().cancel();
            if(v!=previous)stage.removeView(v);
        }
        boolean animate=previous!=null&&navigate&&ValueAnimator.areAnimatorsEnabled();
        if(!animate)stage.removeAllViews();
        stage.addView(next,new FrameLayout.LayoutParams(-1,-1));
        next.requestApplyInsets();
        if(!animate)return;
        previous.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        next.setTranslationX(dp*(returning?-38:62));next.setScaleX(.962f);next.setScaleY(.962f);next.setAlpha(.03f);
        previous.animate().translationX(dp*(returning?42:-28)).alpha(0).scaleX(.97f).scaleY(.97f)
            .setDuration(285).setInterpolator(new PathInterpolator(.25f,0,.55f,1))
            .withEndAction(()->stage.removeView(previous)).start();
        next.animate().translationX(0).alpha(1).scaleX(1).scaleY(1).setDuration(415)
            .setInterpolator(new PathInterpolator(.21f,.72f,.19f,1)).start();
    }
    static void pulse(View v){
        if(!ValueAnimator.areAnimatorsEnabled())return;
        v.animate().cancel();v.setScaleX(.94f);v.setScaleY(.94f);
        v.animate().scaleX(1).scaleY(1).setInterpolator(new PathInterpolator(.2f,.95f,.33f,1.3f)).setDuration(335).start();
    }
    static final class Slider extends LinearLayout {
        final MainActivity a;final Palette.Colors c;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int count;int active;float pos;ValueAnimator animator;
        Slider(MainActivity a,String[] labels,int index,IntConsumer onChange){
            super(a);this.a=a;c=a.c;count=labels.length;active=index;pos=index;
            setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);a.pad(this,4,4);
            setBackground(a.shape(c.raised,12,0));setWillNotDraw(false);
            for(int i=0;i<count;i++){
                int k=i;TextView t=a.center(labels[i],14,600,i==index?c.onAccent:c.muted);
                t.setSelected(i==index);t.setMinHeight(a.d(45));a.pad(t,2,4);
                a.touch(t,0,9,0,()->{
                    if(active==k)return;
                    active=k;
                    for(int j=0;j<count;j++)getChildAt(j).setSelected(j==k);
                    if(animator!=null)animator.cancel();
                    animator=ValueAnimator.ofFloat(pos,k);animator.setDuration(320);animator.setInterpolator(EASE);
                    animator.addUpdateListener(v->{
                        pos=(float)v.getAnimatedValue();invalidate();
                        for(int j=0;j<count;j++){
                            float f=Math.max(0,1-Math.abs(pos-j));
                            ((TextView)getChildAt(j)).setTextColor(blend(c.muted,c.onAccent,f));
                        }
                    });animator.start();onChange.accept(k);
                });
                addView(t,a.weight());
            }
        }
        @Override protected void onDraw(Canvas canvas){
            float x=getPaddingLeft(),w=(getWidth()-2*x)/count,r=a.d(9);
            float l=x+pos*w;p.setColor(c.accent);
            canvas.drawRoundRect(l,x,l+w,getHeight()-x,r,r,p);
        }
    }
}
