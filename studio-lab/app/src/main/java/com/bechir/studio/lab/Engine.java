package com.bechir.studio.lab;
import android.content.Context;
import android.graphics.*;
import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;
final class Engine implements AutoCloseable {
 final int S;
 final String MODEL;
 private OrtSession session;
 private final OrtEnvironment env=OrtEnvironment.getEnvironment();
 Engine(Context ctx,int size) throws Exception {
  S=size;MODEL="birefnet-lite-"+size+".onnx";
  File f=new File(ctx.getFilesDir(),MODEL);
  long expected;
  try(android.content.res.AssetFileDescriptor a=ctx.getAssets().openFd(MODEL)){expected=a.getLength();}
  if(f.length()!=expected){
   File tmp=new File(ctx.getFilesDir(),MODEL+".tmp");
   try(InputStream in=ctx.getAssets().open(MODEL); OutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[1024*1024];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
   if(tmp.length()!=expected||!tmp.renameTo(f))throw new IOException("Model copy incomplete");
  }
  try(OrtSession.SessionOptions o=new OrtSession.SessionOptions()){
   o.setIntraOpNumThreads(3);o.setInterOpNumThreads(1);o.setMemoryPatternOptimization(false);o.setCPUArenaAllocator(false);
   session=env.createSession(f.getAbsolutePath(),o);
  }
  if(!session.getInputNames().contains("input_image")||!session.getOutputNames().contains("output_image")){close();throw new IOException("Unexpected model signature");}
 }
 Bitmap isolate(Bitmap src) throws Exception {
  Bitmap scaled=Bitmap.createScaledBitmap(src,S,S,true);
  int[] px=new int[S*S];scaled.getPixels(px,0,S,0,0,S,S);if(scaled!=src)scaled.recycle();
  FloatBuffer input=ByteBuffer.allocateDirect(3*S*S*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
  float[] mean={.485f,.456f,.406f},std={.229f,.224f,.225f};
  for(int c=0;c<3;c++)for(int p:px)input.put((((p>>(16-8*c))&255)/255f-mean[c])/std[c]);
  input.rewind();
  float[] alpha=new float[S*S];
  try(OnnxTensor x=OnnxTensor.createTensor(env,input,new long[]{1,3,S,S});OrtSession.Result r=session.run(Collections.singletonMap("input_image",x))){
   OnnxTensor y=(OnnxTensor)r.get("output_image").orElseThrow();
   FloatBuffer logits=y.getFloatBuffer();if(logits.remaining()!=S*S)throw new IOException("Unexpected output shape");
   for(int i=0;i<alpha.length;i++){float v=logits.get();if(!Float.isFinite(v))throw new IOException("Invalid model output");alpha[i]=(float)(1.0/(1.0+Math.exp(-v)));}
  }
  int w=src.getWidth(),h=src.getHeight();Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
  int[] row=new int[w];for(int y=0;y<h;y++){
   src.getPixels(row,0,w,0,y,w,1);
   float fy=Math.max(0,Math.min(S-1,(y+.5f)*S/h-.5f));int y0=(int)fy,y1=Math.min(y0+1,S-1);float dy=fy-y0;
   for(int x=0;x<w;x++){float fx=Math.max(0,Math.min(S-1,(x+.5f)*S/w-.5f));int x0=(int)fx,x1=Math.min(x0+1,S-1);float dx=fx-x0;
    float a=(alpha[y0*S+x0]*(1-dx)+alpha[y0*S+x1]*dx)*(1-dy)+(alpha[y1*S+x0]*(1-dx)+alpha[y1*S+x1]*dx)*dy;
    int opacity=Math.round(a*((row[x]>>>24)&255));row[x]=(row[x]&0x00ffffff)|(opacity<<24);
   }out.setPixels(row,0,w,0,y,w,1);
  }return out;
 }
 public void close(){if(session!=null){try{session.close();}catch(Exception ignored){}session=null;}}
}
