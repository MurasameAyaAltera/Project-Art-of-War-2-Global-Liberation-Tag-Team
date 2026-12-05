package javax.microedition.lcdui;

public class Display { static final Display D=new Display(); public static volatile Displayable current;
 public static Display getDisplay(javax.microedition.midlet.MIDlet m){return D;} public void setCurrent(Displayable d){current=d; if(d instanceof Canvas)((Canvas)d).repaint();} }
