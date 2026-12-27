package com.plank.android22lite;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.*;

public class MainActivity extends Activity {
    TextView status, log;
    EditText cmd;
    int importKind = 0; //1 system 2 ramdisk 3 kernel
    String[] names = {"", "system.img", "ramdisk.img", "zImage"};

    File f(String n){ return new File(getFilesDir(), n); }
    String size(File x){ return x.exists() ? (x.length()/1048576.0>0.1?String.format("%.1f MB",x.length()/1048576.0):x.length()+" B") : "未导入"; }
    void refresh(){
        status.setText("system.img: "+size(f("system.img"))+"\nramdisk.img: "+size(f("ramdisk.img"))+"\nzImage(内核): "+size(f("zImage"))
            +"\n\n说明: system.img 自己导入。启动靠 Termux 里的 QEMU(不内置,太大)。\n先在 Termux 装: pkg install qemu-system-arm-headless\n画面走 VNC: qemu 开 5901,装个 VNC 客户端连 127.0.0.1:5901");
        String base = getFilesDir().getAbsolutePath();
        cmd.setText("qemu-system-arm -M versatilepb -cpu arm926 -m 256"
            +" -kernel "+base+"/zImage -initrd "+base+"/ramdisk.img"
            +" -append \"console=ttyAMA0 androidboot.hardware=goldfish\""
            +" -drive file="+base+"/system.img,format=raw,if=sd"
            +" -vnc 127.0.0.1:1 -serial mon:stdio");
    }
    void pick(int kind){
        importKind = kind;
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, 1);
    }
    protected void onActivityResult(int req,int res,Intent data){
        if(req==1 && res==RESULT_OK && data!=null){
            Uri uri=data.getData();
            new Thread(()->{
                try{
                    InputStream in=getContentResolver().openInputStream(uri);
                    File out=f(names[importKind]);
                    FileOutputStream o=new FileOutputStream(out);
                    byte[] buf=new byte[65536]; int n; long total=0;
                    while((n=in.read(buf))>0){ o.write(buf,0,n); total+=n; }
                    o.close(); in.close();
                    final long ft=total; runOnUiThread(()->{ log.setText("导入完成 "+out.getName()+" "+ft+" 字节"); refresh(); });
                }catch(Exception e){ runOnUiThread(()->log.setText("导入失败: "+e)); }
            }).start();
        }
    }
    Button btn(LinearLayout p,String t,View.OnClickListener l){
        Button b=new Button(this); b.setText(t); b.setOnClickListener(l); p.addView(b); return b;
    }
    protected void onCreate(Bundle s){
        super.onCreate(s);
        ScrollView sv=new ScrollView(this);
        LinearLayout p=new LinearLayout(this); p.setOrientation(LinearLayout.VERTICAL); p.setPadding(40,40,40,40);
        TextView title=new TextView(this); title.setText("Android 2.2 Lite 启动器"); title.setTextSize(24); p.addView(title);
        status=new TextView(this); p.addView(status);
        btn(p,"导入 system.img",v->pick(1));
        btn(p,"导入 ramdisk.img",v->pick(2));
        btn(p,"导入内核 zImage",v->pick(3));
        TextView cl=new TextView(this); cl.setText("QEMU 启动命令(可改):"); p.addView(cl);
        cmd=new EditText(this); cmd.setTextSize(12); p.addView(cmd);
        btn(p,"复制启动命令",v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("qemu",cmd.getText().toString()));
            log.setText("已复制。打开 Termux 粘贴运行,先 pkg install qemu-system-arm-headless");
        });
        btn(p,"复制 Termux 安装命令",v->{
            ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("pkg","pkg update && pkg install qemu-system-arm-headless"));
            log.setText("已复制安装命令,去 Termux 粘贴");
        });
        btn(p,"打开 Termux",v->{
            try{
                Intent i=getPackageManager().getLaunchIntentForPackage("com.termux");
                if(i==null) log.setText("没装 Termux,先装 Termux");
                else startActivity(i);
            }catch(Exception e){ log.setText("打开失败: "+e); }
        });
        btn(p,"删除已导入镜像",v->{ for(int i=1;i<4;i++) f(names[i]).delete(); refresh(); log.setText("已删除"); });
        log=new TextView(this); p.addView(log);
        sv.addView(p); setContentView(sv);
        refresh();
    }
}
