package javax.microedition.lcdui;
public abstract class Canvas { public int getWidth(){return 240;} public int getHeight(){return 320;} public final void repaint(){} protected abstract void paint(Graphics g); }
