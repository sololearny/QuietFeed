from drop_permission import strip_permission
from pathlib import Path
import struct,zipfile,hashlib
# Preserve the original compression settings. Align shared objects for 4K and 16K pages.
with zipfile.ZipFile('phone-unsigned.apk') as src,zipfile.ZipFile('ready.apk','w',compression=zipfile.ZIP_DEFLATED,compresslevel=5) as out:
    assert len(set(src.namelist()))==len(src.namelist())
    for item in src.infolist():
        name=item.filename
        data=Path(name).read_bytes() if name in ['classes12.dex','classes13.dex'] else src.read(item)
        if name=="AndroidManifest.xml":data=strip_permission(data)
        assert not name.upper().endswith(('.RSA','.DSA','.SF','.EC')) or not name.upper().startswith('META-INF/')
        h=zipfile.ZipInfo(name,item.date_time)
        h.compress_type=item.compress_type
        h.external_attr=item.external_attr
        if h.compress_type==zipfile.ZIP_STORED:
            align=16384 if name.endswith('.so') else 4
            offset=out.fp.tell()+30+len(name.encode())
            if offset%align:
                count=(-(offset+6))%align
                h.extra=struct.pack('<HHH',0xd935,count+2,align)+bytes(count)
        out.writestr(h,data)
