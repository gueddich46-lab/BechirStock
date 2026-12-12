package com.bechir.studio.lab;
import android.app.*;import android.os.*;import android.content.*;import android.graphics.*;import android.net.Uri;import android.view.*;import android.widget.*;import androidx.exifinterface.media.ExifInterface;
import java.io.*;import java.util.concurrent.*;
public final class MainActivity extends Activity {
 final ExecutorService worker=Executors.newSingleThreadExecutor();Bitmap original,result;Engine engine; boolean busy=false,showOriginal=true,white=true;TextView status;ImageView image;Button pick,run,compare,bg,save,mode,rotate,brush,undo,fit;float zoom=1,panX=0,panY=0,lastX,lastY; boolean hd=false,autoFit=true; int editMode=0; Bitmap backup; Rect bounds;
 static final int PICK=10,SAVE=11;
 int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 Button button(String text,Runnable task){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setOnClickListener(v->task.run());return b;}
 @Override public void onCreate(Bundle b){super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(12),dp(12),dp(12),dp(12));root.setBackgroundColor(0xff151222);
  TextView title=new TextView(this);title.setText("B   BECHIR STUDIO LAB 0.2");title.setTextSize(21);title.setTextColor(0xffd3b5ff);root.addView(title);
  status=new TextView(this);status.setText("BiRefNet 512 / 1024 • اختبار محلي دون إنترنت");status.setTextColor(-1);status.setPadding(0,dp(8),0,dp(8));root.addView(status);
  image=new ImageView(this);image.setScaleType(ImageView.ScaleType.MATRIX);image.setBackgroundColor(-1);root.addView(image,new LinearLayout.LayoutParams(-1,0,1));
  image.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{if(r-l!=or-ol||bt-t!=ob-ot)display();});
  ScaleGestureDetector detector=new ScaleGestureDetector(this,new ScaleGestureDetector.SimpleOnScaleGestureListener(){public boolean onScale(ScaleGestureDetector d){zoom=Math.max(1,Math.min(8,zoom*d.getScaleFactor()));display();return true;}});
  image.setOnTouchListener((v,event)->{
   if(busy)return true;
   detector.onTouchEvent(event);
   if(event.getPointerCount()>1||detector.isInProgress()){lastX=event.getX();lastY=event.getY();return true;}
   float x=event.getX(),y=event.getY();
   if(event.getAction()==MotionEvent.ACTION_DOWN){
    lastX=x;lastY=y;
    if(editMode!=0&&result!=null&&!showOriginal){try{if(backup!=null)backup.recycle();backup=result.copy(Bitmap.Config.ARGB_8888,true);paint(x,y,x,y);buttons();}catch(OutOfMemoryError err){editMode=0;brush.setText("تحريك");status.setText("ذاكرة غير كافية للتراجع");}}
   }else if(event.getAction()==MotionEvent.ACTION_MOVE){
    if(editMode!=0&&result!=null&&!showOriginal)paint(lastX,lastY,x,y);else if(zoom>1){panX+=x-lastX;panY+=y-lastY;display();}
    lastX=x;lastY=y;
   }else if(event.getAction()==MotionEvent.ACTION_UP&&editMode!=0){bounds=null;}
   return true;
  });
  LinearLayout a=new LinearLayout(this);pick=button("اختيار صورة",()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK);});run=button("عزل حقيقي",this::process);a.addView(pick,new LinearLayout.LayoutParams(0,-2,1));a.addView(run,new LinearLayout.LayoutParams(0,-2,1));root.addView(a);
  LinearLayout tools=new LinearLayout(this);mode=button("سريع 512",()->{hd=!hd;mode.setText(hd?"دقيق 1024":"سريع 512");});rotate=button("تدوير 90°",this::rotate);fit=button("ملء العرض",()->{autoFit=!autoFit;fit.setText(autoFit?"ملء العرض":"كامل الصورة");resetView();display();});for(Button x:new Button[]{mode,rotate,fit})tools.addView(x,new LinearLayout.LayoutParams(0,-2,1));root.addView(tools);
  LinearLayout edits=new LinearLayout(this);brush=button("تحريك",()->{editMode=(editMode+1)%3;brush.setText(editMode==0?"تحريك":editMode==1?"ممحاة":"استعادة");showOriginal=false;display();});undo=button("تراجع",()->{if(backup!=null){image.setImageDrawable(null);result.recycle();result=backup;backup=null;bounds=null;display();buttons();}});edits.addView(brush,new LinearLayout.LayoutParams(0,-2,1));edits.addView(undo,new LinearLayout.LayoutParams(0,-2,1));root.addView(edits);
  LinearLayout c=new LinearLayout(this);compare=button("قبل / بعد",()->{showOriginal=!showOriginal;editMode=0;brush.setText("تحريك");resetView();display();});bg=button("أبيض / رمادي",()->{white=!white;display();});save=button("حفظ PNG",()->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType("image/png");i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,"bechir-studio.png");startActivityForResult(i,SAVE);});for(Button x:new Button[]{compare,bg,save})c.addView(x,new LinearLayout.LayoutParams(0,-2,1));root.addView(c);setContentView(root);buttons();
 }
 void buttons(){pick.setEnabled(!busy);run.setEnabled(!busy&&original!=null);compare.setEnabled(!busy&&result!=null);bg.setEnabled(!busy);save.setEnabled(!busy&&result!=null);mode.setEnabled(!busy);rotate.setEnabled(!busy&&original!=null);fit.setEnabled(!busy);brush.setEnabled(!busy&&result!=null);undo.setEnabled(!busy&&backup!=null);}
 void resetView(){zoom=1;panX=panY=0;}
 Rect findBounds(Bitmap b){int w=b.getWidth(),h=b.getHeight(),left=w,top=h,right=0,bottom=0;int[] row=new int[w];for(int y=0;y<h;y++){b.getPixels(row,0,w,0,y,w,1);for(int x=0;x<w;x++)if((row[x]>>>24)>32){left=Math.min(left,x);right=Math.max(right,x+1);top=Math.min(top,y);bottom=Math.max(bottom,y+1);}}return right>left&&bottom>top?new Rect(left,top,right,bottom):new Rect(0,0,w,h);}
 void display(){Bitmap b=showOriginal?original:result;if(b==null)b=original;image.setImageBitmap(b);image.setBackgroundColor(white?0xffffffff:0xff777777);if(b==null||image.getWidth()==0||image.getHeight()==0)return;
  Rect r=new Rect(0,0,b.getWidth(),b.getHeight());if(autoFit&&!showOriginal&&result!=null){if(bounds==null)bounds=findBounds(result);r=bounds;}
  float s=Math.min((float)image.getWidth()/r.width(),(float)image.getHeight()/r.height())*zoom*(autoFit&&!showOriginal?.90f:1f);
  Matrix mat=new Matrix();mat.setScale(s,s);mat.postTranslate(image.getWidth()/2f-s*r.exactCenterX()+panX,image.getHeight()/2f-s*r.exactCenterY()+panY);image.setImageMatrix(mat);
 }
 void paint(float ax,float ay,float bx,float by){Matrix inverse=new Matrix();if(!image.getImageMatrix().invert(inverse))return;float[] pts={ax,ay,bx,by};inverse.mapPoints(pts);float radius=Math.max(2,dp(14)/Math.max(.01f,image.getImageMatrix().mapRadius(1)));int l=Math.max(0,(int)Math.floor(Math.min(pts[0],pts[2])-radius)),r=Math.min(result.getWidth(),(int)Math.ceil(Math.max(pts[0],pts[2])+radius+1)),t=Math.max(0,(int)Math.floor(Math.min(pts[1],pts[3])-radius)),b=Math.min(result.getHeight(),(int)Math.ceil(Math.max(pts[1],pts[3])+radius+1));if(r<=l||b<=t)return;
  float vx=pts[2]-pts[0],vy=pts[3]-pts[1],den=vx*vx+vy*vy;int[] dst=new int[r-l],src=new int[r-l];for(int y=t;y<b;y++){result.getPixels(dst,0,r-l,l,y,r-l,1);if(editMode==2)original.getPixels(src,0,r-l,l,y,r-l,1);for(int x=l;x<r;x++){float u=den==0?0:Math.max(0,Math.min(1,((x-pts[0])*vx+(y-pts[1])*vy)/den));float dx=x-pts[0]-u*vx,dy=y-pts[1]-u*vy;if(dx*dx+dy*dy<=radius*radius)dst[x-l]=editMode==1?0:src[x-l];}result.setPixels(dst,0,r-l,l,y,r-l,1);}image.invalidate();
 }
 void rotate(){if(busy||original==null)return;busy=true;buttons();worker.execute(()->{try{Matrix mat=new Matrix();mat.setRotate(90);Bitmap o=Bitmap.createBitmap(original,0,0,original.getWidth(),original.getHeight(),mat,false),r=result==null?null:Bitmap.createBitmap(result,0,0,result.getWidth(),result.getHeight(),mat,false);runOnUiThread(()->{image.setImageDrawable(null);original.recycle();if(result!=null)result.recycle();if(backup!=null)backup.recycle();original=o;result=r;backup=null;bounds=null;resetView();busy=false;display();buttons();});}catch(Exception|OutOfMemoryError e){fail(e);}});}
 Bitmap decode(Uri uri) throws Exception{
  BitmapFactory.Options probe=new BitmapFactory.Options();probe.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,probe);}
  if(probe.outWidth<=0||probe.outHeight<=0)throw new IOException("صورة غير صالحة");if((long)probe.outWidth*probe.outHeight>24000000L)throw new IOException("الحد التجريبي 24 ميغابكسل؛ اختر صورة أصغر.");
  BitmapFactory.Options opt=new BitmapFactory.Options();opt.inPreferredConfig=Bitmap.Config.ARGB_8888;Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,opt);}if(b==null)throw new IOException("تعذر قراءة الصورة");
  int orientation;try(InputStream in=getContentResolver().openInputStream(uri)){orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}catch(Exception e){orientation=1;}
  Matrix m=new Matrix();switch(orientation){case 2:m.setScale(-1,1);break;case 3:m.setRotate(180);break;case 4:m.setScale(1,-1);break;case 5:m.setRotate(90);m.postScale(-1,1);break;case 6:m.setRotate(90);break;case 7:m.setRotate(-90);m.postScale(-1,1);break;case 8:m.setRotate(-90);break;}
  if(!m.isIdentity()){Bitmap t=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);if(t!=b)b.recycle();b=t;}return b;
 }
 @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);if(code!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();if(request==PICK){busy=true;buttons();status.setText("قراءة الصورة الأصلية…");worker.execute(()->{try{Bitmap b=decode(uri);runOnUiThread(()->{image.setImageDrawable(null);if(original!=null)original.recycle();if(result!=null)result.recycle();original=b;result=null;if(backup!=null)backup.recycle();backup=null;bounds=null;editMode=0;brush.setText("تحريك");showOriginal=true;resetView();status.setText("الأصل: "+b.getWidth()+" × "+b.getHeight());busy=false;display();buttons();});}catch(Exception|OutOfMemoryError e){fail(e);}});}else if(request==SAVE&&result!=null){busy=true;buttons();Bitmap b=result;worker.execute(()->{try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null||!b.compress(Bitmap.CompressFormat.PNG,100,out))throw new IOException("تعذر الحفظ");runOnUiThread(()->{busy=false;status.setText("حُفظ PNG شفاف بالدقة الأصلية");buttons();});}catch(Exception|OutOfMemoryError e){fail(e);}});}}
 void fail(Throwable e){runOnUiThread(()->{busy=false;status.setText("فشل: "+e.getClass().getSimpleName()+" — "+e.getMessage());buttons();});}
 void process(){if(original==null||busy)return;busy=true;buttons();status.setText("تشغيل BiRefNet الحقيقي… قد يستهلك ذاكرة كبيرة");Bitmap input=original;worker.execute(()->{long start=SystemClock.elapsedRealtime();try{if(engine==null)engine=new Engine(this,hd?1024:512);long ready=SystemClock.elapsedRealtime();Bitmap b=engine.isolate(input);long done=SystemClock.elapsedRealtime();engine.close();engine=null;runOnUiThread(()->{image.setImageDrawable(null);if(result!=null)result.recycle();result=b;if(backup!=null)backup.recycle();backup=null;bounds=null;editMode=0;brush.setText("تحريك");showOriginal=false;resetView();status.setText("العزل: "+(done-ready)/1000.0+" ث • التحميل: "+(ready-start)/1000.0+" ث • "+b.getWidth()+" × "+b.getHeight());busy=false;display();buttons();});}catch(Exception|OutOfMemoryError e){if(engine!=null){engine.close();engine=null;}fail(e);}});}
 @Override protected void onDestroy(){worker.shutdown();super.onDestroy();}
}
