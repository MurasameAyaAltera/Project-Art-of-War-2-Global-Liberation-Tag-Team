import os
base = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "midp", "javax") + "/"
def w(path, body, imports=""):
    p = base + path + ".java"; os.makedirs(os.path.dirname(p), exist_ok=True)
    pkg = "javax." + os.path.dirname(path).replace("/", ".")
    open(p, "w").write("package %s;\n%s\n%s\n" % (pkg, imports, body))
L = "microedition/lcdui/"
w(L+"Displayable", "public class Displayable { public void addCommand(Command c){} public void setCommandListener(CommandListener l){} }")
w(L+"Command", "public class Command { public Command(String s,int a,int b){} }")
w(L+"CommandListener", "public interface CommandListener { void commandAction(Command c, Displayable d); }")
w(L+"ChoiceGroup", "public class ChoiceGroup { public boolean isSelected(int i){return false;} }")
w(L+"StringItem", "public class StringItem { public void setText(String s){} }")
w(L+"Font", "public class Font { public int getHeight(){return 12;} }")
w(L+"Display", """public class Display { static final Display D=new Display(); public static volatile Displayable current;
 public static Display getDisplay(javax.microedition.midlet.MIDlet m){return D;} public void setCurrent(Displayable d){current=d; if(d instanceof Canvas)((Canvas)d).repaint();} }""")
w(L+"Canvas", """public abstract class Canvas extends Displayable {
 public static java.util.concurrent.ExecutorService ui = java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
 public static final Image screen = Image.createImage(240,320);
 public int getWidth(){return 240;} public int getHeight(){return 320;}
 public int getGameAction(int k){ switch(k){case -1:return 1;case -2:return 6;case -3:return 2;case -4:return 5;case -5:return 8;default:return 0;} }
 public String getKeyName(int k){return "K"+k;} public void setFullScreenMode(boolean b){}
 public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ paint(screen.getGraphics()); } }catch(Throwable t){t.printStackTrace();} }); }
 public void press(int k){ ui.execute(()->keyPressed(k)); } public void release(int k){ ui.execute(()->keyReleased(k)); }
 protected abstract void paint(Graphics g); protected void keyPressed(int k){} protected void keyReleased(int k){} }""")
w(L+"Graphics", """public class Graphics { final Graphics2D g; int tx,ty;
 Graphics(BufferedImage i){g=i.createGraphics();}
 public void setColor(int c){g.setColor(new Color(c&0xffffff));} public void setColor(int r,int gg,int b){g.setColor(new Color(r,gg,b));}
 public void fillRect(int x,int y,int w,int h){if(w>0&&h>0)g.fillRect(x,y,w,h);} public void drawRect(int x,int y,int w,int h){if(w>=0&&h>=0)g.drawRect(x,y,w,h);}
 public void drawLine(int a,int b,int c,int d){g.drawLine(a,b,c,d);}
 public void fillTriangle(int a,int b,int c,int d,int e,int f){g.fillPolygon(new int[]{a,c,e},new int[]{b,d,f},3);}
 public void setClip(int x,int y,int w,int h){g.setClip(x,y,w,h);} public void translate(int x,int y){g.translate(x,y);}
 public void drawString(String s,int x,int y,int a){g.drawString(s,x,y+10);} public Font getFont(){return new Font();}
 public void drawImage(Image i,int x,int y,int a){ int w=i.getWidth(),h=i.getHeight(); if((a&1)!=0)x-=w/2; if((a&8)!=0)x-=w; if((a&2)!=0)y-=h/2; if((a&32)!=0)y-=h; g.drawImage(i.img,x,y,null);}
 public void drawRegion(Image i,int sx,int sy,int w,int h,int tr,int x,int y,int a){ if(w<=0||h<=0)return; boolean rot=tr>=4; int dw=rot?h:w,dh=rot?w:h;
  BufferedImage o=new BufferedImage(dw,dh,2);
  for(int v=0;v<h;v++)for(int u=0;u<w;u++){ if(sx+u>=i.getWidth()||sy+v>=i.getHeight())continue; int p=i.img.getRGB(sx+u,sy+v); int X,Y;
   switch(tr){case 1:X=u;Y=h-1-v;break;case 2:X=w-1-u;Y=v;break;case 3:X=w-1-u;Y=h-1-v;break;case 4:X=v;Y=u;break;case 5:X=h-1-v;Y=u;break;case 6:X=v;Y=w-1-u;break;case 7:X=h-1-v;Y=w-1-u;break;default:X=u;Y=v;}
   o.setRGB(X,Y,p);} if((a&1)!=0)x-=dw/2; if((a&8)!=0)x-=dw; if((a&2)!=0)y-=dh/2; if((a&32)!=0)y-=dh; g.drawImage(o,x,y,null);} }""",
  "import java.awt.*; import java.awt.image.BufferedImage;")
w(L+"Image", """public class Image { public final BufferedImage img; Image(BufferedImage i){img=i;}
 static Image of(BufferedImage s){BufferedImage d=new BufferedImage(s.getWidth(),s.getHeight(),2);d.createGraphics().drawImage(s,0,0,null);return new Image(d);}
 public static Image createImage(int w,int h){Image i=new Image(new BufferedImage(w,h,2));java.awt.Graphics2D g=i.img.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,w,h);return i;}
 public static Image createImage(String n)throws java.io.IOException{java.io.InputStream s=Image.class.getResourceAsStream(n);if(s==null)throw new java.io.IOException(n);BufferedImage b=ImageIO.read(s);if(b==null){System.out.println("gambar tak terbaca "+n);throw new java.io.IOException(n);}return of(b);}
 public static Image createImage(byte[] b,int o,int l){try{return of(ImageIO.read(new java.io.ByteArrayInputStream(b,o,l)));}catch(java.io.IOException e){throw new IllegalArgumentException();}}
 public static Image createRGBImage(int[] p,int w,int h,boolean a){BufferedImage i=new BufferedImage(w,h,2);for(int k=0;k<w*h;k++)i.setRGB(k%w,k/w,a?p[k]:p[k]|0xff000000);return new Image(i);}
 public Graphics getGraphics(){return new Graphics(img);} public int getWidth(){return img.getWidth();} public int getHeight(){return img.getHeight();}
 public void getRGB(int[] d,int o,int s,int x,int y,int w,int h){img.getRGB(x,y,w,h,d,o,s);} }""", "import java.awt.image.BufferedImage; import javax.imageio.ImageIO;")
