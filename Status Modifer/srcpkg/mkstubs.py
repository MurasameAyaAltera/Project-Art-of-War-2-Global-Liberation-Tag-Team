import os
S='stubs'
def w(path,src):
    p=os.path.join(S,path); os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(src)
L='javax/microedition/lcdui/'
w(L+'Displayable.java','package javax.microedition.lcdui; public abstract class Displayable { public int getWidth(){return 0;} public int getHeight(){return 0;} }')
w(L+'Canvas.java','''package javax.microedition.lcdui; public abstract class Canvas extends Displayable {
 protected Canvas(){} protected abstract void paint(Graphics g);
 protected void keyPressed(int k){} protected void keyReleased(int k){} protected void keyRepeated(int k){}
 protected void pointerPressed(int x,int y){} protected void pointerReleased(int x,int y){} protected void pointerDragged(int x,int y){}
 protected void showNotify(){} protected void hideNotify(){} protected void sizeChanged(int w,int h){}
 public final void repaint(){} public final void repaint(int a,int b,int c,int d){} public final void serviceRepaints(){}
 public int getGameAction(int k){return 0;} public String getKeyName(int k){return null;} public int getKeyCode(int a){return 0;}
 public void setFullScreenMode(boolean b){} public int getWidth(){return 0;} public int getHeight(){return 0;} }''')
w(L+'Graphics.java','''package javax.microedition.lcdui; public class Graphics {
 public void drawImage(Image i,int x,int y,int a){} public void drawLine(int a,int b,int c,int d){} public void drawRect(int a,int b,int c,int d){}
 public void drawRegion(Image i,int a,int b,int c,int d,int e,int f,int g,int h){} public void drawString(String s,int a,int b,int c){}
 public void fillRect(int a,int b,int c,int d){} public void fillTriangle(int a,int b,int c,int d,int e,int f){} public Font getFont(){return null;}
 public void setClip(int a,int b,int c,int d){} public void setColor(int c){} public void setColor(int r,int g,int b){} public void translate(int a,int b){} }''')
w(L+'Image.java','''package javax.microedition.lcdui; public class Image {
 public static Image createImage(int w,int h){return null;} public static Image createImage(String s) throws java.io.IOException {return null;}
 public static Image createImage(byte[] b,int o,int l){return null;} public static Image createRGBImage(int[] a,int w,int h,boolean p){return null;}
 public Graphics getGraphics(){return null;} public int getHeight(){return 0;} public int getWidth(){return 0;}
 public void getRGB(int[] a,int o,int s,int x,int y,int w,int h){} }''')
w(L+'Font.java','package javax.microedition.lcdui; public class Font { public int getHeight(){return 0;} }')
w(L+'Command.java','package javax.microedition.lcdui; public class Command { public Command(String s,int a,int b){} }')
w(L+'CommandListener.java','package javax.microedition.lcdui; public interface CommandListener { }')
w(L+'Display.java','package javax.microedition.lcdui; public class Display { public static Display getDisplay(javax.microedition.midlet.MIDlet m){return null;} public void setCurrent(Displayable d){} }')
w(L+'Item.java','package javax.microedition.lcdui; public abstract class Item { }')
w(L+'StringItem.java','package javax.microedition.lcdui; public class StringItem extends Item { public void setText(String s){} }')
w(L+'Choice.java','package javax.microedition.lcdui; public interface Choice { boolean isSelected(int i); }')
w(L+'ChoiceGroup.java','package javax.microedition.lcdui; public class ChoiceGroup extends Item implements Choice { public boolean isSelected(int i){return false;} }')
w('javax/microedition/midlet/MIDlet.java','package javax.microedition.midlet; public abstract class MIDlet { protected MIDlet(){} protected abstract void startApp() throws MIDletStateChangeException; protected abstract void pauseApp(); protected abstract void destroyApp(boolean b) throws MIDletStateChangeException; public final String getAppProperty(String s){return null;} public final void notifyDestroyed(){} public final boolean platformRequest(String s) throws javax.microedition.io.ConnectionNotFoundException {return false;} }')
w('javax/microedition/midlet/MIDletStateChangeException.java','package javax.microedition.midlet; public class MIDletStateChangeException extends Exception { }')
R='javax/microedition/rms/'
w(R+'RecordStore.java','''package javax.microedition.rms; public class RecordStore {
 public static RecordStore openRecordStore(String n,boolean c) throws RecordStoreException {return null;} public void closeRecordStore() throws RecordStoreException {}
 public static void deleteRecordStore(String n) throws RecordStoreException {} public int getNumRecords() throws RecordStoreException {return 0;}
 public int addRecord(byte[] a,int o,int l) throws RecordStoreException {return 0;} public void setRecord(int i,byte[] a,int o,int l) throws RecordStoreException {}
 public byte[] getRecord(int i) throws RecordStoreException {return null;} public int getRecord(int i,byte[] b,int o) throws RecordStoreException {return 0;} public int getSize() throws RecordStoreException {return 0;} }''')
