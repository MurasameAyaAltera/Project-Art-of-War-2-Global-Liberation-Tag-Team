import javax.microedition.lcdui.*;
import java.lang.reflect.*;
import javax.imageio.ImageIO;
/** Uji visual offline panel RANDOM MAP: menggambar rmn.panel() di atas screenshot SELECT MAP (res: /base.png) lalu menyimpan PNG.
 *  Pakai: java -cp build/midp:<jar rm3>:build/pv:build/pvc Panel <keluaran-dir>   (teks game tak dirender harness) */
public class Panel {
    public static void main(String[] a) throws Exception {
        Method pn = Class.forName("rmn").getDeclaredMethod("panel", Graphics.class, int.class); pn.setAccessible(true);
        for (int sel = 0; sel < 2; sel++) {
            Image im = Image.createImage("/base.png");
            pn.invoke(null, im.getGraphics(), sel);
            ImageIO.write(im.img, "png", new java.io.File(a[0] + "/panel" + sel + ".png"));
        }
    }
}
