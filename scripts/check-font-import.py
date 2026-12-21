"""Exercise the production bounded sfnt reader with malformed and valid tables."""
from pathlib import Path
import subprocess
import tempfile
root = Path(__file__).resolve().parents[1]
source = root / 'platform/android/overlay/TMessagesProj/src/main/java/app/nebulagram/ui/NebulaFontFile.java'
program = r'''
package app.nebulagram.ui;
import java.io.*;import java.nio.*;
class FontImportCheck {
 static byte[] font(int magic){
  ByteBuffer b=ByteBuffer.allocate(102).order(ByteOrder.BIG_ENDIAN);
  b.putInt(magic).putShort((short)2);b.position(12);
  b.putInt(0x636d6170).putInt(0).putInt(44).putInt(4);
  b.putInt(0x68656164).putInt(0).putInt(48).putInt(54);return b.array();
 }
 static void rejected(byte[] data)throws Exception{
  try{NebulaFontFile.read(new ByteArrayInputStream(data));throw new AssertionError("Accepted malformed font");}
  catch(IOException expected){}
 }
 public static void main(String[] args)throws Exception{
  for(int magic:new int[]{0x00010000,0x4f54544f,0x74727565}) {
   byte[] good=font(magic);if(NebulaFontFile.read(new ByteArrayInputStream(good)).length!=102)throw new AssertionError();
   for(int size=0;size<good.length;size++)rejected(java.util.Arrays.copyOf(good,size));
   for(int bad:new int[]{0,1,43,102,-1,Integer.MAX_VALUE}) {
    byte[] data=good.clone();ByteBuffer.wrap(data).putInt(20,bad);rejected(data);
   }
  }
  ByteBuffer named=ByteBuffer.allocate(176).order(ByteOrder.BIG_ENDIAN);
  named.putInt(0x00010000).putShort((short)3).position(12);
  named.putInt(0x636d6170).putInt(0).putInt(60).putInt(4);
  named.putInt(0x68656164).putInt(0).putInt(64).putInt(54);
  named.putInt(0x6e616d65).putInt(0).putInt(118).putInt(58);
  named.position(118);named.putShort((short)0).putShort((short)2).putShort((short)30);
  for(int id:new int[]{1,16}) named.putShort((short)3).putShort((short)1).putShort((short)0x409)
    .putShort((short)id).putShort((short)12).putShort((short)(id==16?12:0));
  named.put("LegacyШрифт!".getBytes("UTF-16BE"));
  NebulaFontFile.validate(named.array());
  if(!"Шрифт!".equals(NebulaFontFile.family(named.array())))throw new AssertionError("Preferred family missing");
  named.putShort(146,(short)-1);
  if(!"Legacy".equals(NebulaFontFile.family(named.array())))throw new AssertionError("Unsafe offset");
  named.putShort(120,(short)-1);
  if(NebulaFontFile.family(named.array())!=null)throw new AssertionError("Unsafe name records");
  rejected(font(0));rejected(new byte[NebulaFontFile.LIMIT+1]);
  byte[] missing=font(0x00010000);ByteBuffer.wrap(missing).putInt(12,0);rejected(missing);
  System.out.println("Font signatures, all truncations, table boundaries, unsigned offsets and size limit passed");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='nebula-font-') as directory:
    work=Path(directory); test=work/'FontImportCheck.java';test.write_text(program,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(work),str(source),str(test)],check=True)
    subprocess.run(['java','-cp',str(work),'app.nebulagram.ui.FontImportCheck'],check=True)
