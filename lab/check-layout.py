"""Check visible pixels, independently of Android's layout constants. Needs Pillow and numpy."""
from PIL import Image
import numpy as np

# Fixed 720x1280 API 30 fixture, back camera close portrait with 50% nerve damage.
im = np.asarray(Image.open('docs/bars.png').convert('RGB')).astype(int)
assert im.shape == (1280, 720, 3)
r,g,b=im.transpose(2,0,1)
hp=(r<20)&(g>128)&(b>205)
sp=(g>164)&(r>110)&(r<168)&(b<66)
def limits(mask):
    xs=np.flatnonzero(mask)
    return int(xs[0]),int(xs[-1])
def yband(mask):
    a,z=limits(mask[836:900,165:295].mean(axis=1)>.8)
    return (a+z)/2+836,z-a+1
hy,hh=yband(hp)
sy,sh=yband(sp)
# Locate the filled part and the gray unfilled track in SP.
track=im[int(sy)]
l,r=limits((sp[int(sy)]|((np.ptp(track,axis=1)<10)&(track[:,1]>146)&(track[:,1]<172)))[70:545])
l+=70
r+=70
W=r-l+1
# At half damage the right semicircle is white. Measure its vertical diameter.
patch=im[698:837,295:370]
mask=patch.min(axis=2)>212
top,bottom=limits(mask.sum(axis=1)>6)
ry=(top+bottom)/2+698
rx=295+np.median(np.argmax(mask[[top,top+1,bottom-1,bottom]],axis=1))
print('bars.png, px: width',W,'HP',hy,hh,'SP',sy,sh,'ring center',rx,ry,'diameter',bottom-top+1)
for k,v,target in [('HP height',hh,.052),('SP height',sh,.052),('pitch',sy-hy,.055),
                   ('ring Y',hy-ry,.225),('ring diameter',bottom-top+1,.27)]:
    print('%-16s %.4f W  reference %.4f W'%(k,v/W,target))
    assert abs(v/W-target)<.012
assert abs(rx-(l+r)/2)<4

# Separate close portrait fixture. Fixed 15/20 magazine + charge 3.
im=np.asarray(Image.open('docs/counters.png').convert('RGB')).astype(int)
r,g,b=im.transpose(2,0,1)
hp_line=im[857]
xl,xr=limits((hp_line[:,2]>210)&(hp_line[:,0]<20)&(hp_line[:,1]>110))
W=(xr-xl+1)/.84
center=xl+W/2
yellow=(r>210)&(g>178)&(b<145)
gauge=(r>180)&(b<110)&(g>127)
rx0,rx1=limits(yellow[:420].any(axis=0))
ry0,ry1=limits(yellow[:420].any(axis=1))
cx,cy=(rx0+rx1)//2,(ry0+ry1)//2
assert abs(cx-center)<3
assert abs((rx1-rx0+1)/W-.33)<.01
assert abs(rx1-rx0-ry1+ry0)<=2
digit=yellow[cy-43:cy+43,cx-38:cx+38]
a,z=limits(digit.any(axis=1))
assert abs((z-a+1)/W-.15)<.015
def segments(row):
    changes=np.diff(np.r_[0,row.astype(int),0])
    return np.where(changes==1)[0],np.where(changes==-1)[0]
start,end=segments(gauge[880])
assert len(start)==15 and abs(np.mean(np.diff(start))*20-W)<5
assert abs((start[0]+end[-1])/2-(center-W*.125))<3
assert abs(np.median(end-start)/np.mean(np.diff(start))-.72)<.09
print("counters.png: ring",rx1-rx0+1,"digit",z-a+1,"px, rounds",len(start),"pitch",np.mean(np.diff(start)))
im=np.asarray(Image.open('docs/ammo-four.jpg').convert('RGB')).astype(int)
r,g,b=im.transpose(2,0,1)
mask=(r>168)&(g>128)&(b<108)
start,end=segments(mask[353,125:290])
print("ammo-four.jpg: occupied slot extents",start+125,end+125)
assert len(start)==3 and abs(np.mean(np.diff(start))*4-127)<8
