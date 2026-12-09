package javax.microedition.lcdui;
public abstract class Canvas extends Displayable { public int getWidth(){return 240;} public int getHeight(){return 320;} public void repaint(){} protected abstract void paint(Graphics g); }
