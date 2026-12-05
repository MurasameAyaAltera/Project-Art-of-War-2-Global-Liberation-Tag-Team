package javax.microedition.lcdui;

public abstract class Canvas extends Displayable {
 public static java.util.concurrent.ExecutorService ui = java.util.concurrent.Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
 public static final Image screen = Image.createImage(240,320);
 public int getWidth(){return 240;} public int getHeight(){return 320;}
 public int getGameAction(int k){ switch(k){case -1:return 1;case -2:return 6;case -3:return 2;case -4:return 5;case -5:return 8;default:return 0;} }
 public String getKeyName(int k){return "K"+k;} public void setFullScreenMode(boolean b){}
 public void repaint(){ ui.execute(()->{ try{ synchronized(screen){ paint(screen.getGraphics()); } }catch(Throwable t){t.printStackTrace();} }); }
 public void press(int k){ ui.execute(()->keyPressed(k)); } public void release(int k){ ui.execute(()->keyReleased(k)); }
 protected abstract void paint(Graphics g); protected void keyPressed(int k){} protected void keyReleased(int k){} }
