package javax.microedition.lcdui;
import java.awt.image.BufferedImage; import javax.imageio.ImageIO;
public class Image { public final BufferedImage img; Image(BufferedImage i){img=i;}
 static Image of(BufferedImage s){BufferedImage d=new BufferedImage(s.getWidth(),s.getHeight(),2);d.createGraphics().drawImage(s,0,0,null);return new Image(d);}
 public static Image createImage(int w,int h){Image i=new Image(new BufferedImage(w,h,2));java.awt.Graphics2D g=i.img.createGraphics();g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,w,h);return i;}
 public static Image createImage(String n)throws java.io.IOException{java.io.InputStream s=Image.class.getResourceAsStream(n);if(s==null)throw new java.io.IOException(n);BufferedImage b=ImageIO.read(s);if(b==null){System.out.println("gambar tak terbaca "+n);throw new java.io.IOException(n);}return of(b);}
 public static Image createImage(byte[] b,int o,int l){try{return of(ImageIO.read(new java.io.ByteArrayInputStream(b,o,l)));}catch(java.io.IOException e){throw new IllegalArgumentException();}}
 public static Image createRGBImage(int[] p,int w,int h,boolean a){BufferedImage i=new BufferedImage(w,h,2);for(int k=0;k<w*h;k++)i.setRGB(k%w,k/w,a?p[k]:p[k]|0xff000000);return new Image(i);}
 public Graphics getGraphics(){return new Graphics(img);} public int getWidth(){return img.getWidth();} public int getHeight(){return img.getHeight();}
 public void getRGB(int[] d,int o,int s,int x,int y,int w,int h){img.getRGB(x,y,w,h,d,o,s);} }
