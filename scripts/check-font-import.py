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
  if(NebulaFontFile.LIMIT!=31*1024*1024)throw new AssertionError("Expected 31 MiB font limit");
  // Valid TTC collection ("ttcf") wrapping a named sfnt font at offset 16.
  ByteBuffer ttc=ByteBuffer.allocate(16+named.array().length).order(ByteOrder.BIG_ENDIAN);
  ttc.putInt(0x74746366).putShort((short)1).putShort((short)0).putInt(1).putInt(16);
  byte[] inner=named.array().clone();
  ByteBuffer ib=ByteBuffer.wrap(inner).order(ByteOrder.BIG_ENDIAN);
  // Shift inner table offsets by +16 (cmap, head, name), restore name records from clean copy.
  ib.putShort(120,(short)2); ib.putShort(146,(short)12);
  for(int ti=0;ti<3;ti++){int offPos=12+16*ti+8; ib.putInt(offPos,ib.getInt(offPos)+16);}
  ttc.put(inner);
  if(NebulaFontFile.read(new ByteArrayInputStream(ttc.array())).length!=ttc.array().length)throw new AssertionError("TTC rejected");
  if(!"Шрифт!".equals(NebulaFontFile.family(ttc.array())))throw new AssertionError("TTC family missing");
  byte[] badTtc=ttc.array().clone(); ByteBuffer.wrap(badTtc).putInt(8,0); rejected(badTtc);
  badTtc=ttc.array().clone(); ByteBuffer.wrap(badTtc).putInt(12,12); rejected(badTtc);
  badTtc=ttc.array().clone(); ByteBuffer.wrap(badTtc).putInt(12,badTtc.length+10); rejected(badTtc);
  rejected(java.util.Arrays.copyOf(ttc.array(),15));
  ByteBuffer var=ByteBuffer.allocate(64);
  var.putShort(4,(short)1).putInt(12,0x66766172).putInt(20,28).putInt(24,36);
  var.putShort(28,(short)1).putShort(32,(short)16).putShort(36,(short)1).putShort(38,(short)20);
  var.putInt(44,0x77676874).putInt(48,100<<16).putInt(52,400<<16).putInt(56,900<<16);
  NebulaFontFile.Axis axis=NebulaFontFile.axes(var.array()).get(0);
  if(!axis.tag.equals("wght") || axis.min!=100 || axis.normal!=400 || axis.max!=900)throw new AssertionError();
  for(int n=0;n<64;n++)if(!NebulaFontFile.axes(java.util.Arrays.copyOf(var.array(),n)).isEmpty())throw new AssertionError();
  var.putInt(20,Integer.MAX_VALUE);
  if(!NebulaFontFile.axes(var.array()).isEmpty())throw new AssertionError("Invalid fvar offset");
  rejected(font(0));rejected(new byte[NebulaFontFile.LIMIT+1]);
  byte[] missing=font(0x00010000);ByteBuffer.wrap(missing).putInt(12,0);rejected(missing);
  System.out.println("Font signatures (TTF/OTF/TTC), all truncations, table boundaries, unsigned offsets and 31 MiB limit passed");
 }
}
'''
with tempfile.TemporaryDirectory(prefix='nebula-font-') as directory:
    work=Path(directory); test=work/'FontImportCheck.java';test.write_text(program,encoding='utf-8')
    subprocess.run(['javac','-encoding','UTF-8','-d',str(work),str(source),str(test)],check=True)
    subprocess.run(['java','-cp',str(work),'app.nebulagram.ui.FontImportCheck'],check=True)
