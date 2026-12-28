package com.plank.android22lite;
import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
    TextView status, log;
    VncView vncView;
    Process qemu;
    VncClient vnc;
    final StringBuilder logBuf = new StringBuilder();

    File f(String n){ return new File(getFilesDir(), n); }
    String size(File x){ return x.exists() ? String.format(Locale.US,"%.1f MB", x.length()/1048576.0) : "未导入"; }
    void refresh(){
        status.setText("system.img: "+size(f("system.img"))
            +"\nQEMU/内核/ramdisk: APP 内置(arm64),不用 Termux"
            +"\n导入 system.img 后点「启动」,画面在下方显示");
    }
    synchronized void appendLog(String s){
        logBuf.append(s);
        if(logBuf.length()>12000) logBuf.delete(0, logBuf.length()-12000);
        final String t=logBuf.toString();
        runOnUiThread(()->{ log.setText(t); });
    }
    void pick(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i,1);
    }
    protected void onActivityResult(int req,int res,Intent data){
        if(req==1 && res==RESULT_OK && data!=null){
            Uri uri=data.getData();
            appendLog("导入 system.img 中...\n");
            new Thread(()->{
                try{
                    InputStream in=getContentResolver().openInputStream(uri);
                    File out=f("system.img");
                    FileOutputStream o=new FileOutputStream(out);
                    byte[] buf=new byte[65536]; int n; long total=0;
                    while((n=in.read(buf))>0){ o.write(buf,0,n); total+=n; }
                    o.close(); in.close();
                    appendLog("导入完成 "+total+" 字节\n");
                    runOnUiThread(this::refresh);
                }catch(Exception e){ appendLog("导入失败: "+e+"\n"); }
            }).start();
        }
    }
    boolean extractAsset(String asset, File out){
        try{
            // 每次启动都覆盖,保证 APP 升级后内置内核/ramdisk 是新版
            // (旧版缓存会让新 APP 还跑旧内核)
            out.getParentFile().mkdirs();
            InputStream in=getAssets().open(asset);
            FileOutputStream o=new FileOutputStream(out);
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))>0) o.write(buf,0,n);
            o.close(); in.close(); return true;
        }catch(Exception e){ appendLog("内置文件缺失 "+asset+": "+e+"\n"); return false; }
    }
    // QEMU 的 SD 卡大小必须是 2 的幂(如 64MiB),56.2MiB 会报
    // "Invalid SD card size"。启动前把 APP 私有目录里的副本末尾补零
    // 延长到下一个 2 的幂;已是 2 的幂则不动。补的是导入副本,
    // 不影响用户原文件。
    boolean padSystemImg(){
        File img=f("system.img");
        long len=img.length();
        if(len<=0){ appendLog("system.img 为空,重新导入\n"); return false; }
        long target=1;
        while(target<len) target<<=1;
        if(target==len) return true;
        try{
            RandomAccessFile raf=new RandomAccessFile(img,"rw");
            raf.setLength(target);
            raf.close();
            appendLog("system.img 补齐: "+len+" -> "+target+" 字节 ("
                +(target/1048576)+"MiB,2 的幂)\n");
            runOnUiThread(this::refresh);
            return img.length()==target;
        }catch(Exception e){ appendLog("system.img 补齐失败: "+e+"\n"); return false; }
    }
    void startQemu(){
        if(qemu!=null){ appendLog("已在运行\n"); return; }
        if(!f("system.img").exists()){ appendLog("先导入 system.img\n"); return; }
        new Thread(()->{
            if(!padSystemImg()) return;
            boolean ok=true;
            ok&=extractAsset("zImage", f("zImage"));
            ok&=extractAsset("versatile-pb.dtb", f("versatile-pb.dtb"));
            ok&=extractAsset("ramdisk.img", f("ramdisk.img"));
            ok&=extractAsset("qemu/keymaps/en-us", new File(f("qemu/keymaps"),"en-us"));
            if(!ok) return;
            String nativeDir=getApplicationInfo().nativeLibraryDir;
            String exe=nativeDir+"/libqemu-system-arm.so";
            List<String> cmd=new ArrayList<>(Arrays.asList(exe,
                "-L", f("qemu").getAbsolutePath(),
                "-M","versatilepb","-cpu","arm926","-m","256",
                "-kernel",f("zImage").getAbsolutePath(),
                "-dtb",f("versatile-pb.dtb").getAbsolutePath(),
                "-initrd",f("ramdisk.img").getAbsolutePath(),
                "-append","console=ttyAMA0,115200 androidboot.hardware=versatile androidboot.console=ttyAMA0 root=/dev/ram0 rw init=/init",
                // versatilepb 的 SD/USB 存储在 QEMU 里探测不到,system.img(ext2,64MiB)
                // 走板载 CFI flash(-pflash),内核 MTD -> /dev/block/mtdblock0
                "-pflash",f("system.img").getAbsolutePath(),
                "-nic","user,model=smc91c111",
                "-usb","-device","usb-tablet","-device","usb-kbd",
                "-vnc","127.0.0.1:1",
                "-serial","stdio","-monitor","none"));
            appendLog("启动 QEMU 内置版...\n");
            try{
                ProcessBuilder pb=new ProcessBuilder(cmd);
                pb.directory(getFilesDir());
                pb.redirectErrorStream(true);
                Map<String,String> env=pb.environment();
                env.put("LD_LIBRARY_PATH", nativeDir);
                env.put("HOME", getFilesDir().getAbsolutePath());
                env.put("TMPDIR", getCacheDir().getAbsolutePath());
                env.put("QEMU_AUDIO_DRV","none");
                qemu=pb.start();
                new Thread(()->{
                    try{
                        BufferedReader r=new BufferedReader(new InputStreamReader(qemu.getInputStream()));
                        String line; while((line=r.readLine())!=null) appendLog(line+"\n");
                    }catch(Exception ignored){}
                    appendLog("QEMU 已退出\n"); qemu=null;
                }).start();
                Thread.sleep(800);
                vnc=new VncClient(vncView, this::appendLog);
                vnc.start();
            }catch(Exception e){ appendLog("启动失败: "+e+"\n"); qemu=null; }
        }).start();
    }
    void stopQemu(){
        if(vnc!=null){ vnc.close(); vnc=null; }
        if(qemu!=null){ qemu.destroy(); qemu=null; appendLog("已停止\n"); }
    }
    protected void onDestroy(){ stopQemu(); super.onDestroy(); }
    Button btn(LinearLayout p,String t,View.OnClickListener l){
        Button b=new Button(this); b.setText(t); b.setOnClickListener(l);
        b.setLayoutParams(new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        p.addView(b); return b;
    }
    protected void onCreate(Bundle s){
        super.onCreate(s);
        ScrollView sv=new ScrollView(this);
        LinearLayout p=new LinearLayout(this); p.setOrientation(LinearLayout.VERTICAL); p.setPadding(32,32,32,32);
        TextView title=new TextView(this); title.setText("Android 2.2 Lite 启动器"); title.setTextSize(22); p.addView(title);
        status=new TextView(this); p.addView(status);
        LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL); p.addView(row);
        btn(row,"导入 system.img",v->pick());
        btn(row,"启动",v->startQemu());
        btn(row,"停止",v->stopQemu());
        vncView=new VncView(this);
        vncView.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 900));
        vncView.setBackgroundColor(Color.BLACK);
        p.addView(vncView);
        LinearLayout keys=new LinearLayout(this); keys.setOrientation(LinearLayout.HORIZONTAL); p.addView(keys);
        btn(keys,"返回",v->{ if(vnc!=null) vnc.key(0xff1b); });
        btn(keys,"主页",v->{ if(vnc!=null) vnc.key(0xff50); });
        btn(keys,"菜单",v->{ if(vnc!=null) vnc.key(0xff67); });
        btn(keys,"回车",v->{ if(vnc!=null) vnc.key(0xff0d); });
        log=new TextView(this); log.setTextSize(11); log.setTypeface(Typeface.MONOSPACE); p.addView(log);
        sv.addView(p); setContentView(sv);
        refresh();
    }

    interface Logger{ void log(String s); }

    static class VncView extends View{
        Bitmap bmp; float scale=1, offX=0, offY=0;
        VncClient client;
        VncView(Context c){ super(c); }
        void setBitmap(Bitmap b){ bmp=b; postInvalidate(); }
        protected void onDraw(Canvas c){
            super.onDraw(c);
            if(bmp==null){
                Paint paint=new Paint(); paint.setColor(Color.WHITE); paint.setTextSize(40);
                c.drawText("未启动",40,80,paint); return;
            }
            scale=Math.min((float)getWidth()/bmp.getWidth(),(float)getHeight()/bmp.getHeight());
            offX=(getWidth()-bmp.getWidth()*scale)/2; offY=(getHeight()-bmp.getHeight()*scale)/2;
            Matrix m=new Matrix(); m.setScale(scale,scale); m.postTranslate(offX,offY);
            Paint paint=new Paint(); paint.setFilterBitmap(false);
            c.drawBitmap(bmp,m,paint);
        }
        public boolean onTouchEvent(MotionEvent e){
            if(client==null||bmp==null) return true;
            int x=(int)((e.getX()-offX)/scale), y=(int)((e.getY()-offY)/scale);
            x=Math.max(0,Math.min(bmp.getWidth()-1,x)); y=Math.max(0,Math.min(bmp.getHeight()-1,y));
            int mask=(e.getAction()==MotionEvent.ACTION_UP||e.getAction()==MotionEvent.ACTION_CANCEL)?0:1;
            client.pointer(mask,x,y);
            return true;
        }
    }

    static class VncClient extends Thread{
        final VncView view; final Logger logger;
        Socket sock; DataInputStream in; DataOutputStream out;
        volatile boolean running=true;
        Bitmap bmp; int fbW, fbH;
        VncClient(VncView v,Logger l){ view=v; logger=l; view.client=this; }
        void close(){ running=false; try{ if(sock!=null) sock.close(); }catch(Exception ignored){} }
        synchronized void send(byte[] b){ try{ if(out!=null){ out.write(b); out.flush(); } }catch(Exception ignored){} }
        void pointer(int mask,int x,int y){
            byte[] b=new byte[6]; b[0]=5; b[1]=(byte)mask;
            b[2]=(byte)(x>>8); b[3]=(byte)x; b[4]=(byte)(y>>8); b[5]=(byte)y; send(b);
        }
        void key(int keysym){
            for(int down=1;down>=0;down--){
                byte[] b=new byte[8]; b[0]=4; b[1]=(byte)down;
                b[4]=(byte)(keysym>>24); b[5]=(byte)(keysym>>16); b[6]=(byte)(keysym>>8); b[7]=(byte)keysym;
                send(b);
            }
        }
        int u8()throws Exception{ return in.readUnsignedByte(); }
        int u16()throws Exception{ return in.readUnsignedShort(); }
        int u32()throws Exception{ return in.readInt(); }
        void requestUpdate(boolean incremental)throws Exception{
            byte[] b=new byte[10]; b[0]=3; b[1]=(byte)(incremental?1:0);
            b[6]=(byte)(fbW>>8); b[7]=(byte)fbW; b[8]=(byte)(fbH>>8); b[9]=(byte)fbH;
            synchronized(this){ out.write(b); out.flush(); }
        }
        public void run(){
            for(int attempt=0;attempt<30&&running;attempt++){
                try{
                    sock=new Socket(); sock.connect(new InetSocketAddress("127.0.0.1",5901),1000);
                    break;
                }catch(Exception e){
                    try{ Thread.sleep(1000); }catch(Exception ignored){}
                    sock=null;
                }
            }
            if(sock==null){ logger.log("VNC 连不上(127.0.0.1:5901),看上方 QEMU 日志\n"); return; }
            try{
                in=new DataInputStream(new BufferedInputStream(sock.getInputStream()));
                out=new DataOutputStream(new BufferedOutputStream(sock.getOutputStream()));
                byte[] ver=new byte[12]; in.readFully(ver);
                logger.log("VNC "+new String(ver).trim()+"\n");
                out.write("RFB 003.008\n".getBytes("US-ASCII")); out.flush();
                int nSec=u8();
                if(nSec==0){ int len=u32(); byte[] r=new byte[len]; in.readFully(r); logger.log("VNC 拒绝: "+new String(r)+"\n"); return; }
                byte[] secs=new byte[nSec]; in.readFully(secs);
                out.write(1); out.flush(); // security None
                int secResult=u32(); if(secResult!=0){ logger.log("VNC 安全握手失败\n"); return; }
                out.write(1); out.flush(); // shared
                fbW=u16(); fbH=u16();
                byte[] pf=new byte[16]; in.readFully(pf);
                int nameLen=u32(); byte[] name=new byte[nameLen]; in.readFully(name);
                logger.log("VNC 画面 "+fbW+"x"+fbH+" "+new String(name)+"\n");
                bmp=Bitmap.createBitmap(fbW,fbH,Bitmap.Config.ARGB_8888);
                view.setBitmap(bmp);
                // SetPixelFormat: 32bpp depth24 LE truecolour shifts R16 G8 B0 => bytes B,G,R,X
                byte[] spf=new byte[20]; spf[0]=0; spf[4]=32; spf[5]=24; spf[6]=0; spf[7]=1;
                spf[9]=(byte)255; spf[11]=(byte)255; spf[13]=(byte)255; spf[14]=16; spf[15]=8; spf[16]=0;
                synchronized(this){ out.write(spf); }
                // SetEncodings: raw only
                byte[] enc=new byte[8]; enc[0]=2; enc[3]=1;
                synchronized(this){ out.write(enc); out.flush(); }
                requestUpdate(false);
                while(running){
                    int type=u8();
                    if(type==0){
                        u8(); int rects=u16();
                        for(int i=0;i<rects;i++){
                            int x=u16(),y=u16(),w=u16(),h=u16(),encoding=u32();
                            if(encoding!=0){ logger.log("VNC 不支持编码 "+encoding+"\n"); return; }
                            byte[] px=new byte[w*h*4]; in.readFully(px);
                            int[] argb=new int[w*h];
                            for(int j=0;j<w*h;j++){
                                int b=px[j*4]&0xff,g=px[j*4+1]&0xff,r=px[j*4+2]&0xff;
                                argb[j]=0xff000000|(r<<16)|(g<<8)|b;
                            }
                            synchronized(bmp){ bmp.setPixels(argb,0,w,x,y,w,h); }
                        }
                        view.postInvalidate();
                        requestUpdate(true);
                    }else if(type==1){ u8(); int first=u16(),count=u16(); byte[] skip=new byte[count*6]; in.readFully(skip); }
                    else if(type==2){ /* bell */ }
                    else if(type==3){ byte[] pad=new byte[3]; in.readFully(pad); int len=u32(); byte[] skip=new byte[len]; in.readFully(skip); }
                    else { logger.log("VNC 未知消息 "+type+"\n"); return; }
                }
            }catch(Exception e){
                if(running) logger.log("VNC 断开: "+e+"\n");
            }
        }
    }
}
