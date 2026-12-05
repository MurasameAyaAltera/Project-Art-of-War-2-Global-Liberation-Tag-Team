import crk.RGen; import java.nio.file.*;
public class Dump { public static void main(String[] a) throws Exception {
  byte[][] tpl=new byte[16][]; for(int i=1;i<=15;i++) tpl[i]=Files.readAllBytes(Paths.get(a[0],"map"+i));
  for (int i=0;i<Integer.parseInt(a[1]);i++){ Files.write(Paths.get(a[2]+i+".map"), RGen.make(5000+i*31L,tpl)); } } }
