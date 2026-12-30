import struct
def strip_permission(raw):
    # Remove the single extra uses-permission element only. Keep the existing string pool.
    u16=lambda i:struct.unpack_from('<H',raw,i)[0]
    u32=lambda i:struct.unpack_from('<I',raw,i)[0]
    assert u16(0)==3 and u32(4)==len(raw)
    pool=8
    assert u16(pool)==1
    def string(idx):
        if idx==0xffffffff:return ''
        assert idx<u32(pool+8)
        start=pool+u32(pool+20)+u32(pool+u16(pool+2)+4*idx)
        if u32(pool+16)&256:
            start+=2 if raw[start]&128 else 1
            start+=2 if raw[start]&128 else 1
            return raw[start:raw.index(b'\x00',start)].decode('utf8')
        size=u16(start)
        return raw[start+2:start+2+size*2].decode('utf-16le')
    pos=u16(2)
    cuts=[]
    while pos<len(raw):
        length=u32(pos+4)
        assert length>=8
        if u16(pos)==0x102 and string(u32(pos+20))=='uses-permission':
            a=pos+16+u16(pos+24)
            if string(u32(a+4))=='name' and string(u32(a+16))=='android.permission.REQUEST_DELETE_PACKAGES':
                end=pos+length
                assert u16(end)==0x103 and string(u32(end+20))=='uses-permission'
                cuts.append((pos,end+u32(end+4)))
        pos+=length
    assert len(cuts)==1
    a,b=cuts[0]
    return raw[:4]+struct.pack('<I',len(raw)-(b-a))+raw[8:a]+raw[b:]