w(R+'RecordStoreException.java','package javax.microedition.rms; public class RecordStoreException extends Exception { }')
I='javax/microedition/io/'
w(I+'Connection.java','package javax.microedition.io; public interface Connection { void close() throws java.io.IOException; }')
w(I+'InputConnection.java','package javax.microedition.io; public interface InputConnection extends Connection { java.io.InputStream openInputStream() throws java.io.IOException; }')
w(I+'OutputConnection.java','package javax.microedition.io; public interface OutputConnection extends Connection { java.io.OutputStream openOutputStream() throws java.io.IOException; }')
w(I+'ContentConnection.java','package javax.microedition.io; public interface ContentConnection extends InputConnection, OutputConnection { long getLength(); }')
w(I+'HttpConnection.java','package javax.microedition.io; public interface HttpConnection extends ContentConnection { void setRequestMethod(String s) throws java.io.IOException; void setRequestProperty(String a,String b) throws java.io.IOException; }')
w(I+'Connector.java','package javax.microedition.io; public class Connector { public static Connection open(String s) throws java.io.IOException {return null;} }')
w(I+'ConnectionNotFoundException.java','package javax.microedition.io; public class ConnectionNotFoundException extends java.io.IOException { }')
M='javax/microedition/media/'
w(M+'Control.java','package javax.microedition.media; public interface Control { }')
w(M+'Controllable.java','package javax.microedition.media; public interface Controllable { Control getControl(String s); }')
w(M+'PlayerListener.java','package javax.microedition.media; public interface PlayerListener { void playerUpdate(Player p,String e,Object d); }')
w(M+'MediaException.java','package javax.microedition.media; public class MediaException extends Exception { }')
w(M+'Player.java','package javax.microedition.media; public interface Player extends Controllable { void addPlayerListener(PlayerListener l); void close(); int getState(); void prefetch() throws MediaException; void realize() throws MediaException; void setLoopCount(int i); long setMediaTime(long t) throws MediaException; void start() throws MediaException; void stop() throws MediaException; }')
w(M+'Manager.java','package javax.microedition.media; public final class Manager { public static Player createPlayer(java.io.InputStream i,String t) throws java.io.IOException, MediaException {return null;} }')
w(M+'control/VolumeControl.java','package javax.microedition.media.control; public interface VolumeControl extends javax.microedition.media.Control { int setLevel(int l); }')
W='javax/wireless/messaging/'
w(W+'Message.java','package javax.wireless.messaging; public interface Message { }')
w(W+'TextMessage.java','package javax.wireless.messaging; public interface TextMessage extends Message { void setPayloadText(String s); }')
w(W+'MessageConnection.java','package javax.wireless.messaging; public interface MessageConnection extends javax.microedition.io.Connection { Message newMessage(String s); void send(Message m) throws java.io.IOException; }')
# app stubs (compile-only for sted)
os.makedirs('stubapp',exist_ok=True)
open('stubapp/a.java','w').write('public final class a extends javax.microedition.lcdui.Canvas { e A; d z; byte fg; protected void paint(javax.microedition.lcdui.Graphics g){} }')
open('stubapp/d.java','w').write('public final class d { final void a(int a,int b,int c,String s,int d){} final void a(javax.microedition.lcdui.Graphics g){} }')
open('stubapp/e.java','w').write('public class e { int eP; int eQ; }')
# extra stubs needed by Ver.java (class e uses Form/TextField)
w(L+'Screen.java','package javax.microedition.lcdui; public abstract class Screen extends Displayable { }')
w(L+'Form.java','package javax.microedition.lcdui; public class Form extends Screen { public Form(String t){} public int append(Item i){return 0;} public int append(String s){return 0;} public void addCommand(Command c){} public void setCommandListener(CommandListener l){} public void deleteAll(){} public void setTitle(String t){} public int size(){return 0;} public void delete(int i){} public Item get(int i){return null;} public void set(int i,Item it){} }')
w(L+'TextField.java','package javax.microedition.lcdui; public class TextField extends Item { public static final int ANY=0; public TextField(String l,String t,int m,int c){} public String getString(){return "";} public void setString(String s){} }')
