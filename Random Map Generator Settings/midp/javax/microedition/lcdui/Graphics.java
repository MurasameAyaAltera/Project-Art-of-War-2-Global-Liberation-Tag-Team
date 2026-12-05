package javax.microedition.lcdui;
import java.awt.*; import java.awt.image.BufferedImage;
public class Graphics { final Graphics2D g; int tx,ty;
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
   o.setRGB(X,Y,p);} if((a&1)!=0)x-=dw/2; if((a&8)!=0)x-=dw; if((a&2)!=0)y-=dh/2; if((a&32)!=0)y-=dh; g.drawImage(o,x,y,null);} }
