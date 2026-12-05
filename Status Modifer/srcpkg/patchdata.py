import struct,sys
src,dst=sys.argv[1],sys.argv[2]
d=open(src,'rb').read()
off=0;segs=[]
for i in range(139):
    n=struct.unpack_from('<H',d,off)[0]; off+=2
    segs.append(bytearray(d[off:off+n])); off+=n
tail=d[off:]
s80,s81,s83=segs[80],segs[81],segs[83]
assert list(s80[8:17])==[15,17,6,7,37,2,25,16,8], list(s80[8:17])
assert s81[1]==8 and s81[2]==17
assert s83[80]==255 and s83[126]==248
s80.insert(15,80)                      # after Options(25), before Restart(16)
for i in range(2,len(s81)): s81[i]+=1  # menus after Pause shift by one
s83[80]=248                            # same action class as id 126 (custom handler in e.a(B))
out=bytearray()
for s in segs: out+=struct.pack('<H',len(s))+bytes(s)
out+=tail
assert sum(len(s) for s in segs)==4921
open(dst,'wb').write(out)
print('ok',len(d),'->',len(out),'pause rows:',list(s80[8:18]),'s81[1:4]=',list(s81[1:4]))