w("microedition/midlet/MIDlet", """public abstract class MIDlet { public MIDlet(){} public String getAppProperty(String k){try(java.io.InputStream s=getClass().getResourceAsStream("/META-INF/MANIFEST.MF")){return new java.util.jar.Manifest(s).getMainAttributes().getValue(k);}catch(Exception e){return null;}} public void notifyDestroyed(){} public boolean platformRequest(String u){return false;}
 protected abstract void startApp(); protected abstract void pauseApp(); protected abstract void destroyApp(boolean b); }""")
w("microedition/rms/RecordStore", """public class RecordStore { static final Map<String,List<byte[]>> S=new HashMap<>(); final List<byte[]> r; RecordStore(List<byte[]> r){this.r=r;}
 public static synchronized RecordStore openRecordStore(String n,boolean c)throws Exception{ if(!S.containsKey(n)){if(!c)throw new Exception("no store");S.put(n,new ArrayList<>());} return new RecordStore(S.get(n));}
 public static void deleteRecordStore(String n)throws Exception{if(S.remove(n)==null)throw new Exception("no store");}
 public static void file(String f,boolean save)throws Exception{ java.io.File x=new java.io.File(f); if(save){try(java.io.ObjectOutputStream o=new java.io.ObjectOutputStream(new java.io.FileOutputStream(x))){o.writeObject(new HashMap<>(S));}} else if(x.exists()){try(java.io.ObjectInputStream i=new java.io.ObjectInputStream(new java.io.FileInputStream(x))){S.putAll((Map<String,List<byte[]>>)i.readObject());}} }
 public static byte[] peek(String n){List<byte[]> l=S.get(n);return l==null||l.isEmpty()?null:l.get(0);}
 public int addRecord(byte[] b,int o,int l)throws Exception{r.add(Arrays.copyOfRange(b,o,o+l));return r.size();}
 public void setRecord(int i,byte[] b,int o,int l)throws Exception{r.set(i-1,Arrays.copyOfRange(b,o,o+l));}
 public byte[] getRecord(int i)throws Exception{return r.get(i-1).clone();}
 public int getRecord(int i,byte[] d,int o)throws Exception{byte[] s=r.get(i-1);System.arraycopy(s,0,d,o,s.length);return s.length;}
 public int getNumRecords()throws Exception{return r.size();} public int getSize()throws Exception{int n=0;for(byte[] b:r)n+=b.length;return n;} public void closeRecordStore()throws Exception{} }""", "import java.util.*;")
I="microedition/io/"
w(I+"Connection","public interface Connection { void close() throws java.io.IOException; }")
w(I+"InputConnection","public interface InputConnection extends Connection { java.io.InputStream openInputStream() throws java.io.IOException; }")
w(I+"OutputConnection","public interface OutputConnection extends Connection { java.io.OutputStream openOutputStream() throws java.io.IOException; }")
w(I+"ContentConnection","public interface ContentConnection extends InputConnection, OutputConnection { long getLength(); }")
w(I+"HttpConnection","public interface HttpConnection extends ContentConnection { void setRequestMethod(String s) throws java.io.IOException; void setRequestProperty(String a,String b) throws java.io.IOException; }")
w(I+"ConnectionNotFoundException","public class ConnectionNotFoundException extends java.io.IOException {}")
w(I+"Connector","public class Connector { public static Connection open(String s) throws java.io.IOException { throw new java.io.IOException(\"offline\"); } }")
M="microedition/media/"
w(M+"Control","public interface Control {}")
w(M+"Controllable","public interface Controllable { Control getControl(String s); }")
w(M+"PlayerListener","public interface PlayerListener { void playerUpdate(Player p,String e,Object d); }")
w(M+"Player","""public interface Player extends Controllable { void addPlayerListener(PlayerListener l); void close(); int getState(); void prefetch() throws MediaException; void realize() throws MediaException;
 void setLoopCount(int n); long setMediaTime(long t) throws MediaException; void start() throws MediaException; void stop() throws MediaException; }""")
w(M+"MediaException","public class MediaException extends Exception {}")
w(M+"Manager","public class Manager { public static Player createPlayer(java.io.InputStream i,String t) throws java.io.IOException, MediaException { return (Player)java.lang.reflect.Proxy.newProxyInstance(Player.class.getClassLoader(),new Class[]{Player.class},(p,m,a)->{Class<?> r=m.getReturnType(); if(r==int.class)return 300; if(r==long.class)return 0L; return null;}); } }")
w(M+"control/VolumeControl","public interface VolumeControl extends javax.microedition.media.Control { int setLevel(int l); }")
W="wireless/messaging/"
w(W+"Message","public interface Message {}")
w(W+"TextMessage","public interface TextMessage extends Message { void setPayloadText(String s); }")
w(W+"MessageConnection","public interface MessageConnection extends javax.microedition.io.Connection { Message newMessage(String t); void send(Message m) throws java.io.IOException; }")
